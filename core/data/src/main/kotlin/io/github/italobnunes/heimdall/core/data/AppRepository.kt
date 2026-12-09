package io.github.italobnunes.heimdall.core.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.tv.TvInputManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import io.github.italobnunes.heimdall.core.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest

/** Lê do sistema os apps que podem ser abertos (de TV e de celular). */
class AppRepository(private val context: Context) {

    /** Lista de apps que se atualiza quando algo é instalado/removido ou um USB é montado. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val apps: Flow<List<AppEntry>> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val media = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addDataScheme("file")
        }
        // Transmissões de sistema protegidas: só o sistema pode enviá-las.
        ContextCompat.registerReceiver(context, receiver, packages, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(context, receiver, media, ContextCompat.RECEIVER_EXPORTED)
        // Entradas de vídeo que aparecem ou somem (ex.: HDMI-CEC, caixas de som).
        val tvInputs = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        val inputCallback = object : TvInputManager.TvInputCallback() {
            override fun onInputAdded(inputId: String) { trySend(Unit) }
            override fun onInputRemoved(inputId: String) { trySend(Unit) }
            override fun onInputUpdated(inputId: String) { trySend(Unit) }
        }
        tvInputs?.registerCallback(inputCallback, Handler(Looper.getMainLooper()))
        trySend(Unit)
        awaitClose {
            context.unregisterReceiver(receiver)
            tvInputs?.unregisterCallback(inputCallback)
        }
    }.conflate().mapLatest { loadLaunchableApps() + loadInputs() }.flowOn(Dispatchers.IO)

    /** Entradas físicas (HDMI, AV, componente…). TVs sem entradas (como o Mi Stick) devolvem lista vazia. */
    fun loadInputs(): List<AppEntry> {
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        return runCatching { manager.tvInputList }.getOrDefault(emptyList())
            .filter { it.isPassthroughInput && !it.isHidden(context) && it.parentId == null }
            .map { info ->
                val label = (info.loadCustomLabel(context) ?: info.loadLabel(context)).toString()
                AppEntry(info.serviceInfo.packageName, info.serviceInfo.name, label, isTvApp = true, inputId = info.id)
            }
            .sortedBy { it.label.lowercase() }
    }

    fun loadLaunchableApps(): List<AppEntry> {
        val pm = context.packageManager
        val ownPackage = context.packageName

        fun query(category: String) = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(category),
            PackageManager.MATCH_ALL,
        )

        val tvPackages = mutableSetOf<String>()
        val result = LinkedHashMap<String, AppEntry>()

        for (info in query(Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            val a = info.activityInfo
            if (a.packageName == ownPackage) continue
            val entry = AppEntry(a.packageName, a.name, info.loadLabel(pm).toString(), isTvApp = true)
            tvPackages += entry.packageName
            result[entry.key] = entry
        }
        for (info in query(Intent.CATEGORY_LAUNCHER)) {
            val a = info.activityInfo
            // Se o pacote já tem atividade de TV, ignora a de celular para não duplicar.
            if (a.packageName == ownPackage || a.packageName in tvPackages) continue
            val entry = AppEntry(a.packageName, a.name, info.loadLabel(pm).toString(), isTvApp = false)
            result.putIfAbsent(entry.key, entry)
        }
        return result.values.sortedBy { it.label.lowercase() }
    }
}
