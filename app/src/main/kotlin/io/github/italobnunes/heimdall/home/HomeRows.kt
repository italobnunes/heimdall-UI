package io.github.italobnunes.heimdall.home

import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import kotlin.random.Random

data class HomeRow(val category: Category, val apps: List<AppEntry>)

private const val DYNAMIC_ROW_LIMIT = 12

/** A ordem aleatória muda a cada vez que o launcher é aberto do zero, não a cada atualização da tela. */
private val sessionSeed = Random.nextInt()

/** Aplica apps ocultos e nomes personalizados. */
fun visibleApps(config: LauncherConfig, apps: List<AppEntry>): List<AppEntry> =
    apps.filter { it.key !in config.hiddenApps }
        .map { app -> config.customLabels[app.key]?.let { app.copy(label = it) } ?: app }

/** Monta as fileiras da tela inicial a partir da configuração e dos apps instalados. */
fun buildRows(config: LauncherConfig, apps: List<AppEntry>): List<HomeRow> {
    val visible = visibleApps(config, apps)
    val byKey = visible.associateBy { it.key }
    val byLabel = visible.sortedBy { it.label.lowercase() }
    fun lastUsed(app: AppEntry) = config.usage[app.key]?.lastLaunched ?: 0L
    fun launches(app: AppEntry) = config.usage[app.key]?.launchCount ?: 0

    return config.categories.map { category ->
        val natural = when (category.type) {
            CategoryType.CUSTOM -> category.appKeys.mapNotNull { byKey[it] }
            CategoryType.RECENT -> visible.filter { lastUsed(it) > 0L }
                .sortedByDescending(::lastUsed)
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.MOST_USED -> visible.filter { launches(it) > 0 }
                .sortedByDescending(::launches)
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.TV_APPS -> byLabel.filter { it.isTvApp && !it.isInput }
            CategoryType.ALL_APPS -> byLabel.filter { !it.isInput }
            CategoryType.INPUTS -> byLabel.filter { it.isInput }
        }
        val sorted = when (category.sort) {
            CategorySort.DEFAULT -> natural
            CategorySort.NAME -> natural.sortedBy { it.label.lowercase() }
            CategorySort.RECENT -> natural.sortedByDescending(::lastUsed)
            CategorySort.MOST_USED -> natural.sortedByDescending(::launches)
            CategorySort.RANDOM -> natural.shuffled(Random(sessionSeed xor category.id.hashCode()))
        }
        HomeRow(category, if (category.maxItems > 0) sorted.take(category.maxItems) else sorted)
    }.filter { it.apps.isNotEmpty() }
}
