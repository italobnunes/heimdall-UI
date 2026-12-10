package io.github.italobnunes.heimdall.parental

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.ParentalConfig
import io.github.italobnunes.heimdall.ui.countString
import io.github.italobnunes.heimdall.ui.AppIcon
import io.github.italobnunes.heimdall.ui.ConfirmDialog
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage

private sealed interface ParentalDialog {
    /** Criar ou trocar o PIN: primeiro digita, depois confirma. */
    data class NewPin(val first: String? = null) : ParentalDialog
    data object Remove : ParentalDialog
    data class Hour(val start: Boolean) : ParentalDialog
}

private fun hourLabel(h: Int) = "%02d:00".format(h)

@Composable
fun ParentalScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    val p = config.parental
    var dialog by remember { mutableStateOf<ParentalDialog?>(null) }
    fun edit(transform: (ParentalConfig) -> ParentalConfig) =
        container.edit { update { it.copy(parental = transform(it.parental)) } }

    // Criar ou remover o PIN troca os itens e o item focado some. Recriar a página descarta o foco
    // perdido e põe o foco no primeiro item.
    key(p.hasPin) { SettingsPage(stringResource(R.string.settings_parental), stringResource(R.string.settings_parental_subtitle)) {
        if (!p.hasPin) {
            item {
                SettingItem(
                    stringResource(R.string.settings_parental_create_pin),
                    description = stringResource(R.string.settings_parental_pin_digits, Pin.LENGTH),
                ) { dialog = ParentalDialog.NewPin() }
            }
        } else {
            item {
                val n = p.lockedApps.size
                SettingItem(
                    stringResource(R.string.settings_parental_locked_apps),
                    countString(R.plurals.common_apps_count, n),
                    stringResource(R.string.settings_parental_locked_apps_desc),
                ) { navigate(Screen.LockedApps) }
            }
            item {
                SettingItem(
                    stringResource(R.string.settings_parental_lock_settings),
                    stringResource(if (p.lockSettings) R.string.common_yes else R.string.common_no),
                    stringResource(R.string.settings_parental_lock_settings_desc),
                ) { edit { it.copy(lockSettings = !it.lockSettings) } }
            }
            item {
                SettingItem(
                    stringResource(R.string.settings_parental_schedule),
                    if (p.scheduleEnabled) {
                        stringResource(R.string.settings_parental_schedule_range, hourLabel(p.fromHour), hourLabel(p.toHour))
                    } else {
                        stringResource(R.string.settings_parental_all_day)
                    },
                    stringResource(R.string.settings_parental_schedule_desc),
                ) { edit { it.copy(scheduleEnabled = !it.scheduleEnabled) } }
            }
            if (p.scheduleEnabled) {
                item {
                    SettingItem(stringResource(R.string.settings_parental_lock_start), hourLabel(p.fromHour)) {
                        dialog = ParentalDialog.Hour(start = true)
                    }
                }
                item {
                    SettingItem(stringResource(R.string.settings_parental_lock_end), hourLabel(p.toHour)) {
                        dialog = ParentalDialog.Hour(start = false)
                    }
                }
            }
            item { SettingItem(stringResource(R.string.settings_parental_change_pin)) { dialog = ParentalDialog.NewPin() } }
            item {
                SettingItem(
                    stringResource(R.string.settings_parental_remove_pin),
                    description = stringResource(R.string.settings_parental_remove_pin_desc),
                ) { dialog = ParentalDialog.Remove }
            }
        }
        item { SettingNote(stringResource(R.string.settings_parental_note_scope)) }
        item { SettingNote(stringResource(R.string.settings_parental_note_forgot)) }
    } }

    when (val d = dialog) {
        null -> Unit
        is ParentalDialog.NewPin -> {
            val mismatch = stringResource(R.string.settings_parental_pin_mismatch)
            PinDialog(
                title = stringResource(if (d.first == null) R.string.settings_parental_new_pin else R.string.settings_parental_confirm_pin),
                subtitle = if (d.first == null) {
                    stringResource(R.string.settings_parental_choose_digits, Pin.LENGTH)
                } else {
                    stringResource(R.string.settings_parental_type_again)
                },
                countsAttempts = false,
                onEntered = { pin ->
                    when {
                        d.first == null -> {
                            dialog = ParentalDialog.NewPin(pin)
                            null
                        }
                        d.first != pin -> {
                            dialog = ParentalDialog.NewPin()
                            mismatch
                        }
                        else -> {
                            edit { Pin.withPin(it, pin) }
                            dialog = null
                            null
                        }
                    }
                },
                onDismiss = { dialog = null },
            )
        }
        ParentalDialog.Remove -> ConfirmDialog(
            title = stringResource(R.string.settings_parental_remove_confirm),
            confirmLabel = stringResource(R.string.settings_remove),
            onConfirm = { edit { ParentalConfig() } },
            onDismiss = { dialog = null },
        )
        is ParentalDialog.Hour -> OptionsDialog(
            title = stringResource(if (d.start) R.string.settings_parental_lock_start else R.string.settings_parental_lock_end),
            options = (0..23).map { h ->
                MenuOption(hourLabel(h)) {
                    edit { if (d.start) it.copy(fromHour = h) else it.copy(toHour = h) }
                }
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
fun LockedAppsScreen(config: LauncherConfig, apps: List<AppEntry>, container: AppContainer) {
    val locked = config.parental.lockedApps
    // Ordem fixa (alfabética): bloquear um item não o tira de baixo do foco.
    val sorted = remember(apps) { apps.sortedBy { it.label.lowercase() } }
    SettingsPage(stringResource(R.string.settings_parental_locked_apps), stringResource(R.string.settings_parental_locked_subtitle)) {
        items(sorted, key = { it.key }) { app ->
            val isLocked = app.key in locked
            val label = config.customLabels[app.key] ?: app.label
            SettingItem(
                label,
                stringResource(if (isLocked) R.string.settings_parental_locked else R.string.settings_parental_unlocked),
                selected = isLocked,
                leading = { AppIcon(app, container.visuals) },
            ) {
                container.edit {
                    update {
                        val set = it.parental.lockedApps
                        it.copy(parental = it.parental.copy(lockedApps = if (app.key in set) set - app.key else set + app.key))
                    }
                }
            }
        }
    }
}
