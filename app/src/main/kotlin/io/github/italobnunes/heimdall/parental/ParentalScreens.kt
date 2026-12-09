package io.github.italobnunes.heimdall.parental

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.ParentalConfig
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

    SettingsPage("Controle parental", "Pede um PIN para abrir apps escolhidos e os ajustes do Heimdall") {
        if (!p.hasPin) {
            item { SettingItem("Criar PIN", description = "${Pin.LENGTH} dígitos") { dialog = ParentalDialog.NewPin() } }
        } else {
            item {
                val n = p.lockedApps.size
                SettingItem(
                    "Apps bloqueados",
                    if (n == 1) "1 app" else "$n apps",
                    "Também vale para entradas HDMI",
                ) { navigate(Screen.LockedApps) }
            }
            item {
                SettingItem(
                    "Proteger os ajustes",
                    if (p.lockSettings) "Sim" else "Não",
                    "Pede o PIN para abrir os ajustes e o menu dos cards",
                ) { edit { it.copy(lockSettings = !it.lockSettings) } }
            }
            item {
                SettingItem(
                    "Horário do bloqueio",
                    if (p.scheduleEnabled) "Das ${hourLabel(p.fromHour)} às ${hourLabel(p.toHour)}" else "O dia todo",
                    "Fora do horário, os apps bloqueados abrem sem PIN",
                ) { edit { it.copy(scheduleEnabled = !it.scheduleEnabled) } }
            }
            if (p.scheduleEnabled) {
                item { SettingItem("Início do bloqueio", hourLabel(p.fromHour)) { dialog = ParentalDialog.Hour(start = true) } }
                item { SettingItem("Fim do bloqueio", hourLabel(p.toHour)) { dialog = ParentalDialog.Hour(start = false) } }
            }
            item { SettingItem("Trocar PIN") { dialog = ParentalDialog.NewPin() } }
            item { SettingItem("Remover PIN", description = "Desliga o controle parental") { dialog = ParentalDialog.Remove } }
        }
        item {
            SettingNote(
                "O bloqueio vale dentro do Heimdall. Para impedir também a abertura pelos ajustes da TV, " +
                    "ative \"Proteger os ajustes\" e, se a TV tiver, use também o perfil restrito do sistema.",
            )
        }
        item { SettingNote("Esqueceu o PIN? Apague os dados do Heimdall nas configurações da TV (isso também apaga a personalização).") }
    }

    when (val d = dialog) {
        null -> Unit
        is ParentalDialog.NewPin -> PinDialog(
            title = if (d.first == null) "Novo PIN" else "Confirme o PIN",
            subtitle = if (d.first == null) "Escolha ${Pin.LENGTH} dígitos" else "Digite de novo",
            countsAttempts = false,
            onEntered = { pin ->
                when {
                    d.first == null -> {
                        dialog = ParentalDialog.NewPin(pin)
                        null
                    }
                    d.first != pin -> {
                        dialog = ParentalDialog.NewPin()
                        "Os PINs não conferem. Comece de novo"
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
        ParentalDialog.Remove -> ConfirmDialog(
            title = "Remover o PIN e desbloquear todos os apps?",
            confirmLabel = "Remover",
            onConfirm = { edit { ParentalConfig() } },
            onDismiss = { dialog = null },
        )
        is ParentalDialog.Hour -> OptionsDialog(
            title = if (d.start) "Início do bloqueio" else "Fim do bloqueio",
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
    SettingsPage("Apps bloqueados", "Aperte OK para bloquear ou liberar") {
        items(sorted, key = { it.key }) { app ->
            val isLocked = app.key in locked
            val label = config.customLabels[app.key] ?: app.label
            SettingItem(
                label,
                if (isLocked) "🔒 Bloqueado" else "Livre",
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
