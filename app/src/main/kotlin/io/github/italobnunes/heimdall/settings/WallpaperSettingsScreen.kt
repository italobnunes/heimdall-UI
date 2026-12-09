package io.github.italobnunes.heimdall.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.SlideshowOrder
import io.github.italobnunes.heimdall.core.model.WallpaperConfig
import io.github.italobnunes.heimdall.core.model.WallpaperScale
import io.github.italobnunes.heimdall.core.model.WallpaperTransition
import io.github.italobnunes.heimdall.core.model.WallpaperType
import io.github.italobnunes.heimdall.home.WallpaperPresets
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingHeader
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import java.io.File
import kotlin.math.abs

private val DIM_STEPS = listOf(0f, 0.2f, 0.35f, 0.5f, 0.7f)
private val SATURATION_STEPS = listOf(1f, 0.7f, 0.4f, 0f)
private val INTERVALS = listOf(30, 60, 300, 900, 1800, 3600)

private fun intervalLabel(sec: Int) = if (sec < 60) "$sec s" else if (sec < 3600) "${sec / 60} min" else "${sec / 3600} h"

private fun closest(steps: List<Float>, value: Float) = steps.minBy { abs(it - value) }

@Composable
fun WallpaperSettingsScreen(
    config: LauncherConfig,
    container: AppContainer,
    navigate: (Screen) -> Unit,
    nextPhoto: () -> Unit,
) {
    val wp = config.wallpaper
    val isPhoto = wp.type == WallpaperType.IMAGE || wp.type == WallpaperType.SLIDESHOW
    var dialog by remember { mutableStateOf<String?>(null) }

    fun edit(transform: (WallpaperConfig) -> WallpaperConfig) =
        container.edit { update { it.copy(wallpaper = transform(it.wallpaper)) } }

    SettingsPage("Wallpaper", "Atual: ${wp.type.label}") {
        item { SettingHeader("Tipo de fundo") }
        item {
            SettingItem(
                "Foto fixa…",
                value = if (wp.type == WallpaperType.IMAGE) wp.imagePath?.let { File(it).name.substringAfter("wallpaper_") } else null,
                description = "Uma foto do armazenamento interno ou de um pendrive",
                selected = wp.type == WallpaperType.IMAGE,
            ) { navigate(Screen.WallpaperImagePicker) }
        }
        item {
            SettingItem(
                "Slideshow de uma pasta…",
                value = if (wp.type == WallpaperType.SLIDESHOW) wp.folderPath?.let { File(it).name } else null,
                description = "As fotos da pasta se alternam no fundo",
                selected = wp.type == WallpaperType.SLIDESHOW,
            ) { navigate(Screen.WallpaperFolderPicker) }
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

        if (wp.type == WallpaperType.SLIDESHOW) {
            item { SettingHeader("Slideshow") }
            item {
                val current = INTERVALS.minBy { abs(it - wp.slideshowIntervalSec) }
                SettingItem("Trocar a cada", intervalLabel(wp.slideshowIntervalSec)) {
                    edit { it.copy(slideshowIntervalSec = INTERVALS.next(current)) }
                }
            }
            item { SettingItem("Ordem", wp.slideshowOrder.label) { edit { it.copy(slideshowOrder = SlideshowOrder.entries.next(it.slideshowOrder)) } } }
            item { SettingItem("Transição", wp.transition.label) { edit { it.copy(transition = WallpaperTransition.entries.next(it.transition)) } } }
            item { SettingItem("Próxima foto agora", description = "Na tela inicial: botão Play/Pause ou Avançar do controle") { nextPhoto() } }
        }

        item { SettingHeader("Aparência") }
        if (isPhoto) {
            item {
                SettingItem("Encaixe da foto", wp.scaleMode.label, "Ajustar mostra a foto inteira, com fundo desfocado") {
                    edit { it.copy(scaleMode = WallpaperScale.entries.next(it.scaleMode)) }
                }
            }
            item {
                val current = closest(SATURATION_STEPS, wp.saturation)
                SettingItem("Cores", "${(current * 100).toInt()}%", "0% deixa a foto em preto e branco") {
                    edit { it.copy(saturation = SATURATION_STEPS.next(current)) }
                }
            }
            item { SettingItem("Desfoque", if (wp.blur) "Sim" else "Não", "Fundo suave, que destaca os cards") { edit { it.copy(blur = !it.blur) } } }
        }
        item {
            val current = closest(DIM_STEPS, wp.dim)
            SettingItem("Escurecimento", "${(current * 100).toInt()}%", "Deixa os cards mais legíveis sobre o fundo") {
                edit { it.copy(dim = DIM_STEPS.next(current)) }
            }
        }
        if (isPhoto) item { SettingNote("Formatos aceitos: JPG, PNG, WebP e BMP.") }
    }

    when (dialog) {
        "gradient" -> OptionsDialog(
            "Escolha um degradê",
            WallpaperPresets.gradients.mapIndexed { i, (name, _) ->
                MenuOption(name) { edit { it.copy(type = WallpaperType.GRADIENT, gradientIndex = i) } }
            },
            onDismiss = { dialog = null },
        )
        "color" -> OptionsDialog(
            "Escolha uma cor",
            WallpaperPresets.colors.map { (name, color) ->
                MenuOption(name) { edit { it.copy(type = WallpaperType.COLOR, color = color) } }
            },
            onDismiss = { dialog = null },
        )
    }
}
