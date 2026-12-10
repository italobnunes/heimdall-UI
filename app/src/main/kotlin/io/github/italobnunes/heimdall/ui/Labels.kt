package io.github.italobnunes.heimdall.ui

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.model.CardBackground
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryLayout
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.ClockFormat
import io.github.italobnunes.heimdall.core.model.FontWeightChoice
import io.github.italobnunes.heimdall.core.model.IconInBanner
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.core.model.SlideshowOrder
import io.github.italobnunes.heimdall.core.model.TextElement
import io.github.italobnunes.heimdall.core.model.TextShadow
import io.github.italobnunes.heimdall.core.model.WallpaperScale
import io.github.italobnunes.heimdall.core.model.WallpaperTransition
import io.github.italobnunes.heimdall.core.model.WallpaperType

// Nomes exibidos dos enums da configuração. Os enums não têm texto: ele vem dos recursos, no idioma da TV.
// Use `x.label()` em composables e `context.getString(x.labelRes)` fora deles.

val CategoryType.labelRes: Int
    @StringRes get() = when (this) {
        CategoryType.CUSTOM -> R.string.category_type_custom
        CategoryType.RECENT -> R.string.category_type_recent
        CategoryType.MOST_USED -> R.string.category_type_most_used
        CategoryType.TV_APPS -> R.string.category_type_tv_apps
        CategoryType.ALL_APPS -> R.string.category_type_all_apps
        CategoryType.INPUTS -> R.string.category_type_inputs
        CategoryType.WATCH_NEXT -> R.string.category_type_watch_next
        CategoryType.SHORTCUTS -> R.string.category_type_shortcuts
        CategoryType.APP_TOOLS -> R.string.category_type_app_tools
        CategoryType.SYSTEM -> R.string.category_type_system
        CategoryType.ABOUT -> R.string.category_type_about
    }

val CategorySort.labelRes: Int
    @StringRes get() = when (this) {
        CategorySort.DEFAULT -> R.string.sort_default
        CategorySort.NAME -> R.string.sort_name
        CategorySort.RECENT -> R.string.sort_recent
        CategorySort.MOST_USED -> R.string.sort_most_used
        CategorySort.RANDOM -> R.string.sort_random
    }

val CategoryLayout.labelRes: Int
    @StringRes get() = when (this) {
        CategoryLayout.ROW -> R.string.layout_row
        CategoryLayout.GRID -> R.string.layout_grid
    }

val WallpaperType.labelRes: Int
    @StringRes get() = when (this) {
        WallpaperType.COLOR -> R.string.wallpaper_type_color
        WallpaperType.GRADIENT -> R.string.wallpaper_type_gradient
        WallpaperType.IMAGE -> R.string.wallpaper_type_image
        WallpaperType.SLIDESHOW -> R.string.wallpaper_type_slideshow
    }

val SlideshowOrder.labelRes: Int
    @StringRes get() = when (this) {
        SlideshowOrder.SHUFFLE -> R.string.slideshow_order_shuffle
        SlideshowOrder.NAME -> R.string.slideshow_order_name
    }

val WallpaperTransition.labelRes: Int
    @StringRes get() = when (this) {
        WallpaperTransition.FADE -> R.string.transition_fade
        WallpaperTransition.NONE -> R.string.transition_none
    }

val WallpaperScale.labelRes: Int
    @StringRes get() = when (this) {
        WallpaperScale.CROP -> R.string.scale_crop
        WallpaperScale.FIT -> R.string.scale_fit
        WallpaperScale.STRETCH -> R.string.scale_stretch
    }

val CardShape.labelRes: Int
    @StringRes get() = when (this) {
        CardShape.BANNER -> R.string.card_shape_banner
        CardShape.ICON -> R.string.card_shape_icon
    }

val IconInBanner.labelRes: Int
    @StringRes get() = when (this) {
        IconInBanner.ICON_AND_NAME -> R.string.icon_in_banner_icon_and_name
        IconInBanner.CENTER -> R.string.icon_in_banner_center
        IconInBanner.FILL -> R.string.icon_in_banner_fill
    }

val CardBackground.labelRes: Int
    @StringRes get() = when (this) {
        CardBackground.DEFAULT -> R.string.card_background_default
        CardBackground.DYNAMIC -> R.string.card_background_dynamic
    }

val CardSize.labelRes: Int
    @StringRes get() = when (this) {
        CardSize.SMALL -> R.string.card_size_small
        CardSize.MEDIUM -> R.string.card_size_medium
        CardSize.LARGE -> R.string.card_size_large
    }

val LabelMode.labelRes: Int
    @StringRes get() = when (this) {
        LabelMode.ALWAYS -> R.string.label_mode_always
        LabelMode.FOCUSED -> R.string.label_mode_focused
        LabelMode.NEVER -> R.string.label_mode_never
    }

val ClockFormat.labelRes: Int
    @StringRes get() = when (this) {
        ClockFormat.SYSTEM -> R.string.clock_format_system
        ClockFormat.H24 -> R.string.clock_format_24h
        ClockFormat.H12 -> R.string.clock_format_12h
    }

val TextElement.labelRes: Int
    @StringRes get() = when (this) {
        TextElement.CLOCK -> R.string.text_element_clock
        TextElement.DATE -> R.string.text_element_date
        TextElement.CATEGORY_TITLE -> R.string.text_element_category_title
        TextElement.CARD_LABEL -> R.string.text_element_card_label
    }

val FontWeightChoice.labelRes: Int
    @StringRes get() = when (this) {
        FontWeightChoice.DEFAULT -> R.string.font_weight_default
        FontWeightChoice.LIGHT -> R.string.font_weight_light
        FontWeightChoice.NORMAL -> R.string.font_weight_normal
        FontWeightChoice.MEDIUM -> R.string.font_weight_medium
        FontWeightChoice.BOLD -> R.string.font_weight_bold
        FontWeightChoice.BLACK -> R.string.font_weight_black
    }

val TextShadow.labelRes: Int
    @StringRes get() = when (this) {
        TextShadow.NONE -> R.string.shadow_none
        TextShadow.SOFT -> R.string.shadow_soft
        TextShadow.STRONG -> R.string.shadow_strong
    }

@Composable fun CategoryType.label() = stringResource(labelRes)
@Composable fun CategorySort.label() = stringResource(labelRes)
@Composable fun CategoryLayout.label() = stringResource(labelRes)
@Composable fun WallpaperType.label() = stringResource(labelRes)
@Composable fun SlideshowOrder.label() = stringResource(labelRes)
@Composable fun WallpaperTransition.label() = stringResource(labelRes)
@Composable fun WallpaperScale.label() = stringResource(labelRes)
@Composable fun CardShape.label() = stringResource(labelRes)
@Composable fun IconInBanner.label() = stringResource(labelRes)
@Composable fun CardBackground.label() = stringResource(labelRes)
@Composable fun CardSize.label() = stringResource(labelRes)
@Composable fun LabelMode.label() = stringResource(labelRes)
@Composable fun ClockFormat.label() = stringResource(labelRes)
@Composable fun TextElement.label() = stringResource(labelRes)
@Composable fun FontWeightChoice.label() = stringResource(labelRes)
@Composable fun TextShadow.label() = stringResource(labelRes)

/**
 * Plural de contagem. Em português o Android trata 0 como singular ("0 app"); aqui 0 usa a forma plural
 * nos dois idiomas ("0 apps").
 */
@Composable
fun countString(@PluralsRes id: Int, count: Int): String =
    pluralStringResource(id, if (count == 0) 2 else count, count)

/** Nome padrão (traduzido) de uma categoria que o usuário não renomeou. */
@get:StringRes
private val Category.defaultNameRes: Int
    get() = if (id == Category.FAVORITES_ID) R.string.category_favorites else type.labelRes

/** Nome exibido: o escolhido pelo usuário ou, se vazio, o padrão no idioma da TV. */
@Composable
fun Category.displayName(): String = name.ifEmpty { stringResource(defaultNameRes) }

fun Category.displayName(context: Context): String = name.ifEmpty { context.getString(defaultNameRes) }
