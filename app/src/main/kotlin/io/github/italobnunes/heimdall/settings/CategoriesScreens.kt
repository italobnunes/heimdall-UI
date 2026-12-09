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
    data class Actions(val category: Category) : CategoryDialog
    data class Rename(val category: Category) : CategoryDialog
    data class Delete(val category: Category) : CategoryDialog
    data object Create : CategoryDialog
    data object AddDynamic : CategoryDialog
}

@Composable
fun CategoriesScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    var dialog by remember { mutableStateOf<CategoryDialog?>(null) }

    SettingsPage("Categorias", "A ordem aqui é a ordem das fileiras na tela inicial") {
        items(config.categories, key = { it.id }) { cat ->
            val detail = if (cat.type == CategoryType.CUSTOM) "${cat.appKeys.size} apps" else "Automática · ${cat.type.label}"
            SettingItem(cat.name, description = detail) { dialog = CategoryDialog.Actions(cat) }
        }
        item { SettingItem("+ Nova categoria personalizada") { dialog = CategoryDialog.Create } }
        item { SettingItem("+ Adicionar categoria automática") { dialog = CategoryDialog.AddDynamic } }
        item { SettingNote("Categorias vazias não aparecem na tela inicial.") }
    }

    when (val d = dialog) {
        null -> Unit
        is CategoryDialog.Actions -> {
            val cat = d.category
            val index = config.categories.indexOfFirst { it.id == cat.id }
            OptionsDialog(
                title = cat.name,
                options = buildList {
                    if (cat.type == CategoryType.CUSTOM) add(MenuOption("Escolher apps…") { navigate(Screen.CategoryApps(cat.id)) })
                    add(MenuOption("Renomear…") { dialog = CategoryDialog.Rename(cat) })
                    if (index > 0) add(MenuOption("Mover para cima") { container.edit { moveCategory(cat.id, -1) } })
                    if (index < config.categories.lastIndex) add(MenuOption("Mover para baixo") { container.edit { moveCategory(cat.id, +1) } })
                    add(MenuOption("Excluir categoria") { dialog = CategoryDialog.Delete(cat) })
                },
                onDismiss = { if (dialog === d) dialog = null },
            )
        }
        is CategoryDialog.Rename -> TextInputDialog(
            title = "Renomear categoria",
            initial = d.category.name,
            onConfirm = { name -> container.edit { renameCategory(d.category.id, name) } },
            onDismiss = { if (dialog === d) dialog = null },
        )
        is CategoryDialog.Delete -> ConfirmDialog(
            title = "Excluir \"${d.category.name}\"? Os apps continuam instalados.",
            confirmLabel = "Excluir",
            onConfirm = { container.edit { deleteCategory(d.category.id) } },
            onDismiss = { if (dialog === d) dialog = null },
        )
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
