package io.github.italobnunes.heimdall.settings

import androidx.compose.foundation.lazy.items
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
    SettingsPage("Ajustes", "Heimdall UI ${info.versionName}") {
        item { SettingItem("Categorias", "${config.categories.size}", "Criar, renomear, ordenar e escolher apps") { navigate(Screen.Categories) } }
        item { SettingItem("Wallpaper", config.wallpaper.type.label, "Foto, slideshow, cor ou degradê de fundo") { navigate(Screen.Wallpaper) } }
        item { SettingItem("Cards", config.cards.shape.label, "Formato, pacote de ícones, efeitos de foco") { navigate(Screen.Cards) } }
        item {
            SettingItem(
                "Fontes",
                if (config.fonts == FontConfig()) "Padrão" else "Personalizadas",
                "Fonte da interface, estilo do relógio, títulos e nomes, fontes TTF/OTF",
            ) { navigate(Screen.Fonts) }
        }
        item { SettingItem("Relógio", config.clock.format.label) { navigate(Screen.Clock) } }
        item { SettingItem("Apps ocultos", "${config.hiddenApps.size}") { navigate(Screen.HiddenApps) } }
        item {
            SettingItem(
                "Proteção de tela",
                if (config.idleDimMinutes == 0) "Desligada" else "Após ${config.idleDimMinutes} min",
                "Escurece a tela inicial parada, contra marcas na tela (burn-in). Aperte OK para alternar",
            ) {
                onEditConfig { it.copy(idleDimMinutes = IDLE_STEPS.next(IDLE_STEPS.minBy { s -> kotlin.math.abs(s - it.idleDimMinutes) })) }
            }
        }
        item { SettingItem("Backup e temas", description = "Salvar, restaurar e compartilhar a configuração") { navigate(Screen.Backup) } }
        item {
            SettingItem(
                "Controle parental",
                if (config.parental.hasPin) "Ativo" else "Desligado",
                "PIN para abrir apps escolhidos e os ajustes",
            ) { navigate(Screen.Parental) }
        }
        item {
            SettingItem(
                "Botão Home",
                if (homeButtonActive) "Ativo" else "Inativo",
                "Fazer o Heimdall abrir ao apertar Home",
            ) { navigate(Screen.HomeButton) }
        }
        item { SettingItem("Configurações da TV", description = "Abre os ajustes do sistema") { openSystemSettings() } }
    }
}

@Composable
fun ClockSettingsScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    val clock = config.clock
    SettingsPage("Relógio") {
        item {
            SettingItem("Formato da hora", clock.format.label) {
                container.edit { update { it.copy(clock = it.clock.copy(format = ClockFormat.entries.next(it.clock.format))) } }
            }
        }
        item {
            SettingItem("Mostrar data", if (clock.showDate) "Sim" else "Não") {
                container.edit { update { it.copy(clock = it.clock.copy(showDate = !it.clock.showDate)) } }
            }
        }
        item {
            SettingItem("Fonte, cor e sombra da hora", description = "Também em Ajustes › Fontes") {
                navigate(Screen.FontElementEditor(TextElement.CLOCK))
            }
        }
        item { SettingItem("Fonte, cor e sombra da data") { navigate(Screen.FontElementEditor(TextElement.DATE)) } }
    }
}

@Composable
fun HiddenAppsScreen(config: LauncherConfig, apps: List<AppEntry>, container: AppContainer) {
    val hidden = apps.filter { it.key in config.hiddenApps }
    SettingsPage("Apps ocultos", "Aperte OK em um app para voltar a mostrá-lo") {
        if (hidden.isEmpty()) {
            item { SettingNote("Nenhum app oculto. Para ocultar, segure OK sobre um app na tela inicial.") }
        }
        items(hidden, key = { it.key }) { app ->
            SettingItem(app.label, "Mostrar", leading = { AppIcon(app, container.visuals) }) {
                container.edit { setHidden(app.key, false) }
            }
        }
    }
}
