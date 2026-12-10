package io.github.italobnunes.heimdall.settings

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryLayout
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.manualOrder
import io.github.italobnunes.heimdall.core.model.shortcuts
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.home.visibleApps
import io.github.italobnunes.heimdall.ui.countString
import io.github.italobnunes.heimdall.ui.AppIcon
import io.github.italobnunes.heimdall.ui.ConfirmDialog
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import io.github.italobnunes.heimdall.ui.TextInputDialog
import io.github.italobnunes.heimdall.ui.displayName
import io.github.italobnunes.heimdall.ui.label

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

    val catName = cat.displayName()
    SettingsPage(
        catName,
        if (cat.type == CategoryType.CUSTOM) {
            stringResource(R.string.settings_category_custom)
        } else {
            stringResource(R.string.settings_category_automatic, cat.type.label())
        },
    ) {
        item {
            SettingItem(
                stringResource(R.string.settings_category_visible),
                stringResource(if (cat.hidden) R.string.common_no else R.string.common_yes),
                stringResource(R.string.settings_category_visible_desc),
            ) { edit { it.copy(hidden = !it.hidden) } }
        }
        if (cat.type == CategoryType.CUSTOM) {
            item {
                SettingItem(stringResource(R.string.settings_category_choose_apps), "${cat.appKeys.size}") {
                    navigate(Screen.CategoryApps(cat.id))
                }
            }
        }
        item { SettingItem(stringResource(R.string.settings_category_rename)) { rename = true } }
        // A fileira "Configuração" tem atalhos fixos: ordenação, exibição e limites não se aplicam.
        val fixedRow = cat.type.shortcuts != null || cat.type == CategoryType.WATCH_NEXT
        if (!fixedRow) item {
            SettingItem(
                stringResource(R.string.settings_category_sort),
                if (cat.sort == CategorySort.DEFAULT && cat.type.manualOrder) {
                    stringResource(R.string.settings_category_sort_manual)
                } else {
                    cat.sort.label()
                },
                if (cat.type.manualOrder) stringResource(R.string.settings_category_sort_manual_desc) else null,
            ) { edit { it.copy(sort = CategorySort.entries.next(it.sort)) } }
        }
        if (!fixedRow) item {
            SettingItem(stringResource(R.string.settings_category_layout), cat.layout.label()) {
                edit { it.copy(layout = CategoryLayout.entries.next(it.layout)) }
            }
        }
        if (cat.type.shortcuts == null) item {
            SettingItem(
                stringResource(R.string.settings_category_max_items),
                if (cat.maxItems == 0) stringResource(R.string.settings_category_no_limit) else "${cat.maxItems}",
            ) {
                edit { it.copy(maxItems = ITEM_LIMITS.next(ITEM_LIMITS.minBy { l -> kotlin.math.abs(l - it.maxItems) })) }
            }
        }
        if (cat.layout == CategoryLayout.GRID && !fixedRow) {
            item {
                SettingItem(
                    stringResource(R.string.settings_category_grid_rows),
                    if (cat.maxRows == 0) stringResource(R.string.settings_category_no_limit) else "${cat.maxRows}",
                ) {
                    edit { it.copy(maxRows = ROW_LIMITS.next(ROW_LIMITS.minBy { l -> kotlin.math.abs(l - it.maxRows) })) }
                }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_category_start),
                stringResource(if (isStart) R.string.common_yes else R.string.common_no),
                stringResource(R.string.settings_category_start_desc),
            ) {
                container.edit { update { it.copy(startCategoryId = if (isStart) null else cat.id) } }
            }
        }
        if (index > 0) {
            item { SettingItem(stringResource(R.string.settings_category_move_up)) { container.edit { moveCategory(cat.id, -1) } } }
        }
        if (index < config.categories.lastIndex) {
            item { SettingItem(stringResource(R.string.settings_category_move_down)) { container.edit { moveCategory(cat.id, +1) } } }
        }
        item { SettingItem(stringResource(R.string.settings_category_delete)) { delete = true } }
    }

    if (rename) {
        TextInputDialog(
            title = stringResource(R.string.settings_category_rename_title),
            initial = catName,
            // Confirmar sem mudar o nome mantém o nome traduzido automático (não fixa o texto atual).
            onConfirm = { name -> if (name.trim() != catName) container.edit { renameCategory(cat.id, name) } },
            onDismiss = { rename = false },
        )
    }
    if (delete) {
        ConfirmDialog(
            title = stringResource(R.string.settings_category_delete_confirm, catName),
            confirmLabel = stringResource(R.string.settings_delete),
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

    SettingsPage(stringResource(R.string.settings_categories), stringResource(R.string.settings_categories_subtitle)) {
        items(config.categories, key = { it.id }) { cat ->
            val kind = if (cat.type == CategoryType.CUSTOM) {
                countString(R.plurals.common_apps_count, cat.appKeys.size)
            } else {
                stringResource(R.string.settings_category_automatic, cat.type.label())
            }
            val layout = cat.layout.label()
            val startTag = stringResource(R.string.settings_categories_start_tag)
            val hiddenTag = stringResource(R.string.settings_categories_hidden_tag)
            val detail = buildList {
                if (cat.hidden) add(hiddenTag)
                add(kind)
                add(layout)
                if (cat.id == config.startCategoryId) add(startTag)
            }.joinToString(" · ")
            SettingItem(cat.displayName(), description = detail) { navigate(Screen.CategoryEdit(cat.id)) }
        }
        item { SettingItem(stringResource(R.string.settings_categories_new_custom)) { dialog = CategoryDialog.Create } }
        item { SettingItem(stringResource(R.string.settings_categories_add_automatic)) { dialog = CategoryDialog.AddDynamic } }
        item { SettingNote(stringResource(R.string.settings_categories_empty_note)) }
    }

    when (val d = dialog) {
        null -> Unit
        CategoryDialog.Create -> TextInputDialog(
            title = stringResource(R.string.settings_categories_new_name),
            initial = "",
            onConfirm = { name -> container.edit { addCategory(name) } },
            onDismiss = { if (dialog === d) dialog = null },
        )
        CategoryDialog.AddDynamic -> OptionsDialog(
            title = stringResource(R.string.settings_categories_automatic_title),
            options = CategoryType.entries.filter { it != CategoryType.CUSTOM }.map { type ->
                MenuOption(type.label()) { container.edit { addCategory("", type) } }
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

    SettingsPage(
        category.displayName(),
        countString(R.plurals.settings_category_apps_subtitle, category.appKeys.size),
    ) {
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
