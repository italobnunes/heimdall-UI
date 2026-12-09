package io.github.italobnunes.heimdall.settings

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryLayout
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.home.visibleApps
import io.github.italobnunes.heimdall.ui.AppIcon
import io.github.italobnunes.heimdall.ui.ConfirmDialog
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import io.github.italobnunes.heimdall.ui.TextInputDialog

private sealed interface CategoryDialog {
    data object Create : CategoryDialog
    data object AddDynamic : CategoryDialog
}

private val ITEM_LIMITS = listOf(0, 6, 12, 24, 48)
private val ROW_LIMITS = listOf(0, 1, 2, 3, 4)

/** Ajustes de uma categoria: nome, apps, ordenação, exibição, limites e posição. */
@Composable
fun CategoryEditScreen(categoryId: String, config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit, back: () -> Unit) {
    val cat = config.categories.firstOrNull { it.id == categoryId } ?: return
    val index = config.categories.indexOfFirst { it.id == categoryId }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    fun edit(transform: (Category) -> Category) = container.edit {
        update { c -> c.copy(categories = c.categories.map { if (it.id == categoryId) transform(it) else it }) }
    }
    val isStart = config.startCategoryId == cat.id

    SettingsPage(cat.name, if (cat.type == CategoryType.CUSTOM) "Categoria personalizada" else "Automática · ${cat.type.label}") {
        if (cat.type == CategoryType.CUSTOM) {
            item { SettingItem("Escolher apps…", "${cat.appKeys.size}") { navigate(Screen.CategoryApps(cat.id)) } }
        }
        item { SettingItem("Renomear…") { rename = true } }
        item {
            SettingItem(
                "Ordenação",
                if (cat.sort == CategorySort.DEFAULT && cat.type == CategoryType.CUSTOM) "Manual" else cat.sort.label,
                if (cat.type == CategoryType.CUSTOM) "\"Manual\" segue a ordem que você definiu" else null,
            ) { edit { it.copy(sort = CategorySort.entries.next(it.sort)) } }
        }
        item { SettingItem("Exibição", cat.layout.label) { edit { it.copy(layout = CategoryLayout.entries.next(it.layout)) } } }
        item {
            SettingItem("Limite de apps", if (cat.maxItems == 0) "Sem limite" else "${cat.maxItems}") {
                edit { it.copy(maxItems = ITEM_LIMITS.next(ITEM_LIMITS.minBy { l -> kotlin.math.abs(l - it.maxItems) })) }
            }
        }
        if (cat.layout == CategoryLayout.GRID) {
            item {
                SettingItem("Linhas da grade", if (cat.maxRows == 0) "Sem limite" else "${cat.maxRows}") {
                    edit { it.copy(maxRows = ROW_LIMITS.next(ROW_LIMITS.minBy { l -> kotlin.math.abs(l - it.maxRows) })) }
                }
            }
        }
        item {
            SettingItem("Categoria inicial", if (isStart) "Sim" else "Não", "Recebe o foco ao abrir o launcher e ao apertar Home") {
                container.edit { update { it.copy(startCategoryId = if (isStart) null else cat.id) } }
            }
        }
        if (index > 0) item { SettingItem("Mover para cima") { container.edit { moveCategory(cat.id, -1) } } }
        if (index < config.categories.lastIndex) item { SettingItem("Mover para baixo") { container.edit { moveCategory(cat.id, +1) } } }
        item { SettingItem("Excluir categoria") { delete = true } }
    }

    if (rename) {
        TextInputDialog(
            title = "Renomear categoria",
            initial = cat.name,
            onConfirm = { name -> container.edit { renameCategory(cat.id, name) } },
            onDismiss = { rename = false },
        )
    }
    if (delete) {
        ConfirmDialog(
            title = "Excluir \"${cat.name}\"? Os apps continuam instalados.",
            confirmLabel = "Excluir",
            onConfirm = {
                container.edit {
                    update { c -> c.copy(startCategoryId = c.startCategoryId.takeIf { it != cat.id }) }
                    deleteCategory(cat.id)
                }
                back()
            },
            onDismiss = { delete = false },
        )
    }
}

@Composable
fun CategoriesScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    var dialog by remember { mutableStateOf<CategoryDialog?>(null) }

    SettingsPage("Categorias", "A ordem aqui é a ordem das fileiras na tela inicial") {
        items(config.categories, key = { it.id }) { cat ->
            val detail = buildList {
                add(if (cat.type == CategoryType.CUSTOM) (if (cat.appKeys.size == 1) "1 app" else "${cat.appKeys.size} apps") else "Automática · ${cat.type.label}")
                add(cat.layout.label)
                if (cat.id == config.startCategoryId) add("inicial")
            }.joinToString(" · ")
            SettingItem(cat.name, description = detail) { navigate(Screen.CategoryEdit(cat.id)) }
        }
        item { SettingItem("+ Nova categoria personalizada") { dialog = CategoryDialog.Create } }
        item { SettingItem("+ Adicionar categoria automática") { dialog = CategoryDialog.AddDynamic } }
        item { SettingNote("Categorias vazias não aparecem na tela inicial.") }
    }

    when (val d = dialog) {
        null -> Unit
        CategoryDialog.Create -> TextInputDialog(
            title = "Nome da nova categoria",
            initial = "",
            onConfirm = { name -> container.edit { addCategory(name) } },
            onDismiss = { if (dialog === d) dialog = null },
        )
        CategoryDialog.AddDynamic -> OptionsDialog(
            title = "Categoria automática",
            options = CategoryType.entries.filter { it != CategoryType.CUSTOM }.map { type ->
                MenuOption(type.label) { container.edit { addCategory(type.label, type) } }
            },
            onDismiss = { if (dialog === d) dialog = null },
        )
    }
}

/** Marca/desmarca os apps de uma categoria personalizada (a ordem segue a ordem em que foram marcados). */
@Composable
fun CategoryAppsScreen(categoryId: String, config: LauncherConfig, apps: List<AppEntry>, container: AppContainer) {
    val category = config.categories.firstOrNull { it.id == categoryId } ?: return
    val all = visibleApps(config, apps).sortedBy { it.label.lowercase() }

    SettingsPage(category.name, "OK marca ou desmarca · ${category.appKeys.size} apps na categoria") {
        items(all, key = { it.key }) { app ->
            val inCategory = app.key in category.appKeys
            SettingItem(
                title = app.label,
                value = if (inCategory) "✓" else null,
                selected = inCategory,
                leading = { AppIcon(app, container.visuals) },
            ) {
                container.edit {
                    if (inCategory) removeFromCategory(categoryId, app.key) else addToCategory(categoryId, app.key)
                }
            }
        }
    }
}
