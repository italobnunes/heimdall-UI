package io.github.italobnunes.heimdall.core.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import io.github.italobnunes.heimdall.core.model.AppEntry

/** Lê do sistema os apps que podem ser abertos (de TV e de celular). */
class AppRepository(private val context: Context) {

    fun loadLaunchableApps(): List<AppEntry> {
        val pm = context.packageManager
        val ownPackage = context.packageName

        fun query(category: String) = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(category),
            PackageManager.MATCH_ALL,
        )

        val tvKeys = mutableSetOf<String>()
        val result = LinkedHashMap<String, AppEntry>()

        for (info in query(Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            val a = info.activityInfo
            if (a.packageName == ownPackage) continue
            val entry = AppEntry(a.packageName, a.name, info.loadLabel(pm).toString(), isTvApp = true)
            tvKeys += entry.packageName
            result[entry.key] = entry
        }
        for (info in query(Intent.CATEGORY_LAUNCHER)) {
            val a = info.activityInfo
            // Se o pacote já tem atividade de TV, ignora a de celular para não duplicar.
            if (a.packageName == ownPackage || a.packageName in tvKeys) continue
            val entry = AppEntry(a.packageName, a.name, info.loadLabel(pm).toString(), isTvApp = false)
            result.putIfAbsent(entry.key, entry)
        }
        return result.values.sortedBy { it.label.lowercase() }
    }
}
