package io.github.italobnunes.heimdall.core.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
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
        trySend(Unit)
        awaitClose { context.unregisterReceiver(receiver) }
    }.conflate().mapLatest { loadLaunchableApps() }.flowOn(Dispatchers.IO)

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
