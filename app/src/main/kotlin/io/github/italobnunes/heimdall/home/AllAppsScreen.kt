package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.countString
import kotlinx.coroutines.android.awaitFrame

/**
 * Todos os apps instalados (de TV e de celular), em ordem alfabética, numa grade.
 * Apps ocultos ficam de fora; eles voltam em Ajustes › Apps ocultos.
 */
@Composable
fun AllAppsScreen(
    config: LauncherConfig,
    apps: List<AppEntry>,
    visuals: AppVisuals,
    actions: HomeActions,
) {
    val list = remember(config, apps) {
        visibleApps(config, apps).filter { !it.isInput }.sortedBy { it.label.lowercase() }
    }
    val first = remember { FocusRequester() }
    var menu by remember { mutableStateOf<AppEntry?>(null) }
    val styles = LocalElementStyles.current
    val size = cardSize(config.cards.shape, config.cards.size)
    val spacing = config.cards.spacing.dp
    val favorites = config.categories.firstOrNull { it.id == Category.FAVORITES_ID }

    Column(Modifier.fillMaxSize()) {
        Text(
            text = styles.categoryTitle.text(stringResource(R.string.shortcut_all_apps)) +
                "  ·  " + countString(R.plurals.common_apps_count, list.size),
            style = styles.categoryTitle.style,
            modifier = Modifier.padding(start = 48.dp, top = 32.dp, bottom = 8.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(size.width),
            // Respiro para o zoom e o brilho do card focado não serem cortados.
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            itemsIndexed(list, key = { _, app -> app.key }) { index, app ->
                AppCard(
                    app = app,
                    style = config.cards,
                    override = config.cardOverrides[app.key],
                    visuals = visuals,
                    onClick = { actions.launch(app) },
                    onLongClick = { actions.guardSettings { menu = app } },
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                )
            }
        }
    }

    LaunchedEffect(list.isNotEmpty()) {
        if (list.isNotEmpty()) {
            awaitFrame()
            runCatching { first.requestFocus() }
        }
    }

    menu?.let { app ->
        OptionsDialog(
            title = app.label,
            options = buildList {
                if (favorites != null) {
                    if (app.key in favorites.appKeys) {
                        add(MenuOption(stringResource(R.string.home_remove_favorite)) { actions.setFavorite(app, false) })
                    } else {
                        add(MenuOption(stringResource(R.string.home_add_favorite)) { actions.setFavorite(app, true) })
                    }
                }
                add(MenuOption(stringResource(R.string.home_customize_card)) { actions.customizeCard(app) })
                add(MenuOption(stringResource(R.string.home_hide_app)) { actions.hide(app) })
                add(MenuOption(stringResource(R.string.home_app_info)) { actions.openAppInfo(app) })
                add(MenuOption(stringResource(R.string.home_uninstall)) { actions.uninstall(app) })
            },
            onDismiss = { if (menu === app) menu = null },
        )
    }
}
