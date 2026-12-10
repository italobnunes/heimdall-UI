package io.github.italobnunes.heimdall.core.data

import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.media.tv.TvContract.WatchNextPrograms
import android.os.Handler
import android.os.Looper
import io.github.italobnunes.heimdall.core.model.WatchNextProgram
import io.github.italobnunes.heimdall.core.model.WatchNextType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/** Estado da fileira "Ver a seguir". */
sealed interface WatchNextState {
    data object Loading : WatchNextState
    /** Sem a permissão READ_TV_LISTINGS só dá para ler os itens do próprio Heimdall (nenhum). */
    data object NoPermission : WatchNextState
    /** Aparelho sem o provedor de TV (TvProvider). */
    data object Unsupported : WatchNextState
    data class Ready(val programs: List<WatchNextProgram>) : WatchNextState
}

/**
 * Lê o "Ver a seguir" (Watch Next) que os apps publicam no provedor de TV do sistema.
 *
 * O TvProvider só devolve itens de outros apps para quem tem android.permission.READ_TV_LISTINGS
 * (permissão "perigosa": pedida na tela ou concedida por adb). Com ela, a consulta traz todos os
 * itens marcados como pesquisáveis (o padrão).
 */
class WatchNextRepository(private val context: Context) {

    fun hasPermission(): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Lista que se atualiza quando algum app muda o "Ver a seguir". [refresh] força uma releitura. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun programs(refresh: Flow<Unit>): Flow<WatchNextState> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(WatchNextPrograms.CONTENT_URI, true, observer)
        }.isSuccess
        trySend(Unit)
        val job = launch { refresh.collect { trySend(Unit) } }
        awaitClose {
            job.cancel()
            if (registered) context.contentResolver.unregisterContentObserver(observer)
        }
    }.conflate().mapLatest { load() }.flowOn(Dispatchers.IO)

    fun load(): WatchNextState {
        if (!hasPermission()) return WatchNextState.NoPermission
        val cursor = try {
            context.contentResolver.query(WatchNextPrograms.CONTENT_URI, PROJECTION, null, null, null)
        } catch (e: SecurityException) {
            return WatchNextState.NoPermission
        } catch (e: Exception) {
            return WatchNextState.Unsupported
        } ?: return WatchNextState.Unsupported

        val programs = cursor.use { c -> buildList { while (c.moveToNext()) read(c)?.let(::add) } }
        val installed = programs.map { it.packageName }.distinct().filter(::isInstalled).toSet()
        return WatchNextState.Ready(
            programs.filter { it.packageName in installed }
                .sortedByDescending { it.lastEngagement }
                .take(MAX_ITEMS),
        )
    }

    private fun isInstalled(packageName: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(packageName) != null ||
            context.packageManager.getLeanbackLaunchIntentForPackage(packageName) != null

    private fun read(c: Cursor): WatchNextProgram? {
        fun str(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getString)
        fun long(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getLong)
        fun int(col: String) = c.getColumnIndex(col).takeIf { it >= 0 && !c.isNull(it) }?.let(c::getInt)

        if (int(WatchNextPrograms.COLUMN_BROWSABLE) == 0) return null
        val packageName = str(WatchNextPrograms.COLUMN_PACKAGE_NAME) ?: return null
        val title = str(WatchNextPrograms.COLUMN_TITLE)?.takeIf { it.isNotBlank() } ?: return null

        val season = str(WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER)
        val episode = str(WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER)
        val episodeLabel = when {
            season != null && episode != null -> "T$season:E$episode"
            episode != null -> "E$episode"
            else -> null
        }
        val subtitle = listOfNotNull(episodeLabel, str(WatchNextPrograms.COLUMN_EPISODE_TITLE))
            .joinToString(" · ").ifBlank { null }

        val position = long(WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS) ?: 0L
        val duration = long(WatchNextPrograms.COLUMN_DURATION_MILLIS) ?: 0L
        val progress = if (position > 0 && duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else null

        val type = when (int(WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE)) {
            WatchNextPrograms.WATCH_NEXT_TYPE_NEXT -> WatchNextType.NEXT
            WatchNextPrograms.WATCH_NEXT_TYPE_NEW -> WatchNextType.NEW
            WatchNextPrograms.WATCH_NEXT_TYPE_WATCHLIST -> WatchNextType.WATCHLIST
            else -> WatchNextType.CONTINUE
        }

        return WatchNextProgram(
            id = long(WatchNextPrograms._ID) ?: return null,
            packageName = packageName,
            title = title,
            subtitle = subtitle,
            imageUri = str(WatchNextPrograms.COLUMN_THUMBNAIL_URI) ?: str(WatchNextPrograms.COLUMN_POSTER_ART_URI),
            intentUri = str(WatchNextPrograms.COLUMN_INTENT_URI),
            progress = progress,
            type = type,
            lastEngagement = long(WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS) ?: 0L,
        )
    }

    companion object {
        const val PERMISSION = "android.permission.READ_TV_LISTINGS"
        private const val MAX_ITEMS = 30

        private val PROJECTION = arrayOf(
            WatchNextPrograms._ID,
            WatchNextPrograms.COLUMN_PACKAGE_NAME,
            WatchNextPrograms.COLUMN_TITLE,
            WatchNextPrograms.COLUMN_EPISODE_TITLE,
            WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER,
            WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER,
            WatchNextPrograms.COLUMN_THUMBNAIL_URI,
            WatchNextPrograms.COLUMN_POSTER_ART_URI,
            WatchNextPrograms.COLUMN_INTENT_URI,
            WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            WatchNextPrograms.COLUMN_DURATION_MILLIS,
            WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE,
            WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
            WatchNextPrograms.COLUMN_BROWSABLE,
        )
    }
}
