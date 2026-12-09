package io.github.italobnunes.heimdall.homekey

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.italobnunes.heimdall.AppContainer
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

    SettingsPage("Botão Home", "Faça o Heimdall abrir sempre que apertar Home no controle") {
        item {
            SettingItem(
                "Serviço de acessibilidade",
                if (serviceEnabled) "Ativado" else "Desativado",
                "Abra a acessibilidade da TV e ative \"Heimdall UI – botão Home\"",
                selected = serviceEnabled,
            ) { openAccessibilitySettings() }
        }
        item {
            SettingItem("Interceptar tecla Home", if (hk.interceptKey) "Sim" else "Não", "Desligue se o controle parar de responder ao Home") {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(interceptKey = !it.homeKey.interceptKey)) } }
            }
        }
        item {
            SettingItem(
                "Substituir launcher de fábrica",
                if (hk.replaceStockLauncher) "Sim" else "Não",
                "Reabre o Heimdall se a tela inicial original aparecer",
            ) {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(replaceStockLauncher = !it.homeKey.replaceStockLauncher)) } }
            }
        }
        item {
            SettingItem(
                "Abrir ao ligar a TV",
                if (hk.openOnWake) "Sim" else "Não",
                "Ao terminar de ligar e ao sair do standby",
            ) {
                container.edit { update { it.copy(homeKey = it.homeKey.copy(openOnWake = !it.homeKey.openOnWake)) } }
            }
        }
        item {
            SettingItem("Escolher tela inicial padrão", description = "Funciona só em TVs que permitem trocar o launcher") { openHomeSettings() }
        }
        item { SettingNote("Se a TV não deixar ativar o serviço pelo menu, use o ADB num computador:") }
        item { SettingNote("adb connect <IP-da-TV>", monospace = true) }
        item { SettingNote("adb shell settings put secure enabled_accessibility_services $component", monospace = true) }
        item { SettingNote("adb shell settings put secure accessibility_enabled 1", monospace = true) }
        if (stock != null) {
            item { SettingNote("Opcional, para desativar de vez a tela inicial original (reversível com pm enable):") }
            item { SettingNote("adb shell pm disable-user --user 0 $stock", monospace = true) }
        }
    }
}
