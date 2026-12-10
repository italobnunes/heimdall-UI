package io.github.italobnunes.heimdall.install

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage

/**
 * "Instalar aplicativos de terceiros": mostra se a TV já permite instalar apps pelo Heimdall,
 * leva às telas do sistema que liberam isso e abre o seletor de APK.
 *
 * [resumeTick] muda quando o usuário volta das configurações do Android, para reler as permissões.
 */
@Composable
fun InstallerScreen(resumeTick: Int, onPickApk: () -> Unit) {
    val context = LocalContext.current
    val canInstall = remember(resumeTick) { ApkInstaller.canInstall(context) }
    val hasFiles = remember(resumeTick) { ApkInstaller.hasAllFilesAccess() }
    var blocked by remember { mutableStateOf(false) }
    var unknownSourcesFailed by remember { mutableStateOf(false) }
    var allFilesFailed by remember { mutableStateOf(false) }
    val allowed = stringResource(R.string.install_status_allowed)
    val notAllowed = stringResource(R.string.install_status_blocked)
    val packageName = context.packageName

    SettingsPage(
        stringResource(R.string.shortcut_install_apk),
        stringResource(R.string.install_subtitle),
        focusKey = listOf(canInstall, hasFiles),
    ) {
        item {
            SettingItem(stringResource(R.string.install_pick_apk), description = stringResource(R.string.install_pick_apk_desc)) {
                if (canInstall && hasFiles) onPickApk() else blocked = true
            }
        }
        item {
            SettingItem(
                stringResource(R.string.install_unknown_sources),
                if (canInstall) allowed else notAllowed,
                stringResource(R.string.install_unknown_sources_desc),
            ) {
                unknownSourcesFailed = !ApkInstaller.openUnknownSourcesSettings(context)
            }
        }
        if (unknownSourcesFailed) {
            item { SettingNote(stringResource(R.string.install_unknown_sources_manual)) }
        }
        if (ApkInstaller.needsAllFilesAccess()) {
            item {
                SettingItem(
                    stringResource(R.string.install_all_files),
                    if (hasFiles) allowed else notAllowed,
                    stringResource(R.string.install_all_files_desc),
                ) {
                    allFilesFailed = !ApkInstaller.openAllFilesSettings(context)
                }
            }
            if (allFilesFailed) {
                item { SettingNote(stringResource(R.string.install_all_files_adb, packageName), monospace = false) }
            }
        }
        item { SettingNote(stringResource(R.string.install_note)) }
    }

    if (blocked) {
        OptionsDialog(
            title = stringResource(if (!canInstall) R.string.install_blocked_title else R.string.install_files_blocked_title),
            options = listOf(
                MenuOption(stringResource(R.string.install_open_settings)) {
                    if (!canInstall) {
                        unknownSourcesFailed = !ApkInstaller.openUnknownSourcesSettings(context)
                    } else {
                        allFilesFailed = !ApkInstaller.openAllFilesSettings(context)
                    }
                },
                MenuOption(stringResource(R.string.common_cancel)) {},
            ),
            onDismiss = { blocked = false },
        )
    }
}
