package io.github.italobnunes.heimdall.homekey

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage

@Composable
fun HomeButtonScreen(
    config: LauncherConfig,
    serviceEnabled: Boolean,
    container: AppContainer,
    openAccessibilitySettings: () -> Unit,
    openHomeSettings: () -> Unit,
) {
    val context = LocalContext.current
    val component = remember { HomeLaunchers.serviceComponent(context).flattenToShortString() }
    val stock = remember { HomeLaunchers.installedStockLauncher(context) }
    val hk = config.homeKey

    SettingsPage(stringResource(R.string.settings_home_button), stringResource(R.string.settings_home_subtitle)) {
        item {
            SettingItem(
                stringResource(R.string.settings_home_accessibility),
                stringResource(if (serviceEnabled) R.string.settings_home_enabled else R.string.settings_home_disabled),
                stringResource(R.string.settings_home_accessibility_desc, stringResource(R.string.homekey_service_label)),
                selected = serviceEnabled,
            ) { openAccessibilitySettings() }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_home_intercept),
                stringResource(if (hk.interceptKey) R.string.common_yes else R.string.common_no),
                stringResource(R.string.settings_home_intercept_desc),
            ) {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(interceptKey = !it.homeKey.interceptKey)) } }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_home_replace_stock),
                stringResource(if (hk.replaceStockLauncher) R.string.common_yes else R.string.common_no),
                stringResource(R.string.settings_home_replace_stock_desc),
            ) {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(replaceStockLauncher = !it.homeKey.replaceStockLauncher)) } }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_home_open_on_wake),
                stringResource(if (hk.openOnWake) R.string.common_yes else R.string.common_no),
                stringResource(R.string.settings_home_open_on_wake_desc),
            ) {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(openOnWake = !it.homeKey.openOnWake)) } }
            }
        }
        item {
            SettingItem(
                stringResource(R.string.settings_home_choose_default),
                description = stringResource(R.string.settings_home_choose_default_desc),
            ) { openHomeSettings() }
        }
        item { SettingNote(stringResource(R.string.settings_home_adb_note)) }
        item { SettingNote(stringResource(R.string.settings_home_adb_connect), monospace = true) }
        item { SettingNote("adb shell settings put secure enabled_accessibility_services $component", monospace = true) }
        item { SettingNote("adb shell settings put secure accessibility_enabled 1", monospace = true) }
        if (stock != null) {
            item { SettingNote(stringResource(R.string.settings_home_disable_stock_note)) }
            item { SettingNote("adb shell pm disable-user --user 0 $stock", monospace = true) }
        }
    }
}
