package io.github.italobnunes.heimdall.settings

import android.app.Activity
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.AppLanguage
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.BuildConfigInfo
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.ClockFormat
import io.github.italobnunes.heimdall.core.model.FontConfig
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.TextElement
import io.github.italobnunes.heimdall.ui.AppIcon
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import io.github.italobnunes.heimdall.ui.label

/** Próximo valor de uma lista circular (para itens que alternam opções a cada OK). */
fun <T> List<T>.next(current: T): T = this[(indexOf(current) + 1).mod(size)]

private val IDLE_STEPS = listOf(0, 5, 10, 30, 60)

@Composable
fun SettingsMainScreen(
    config: LauncherConfig,
    homeButtonActive: Boolean,
    navigate: (Screen) -> Unit,
    openSystemSettings: () -> Unit,
    info: BuildConfigInfo,
    onEditConfig: ((LauncherConfig) -> LauncherConfig) -> Unit,
) {
    val activity = LocalContext.current as Activity
    var choosingLanguage by remember { mutableStateOf(false) }
    SettingsPage(stringResource(R.string.settings_title), "Heimdall UI ${info.versionName}") {
        item {
            SettingItem(
                stringResource(R.string.settings_categories),
                "${config.categories.size}",
                stringResource(R.string.settings_categories_desc),
            ) { navigate(Screen.Categories) }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_wallpaper),
                config.wallpaper.type.label(),
                stringResource(R.string.settings_wallpaper_desc),
            ) { navigate(Screen.Wallpaper) }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_cards),
                config.cards.shape.label(),
                stringResource(R.string.settings_cards_desc),
            ) { navigate(Screen.Cards) }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_fonts),
                stringResource(if (config.fonts == FontConfig()) R.string.settings_fonts_default else R.string.settings_fonts_custom),
                stringResource(R.string.settings_fonts_desc),
            ) { navigate(Screen.Fonts) }
        }
        item { SettingItem(stringResource(R.string.settings_clock), config.clock.format.label()) { navigate(Screen.Clock) } }
        item { SettingItem(stringResource(R.string.settings_hidden_apps), "${config.hiddenApps.size}") { navigate(Screen.HiddenApps) } }
        item {
            SettingItem(
                stringResource(R.string.settings_screen_protection),
                if (config.idleDimMinutes == 0) {
                    stringResource(R.string.settings_screen_protection_off)
                } else {
                    stringResource(R.string.settings_screen_protection_after, config.idleDimMinutes)
                },
                stringResource(R.string.settings_screen_protection_desc),
            ) {
                onEditConfig { it.copy(idleDimMinutes = IDLE_STEPS.next(IDLE_STEPS.minBy { s -> kotlin.math.abs(s - it.idleDimMinutes) })) }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_backup),
                description = stringResource(R.string.settings_backup_desc),
            ) { navigate(Screen.Backup) }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_parental),
                stringResource(if (config.parental.hasPin) R.string.settings_active else R.string.common_off),
                stringResource(R.string.settings_parental_desc),
            ) { navigate(Screen.Parental) }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_home_button),
                stringResource(if (homeButtonActive) R.string.settings_active else R.string.settings_inactive),
                stringResource(R.string.settings_home_button_desc),
            ) { navigate(Screen.HomeButton) }
        }
        item {
            SettingItem(stringResource(R.string.language_title), languageName(AppLanguage.get(activity))) { choosingLanguage = true }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_tv_settings),
                description = stringResource(R.string.settings_tv_settings_desc),
            ) { openSystemSettings() }
        }
    }

    if (choosingLanguage) {
        val names = AppLanguage.CHOICES.map { languageName(it) }
        OptionsDialog(
            title = stringResource(R.string.language_title),
            options = AppLanguage.CHOICES.mapIndexed { i, tag -> MenuOption(names[i]) { AppLanguage.set(activity, tag) } },
            onDismiss = { choosingLanguage = false },
        )
    }
}

@Composable
private fun languageName(tag: String): String = when (tag) {
    "pt" -> stringResource(R.string.language_pt)
    "en" -> stringResource(R.string.language_en)
    else -> stringResource(R.string.language_system)
}

@Composable
fun ClockSettingsScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    val clock = config.clock
    SettingsPage(stringResource(R.string.settings_clock)) {
        item {
            SettingItem(stringResource(R.string.settings_clock_format), clock.format.label()) {
                container.edit { update { it.copy(clock = it.clock.copy(format = ClockFormat.entries.next(it.clock.format))) } }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_clock_show_date),
                stringResource(if (clock.showDate) R.string.common_yes else R.string.common_no),
            ) {
                container.edit { update { it.copy(clock = it.clock.copy(showDate = !it.clock.showDate)) } }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_clock_time_font),
                description = stringResource(R.string.settings_clock_time_font_desc),
            ) {
                navigate(Screen.FontElementEditor(TextElement.CLOCK))
            }
        }
        item { SettingItem(stringResource(R.string.settings_clock_date_font)) { navigate(Screen.FontElementEditor(TextElement.DATE)) } }
    }
}

@Composable
fun HiddenAppsScreen(config: LauncherConfig, apps: List<AppEntry>, container: AppContainer) {
    val hidden = apps.filter { it.key in config.hiddenApps }
    SettingsPage(stringResource(R.string.settings_hidden_apps), stringResource(R.string.settings_hidden_apps_subtitle)) {
        if (hidden.isEmpty()) {
            item { SettingNote(stringResource(R.string.settings_hidden_apps_empty)) }
        }
        items(hidden, key = { it.key }) { app ->
            SettingItem(app.label, stringResource(R.string.settings_hidden_apps_show), leading = { AppIcon(app, container.visuals) }) {
                container.edit { setHidden(app.key, false) }
            }
        }
    }
}
