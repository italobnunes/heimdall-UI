package io.github.italobnunes.heimdall.home

import io.github.italobnunes.heimdall.core.data.WatchNextState
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.HomeShortcut
import io.github.italobnunes.heimdall.core.model.shortcuts
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.WatchNextProgram
import kotlin.random.Random

/**
 * Uma fileira da tela inicial: apps, ou itens do "Ver a seguir" ([programs]).
 * [needsPermission]: fileira "Ver a seguir" sem permissão; mostra um botão para concedê-la.
 */
data class HomeRow(
    val category: Category,
    val apps: List<AppEntry>,
    val programs: List<WatchNextProgram> = emptyList(),
    val needsPermission: Boolean = false,
    /** Fileira "Configuração": atalhos no lugar de apps. */
    val shortcuts: List<HomeShortcut> = emptyList(),
) {
    val isWatchNext: Boolean get() = category.type == CategoryType.WATCH_NEXT
    val isShortcuts: Boolean get() = category.type.shortcuts != null
}

private const val DYNAMIC_ROW_LIMIT = 12

/** A ordem aleatória muda a cada vez que o launcher é aberto do zero, não a cada atualização da tela. */
private val sessionSeed = Random.nextInt()

/** Aplica apps ocultos e nomes personalizados. */
fun visibleApps(config: LauncherConfig, apps: List<AppEntry>): List<AppEntry> =
    apps.filter { it.key !in config.hiddenApps }
        .map { app -> config.customLabels[app.key]?.let { app.copy(label = it) } ?: app }

/** Ordem manual de uma categoria automática: os apps com posição salva primeiro, o resto na ordem dada. */
private fun List<AppEntry>.inManualOrder(order: List<String>): List<AppEntry> {
    if (order.isEmpty()) return this
    val position = order.withIndex().associate { it.value to it.index }
    return sortedBy { position[it.key] ?: Int.MAX_VALUE } // sortedBy é estável: o resto mantém a ordem
}

/** Monta as fileiras da tela inicial a partir da configuração, dos apps instalados e do "Ver a seguir". */
fun buildRows(config: LauncherConfig, apps: List<AppEntry>, watchNext: WatchNextState): List<HomeRow> {
    val visible = visibleApps(config, apps)
    val byKey = visible.associateBy { it.key }
    val byLabel = visible.sortedBy { it.label.lowercase() }
    fun lastUsed(app: AppEntry) = config.usage[app.key]?.lastLaunched ?: 0L
    fun launches(app: AppEntry) = config.usage[app.key]?.launchCount ?: 0

    return config.categories.mapNotNull { category ->
        if (category.hidden) return@mapNotNull null
        category.type.shortcuts?.let { return@mapNotNull HomeRow(category, emptyList(), shortcuts = it) }
        if (category.type == CategoryType.WATCH_NEXT) {
            return@mapNotNull when (watchNext) {
                is WatchNextState.Ready -> {
                    val programs = watchNext.programs
                    val limited = if (category.maxItems > 0) programs.take(category.maxItems) else programs
                    HomeRow(category, emptyList(), programs = limited).takeIf { limited.isNotEmpty() }
                }
                WatchNextState.NoPermission -> HomeRow(category, emptyList(), needsPermission = true)
                WatchNextState.Loading, WatchNextState.Unsupported -> null
            }
        }
        val natural = when (category.type) {
            CategoryType.CUSTOM -> category.appKeys.mapNotNull { byKey[it] }
            CategoryType.RECENT -> visible.filter { lastUsed(it) > 0L }
                .sortedByDescending(::lastUsed)
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.MOST_USED -> visible.filter { launches(it) > 0 }
                .sortedByDescending(::launches)
                .take(DYNAMIC_ROW_LIMIT)
            CategoryType.TV_APPS -> byLabel.filter { it.isTvApp && !it.isInput }.inManualOrder(category.appKeys)
            CategoryType.ALL_APPS -> byLabel.filter { !it.isInput }.inManualOrder(category.appKeys)
            CategoryType.INPUTS -> byLabel.filter { it.isInput }.inManualOrder(category.appKeys)
            CategoryType.WATCH_NEXT, CategoryType.SHORTCUTS, CategoryType.APP_TOOLS,
            CategoryType.SYSTEM, CategoryType.ABOUT -> emptyList()
        }
        val sorted = when (category.sort) {
            CategorySort.DEFAULT -> natural
            CategorySort.NAME -> natural.sortedBy { it.label.lowercase() }
            CategorySort.RECENT -> natural.sortedByDescending(::lastUsed)
            CategorySort.MOST_USED -> natural.sortedByDescending(::launches)
            CategorySort.RANDOM -> natural.shuffled(Random(sessionSeed xor category.id.hashCode()))
        }
        HomeRow(category, if (category.maxItems > 0) sorted.take(category.maxItems) else sorted)
            .takeIf { it.apps.isNotEmpty() }
    }
}
