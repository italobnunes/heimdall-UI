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
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.ClockFormat
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.WallpaperType
import io.github.italobnunes.heimdall.home.WallpaperPresets
import io.github.italobnunes.heimdall.ui.AppIcon
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import java.io.File

/** Próximo valor de uma lista circular (para itens que alternam opções a cada OK). */
fun <T> List<T>.next(current: T): T = this[(indexOf(current) + 1).mod(size)]

@Composable
fun SettingsMainScreen(
    config: LauncherConfig,
    homeButtonActive: Boolean,
    navigate: (Screen) -> Unit,
    openSystemSettings: () -> Unit,
    info: BuildConfigInfo,
) {
    SettingsPage("Ajustes", "Heimdall UI ${info.versionName}") {
        item { SettingItem("Categorias", "${config.categories.size}", "Criar, renomear, ordenar e escolher apps") { navigate(Screen.Categories) } }
        item { SettingItem("Wallpaper", config.wallpaper.type.label, "Imagem, cor ou degradê de fundo") { navigate(Screen.Wallpaper) } }
        item { SettingItem("Cards", config.cards.shape.label, "Formato, tamanho, cantos e nomes") { navigate(Screen.Cards) } }
        item { SettingItem("Relógio", config.clock.format.label) { navigate(Screen.Clock) } }
        item { SettingItem("Apps ocultos", "${config.hiddenApps.size}") { navigate(Screen.HiddenApps) } }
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
fun WallpaperSettingsScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    val wp = config.wallpaper
    var dialog by remember { mutableStateOf<String?>(null) }

    SettingsPage("Wallpaper", "Atual: ${wp.type.label}") {
        item {
            SettingItem(
                "Escolher imagem…",
                value = if (wp.type == WallpaperType.IMAGE) wp.imagePath?.let { File(it).name } else null,
                description = "Do armazenamento interno ou de um pendrive (JPG, PNG, WebP)",
                selected = wp.type == WallpaperType.IMAGE,
            ) { navigate(Screen.WallpaperImagePicker) }
        }
        item {
            SettingItem(
                "Degradê",
                value = WallpaperPresets.gradients.getOrNull(wp.gradientIndex)?.first,
                selected = wp.type == WallpaperType.GRADIENT,
            ) { dialog = "gradient" }
        }
        item {
            SettingItem(
                "Cor sólida",
                value = WallpaperPresets.colors.firstOrNull { it.second == wp.color }?.first,
                selected = wp.type == WallpaperType.COLOR,
            ) { dialog = "color" }
        }
        item {
            val steps = listOf(0f, 0.2f, 0.35f, 0.5f, 0.7f)
            val current = steps.minBy { kotlin.math.abs(it - wp.dim) }
            SettingItem("Escurecimento", "${(current * 100).toInt()}%", "Deixa os cards mais legíveis sobre o fundo") {
                container.edit { update { it.copy(wallpaper = it.wallpaper.copy(dim = steps.next(current))) } }
            }
        }
    }

    when (dialog) {
        "gradient" -> OptionsDialog(
            "Escolha um degradê",
            WallpaperPresets.gradients.mapIndexed { i, (name, _) ->
                MenuOption(name) {
                    container.edit { update { it.copy(wallpaper = it.wallpaper.copy(type = WallpaperType.GRADIENT, gradientIndex = i)) } }
                }
            },
            onDismiss = { dialog = null },
        )
        "color" -> OptionsDialog(
            "Escolha uma cor",
            WallpaperPresets.colors.map { (name, color) ->
                MenuOption(name) {
                    container.edit { update { it.copy(wallpaper = it.wallpaper.copy(type = WallpaperType.COLOR, color = color)) } }
                }
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
fun CardSettingsScreen(config: LauncherConfig, container: AppContainer) {
    val cards = config.cards
    fun edit(transform: (io.github.italobnunes.heimdall.core.model.CardStyle) -> io.github.italobnunes.heimdall.core.model.CardStyle) =
        container.edit { update { it.copy(cards = transform(it.cards)) } }

    SettingsPage("Cards", "Aperte OK para alternar entre as opções") {
        item { SettingItem("Formato", cards.shape.label) { edit { it.copy(shape = CardShape.entries.next(it.shape)) } } }
        item { SettingItem("Tamanho", cards.size.label) { edit { it.copy(size = CardSize.entries.next(it.size)) } } }
        item {
            val radii = listOf(0, 6, 12, 20, 28)
            val current = radii.minBy { kotlin.math.abs(it - cards.cornerRadius) }
            SettingItem("Cantos arredondados", "${cards.cornerRadius} dp") { edit { it.copy(cornerRadius = radii.next(current)) } }
        }
        item { SettingItem("Nome do app", cards.labelMode.label) { edit { it.copy(labelMode = LabelMode.entries.next(it.labelMode)) } } }
        item { SettingNote("Imagens personalizadas por card e pacotes de ícones chegam na Fase 3.") }
    }
}

@Composable
fun ClockSettingsScreen(config: LauncherConfig, container: AppContainer) {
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
