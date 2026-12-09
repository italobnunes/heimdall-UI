package io.github.italobnunes.heimdall.home

import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.LauncherConfig

data class HomeRow(val category: Category, val apps: List<AppEntry>)

private const val DYNAMIC_ROW_LIMIT = 12

/** Aplica apps ocultos e nomes personalizados. */
fun visibleApps(config: LauncherConfig, apps: List<AppEntry>): List<AppEntry> =
    apps.filter { it.key !in config.hiddenApps }
        .map { app -> config.customLabels[app.key]?.let { app.copy(label = it) } ?: app }

/** Monta as fileiras da tela inicial a partir da configuração e dos apps instalados. */
fun buildRows(config: LauncherConfig, apps: List<AppEntry>): List<HomeRow> {
    val visible = visibleApps(config, apps)
    val byKey = visible.associateBy { it.key }
    val byLabel = visible.sortedBy { it.label.lowercase() }

    return config.categories.map { category ->
        val rowApps = when (category.type) {
            CategoryType.CUSTOM -> category.appKeys.mapNotNull { byKey[it] }
            CategoryType.RECENT -> visible
                .filter { (config.usage[it.key]?.lastLaunched ?: 0L) > 0L }
                .sortedByDescending { config.usage[it.key]?.lastLaunched ?: 0L }
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.MOST_USED -> visible
                .filter { (config.usage[it.key]?.launchCount ?: 0) > 0 }
                .sortedByDescending { config.usage[it.key]?.launchCount ?: 0 }
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.TV_APPS -> byLabel.filter { it.isTvApp }
            CategoryType.ALL_APPS -> byLabel
        }
        HomeRow(category, rowApps)
    }.filter { it.apps.isNotEmpty() }
}
