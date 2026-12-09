package io.github.italobnunes.heimdall.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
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
import io.github.italobnunes.heimdall.ui.label
import java.io.File
import kotlin.math.abs

private val DIM_STEPS = listOf(0f, 0.2f, 0.35f, 0.5f, 0.7f)
private val SATURATION_STEPS = listOf(1f, 0.7f, 0.4f, 0f)
private val INTERVALS = listOf(30, 60, 300, 900, 1800, 3600)

@Composable
private fun intervalLabel(sec: Int) =
    if (sec < 60) stringResource(R.string.visual_interval_seconds, sec)
    else if (sec < 3600) stringResource(R.string.visual_interval_minutes, sec / 60)
    else stringResource(R.string.visual_interval_hours, sec / 3600)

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

    SettingsPage(stringResource(R.string.visual_wallpaper_title), stringResource(R.string.visual_wallpaper_current, wp.type.label())) {
        item { SettingHeader(stringResource(R.string.visual_wallpaper_header_type)) }
        item {
            SettingItem(
                stringResource(R.string.visual_wallpaper_image),
                value = if (wp.type == WallpaperType.IMAGE) wp.imagePath?.let { File(it).name.substringAfter("wallpaper_") } else null,
                description = stringResource(R.string.visual_wallpaper_image_desc),
                selected = wp.type == WallpaperType.IMAGE,
            ) { navigate(Screen.WallpaperImagePicker) }
        }
        item {
            SettingItem(
                stringResource(R.string.visual_wallpaper_slideshow),
                value = if (wp.type == WallpaperType.SLIDESHOW) wp.folderPath?.let { File(it).name } else null,
                description = stringResource(R.string.visual_wallpaper_slideshow_desc),
                selected = wp.type == WallpaperType.SLIDESHOW,
            ) { navigate(Screen.WallpaperFolderPicker) }
        }
        item {
            SettingItem(
                stringResource(R.string.visual_wallpaper_gradient),
                value = WallpaperPresets.gradients.getOrNull(wp.gradientIndex)?.first?.let { stringResource(it) },
                selected = wp.type == WallpaperType.GRADIENT,
            ) { dialog = "gradient" }
        }
        item {
            SettingItem(
                stringResource(R.string.visual_wallpaper_color),
                value = WallpaperPresets.colors.firstOrNull { it.second == wp.color }?.first?.let { stringResource(it) },
                selected = wp.type == WallpaperType.COLOR,
            ) { dialog = "color" }
        }

        if (wp.type == WallpaperType.SLIDESHOW) {
            item { SettingHeader(stringResource(R.string.visual_wallpaper_header_slideshow)) }
            item {
                val current = INTERVALS.minBy { abs(it - wp.slideshowIntervalSec) }
                SettingItem(stringResource(R.string.visual_wallpaper_interval), intervalLabel(wp.slideshowIntervalSec)) {
                    edit { it.copy(slideshowIntervalSec = INTERVALS.next(current)) }
                }
            }
            item { SettingItem(stringResource(R.string.visual_wallpaper_order), wp.slideshowOrder.label()) { edit { it.copy(slideshowOrder = SlideshowOrder.entries.next(it.slideshowOrder)) } } }
            item { SettingItem(stringResource(R.string.visual_wallpaper_transition), wp.transition.label()) { edit { it.copy(transition = WallpaperTransition.entries.next(it.transition)) } } }
            item { SettingItem(stringResource(R.string.visual_wallpaper_next_photo), description = stringResource(R.string.visual_wallpaper_next_photo_desc)) { nextPhoto() } }
        }

        item { SettingHeader(stringResource(R.string.visual_wallpaper_header_appearance)) }
        if (isPhoto) {
            item {
                SettingItem(stringResource(R.string.visual_wallpaper_scale), wp.scaleMode.label(), stringResource(R.string.visual_wallpaper_scale_desc)) {
                    edit { it.copy(scaleMode = WallpaperScale.entries.next(it.scaleMode)) }
                }
            }
            item {
                val current = closest(SATURATION_STEPS, wp.saturation)
                SettingItem(stringResource(R.string.visual_wallpaper_saturation), "${(current * 100).toInt()}%", stringResource(R.string.visual_wallpaper_saturation_desc)) {
                    edit { it.copy(saturation = SATURATION_STEPS.next(current)) }
                }
            }
            item { SettingItem(stringResource(R.string.visual_wallpaper_blur), stringResource(if (wp.blur) R.string.common_yes else R.string.common_no), stringResource(R.string.visual_wallpaper_blur_desc)) { edit { it.copy(blur = !it.blur) } } }
        }
        item {
            val current = closest(DIM_STEPS, wp.dim)
            SettingItem(stringResource(R.string.visual_wallpaper_dim), "${(current * 100).toInt()}%", stringResource(R.string.visual_wallpaper_dim_desc)) {
                edit { it.copy(dim = DIM_STEPS.next(current)) }
            }
        }
        if (isPhoto) item { SettingNote(stringResource(R.string.visual_wallpaper_formats_note)) }
    }

    when (dialog) {
        "gradient" -> OptionsDialog(
            stringResource(R.string.visual_wallpaper_choose_gradient),
            WallpaperPresets.gradients.mapIndexed { i, (name, _) ->
                MenuOption(stringResource(name)) { edit { it.copy(type = WallpaperType.GRADIENT, gradientIndex = i) } }
            },
            onDismiss = { dialog = null },
        )
        "color" -> OptionsDialog(
            stringResource(R.string.visual_wallpaper_choose_color),
            WallpaperPresets.colors.map { (name, color) ->
                MenuOption(stringResource(name)) { edit { it.copy(type = WallpaperType.COLOR, color = color) } }
            },
            onDismiss = { dialog = null },
        )
    }
}
