package io.github.italobnunes.heimdall.fonts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.tv.material3.MaterialTheme
import io.github.italobnunes.heimdall.core.model.FontConfig
import io.github.italobnunes.heimdall.core.model.TextElement
import io.github.italobnunes.heimdall.core.model.TextShadow
import io.github.italobnunes.heimdall.core.model.TextStyleSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Famílias de fonte por id. As que ainda não estão em cache são lidas fora da main thread;
 * enquanto isso, o texto usa a fonte padrão.
 */
@Composable
fun rememberFontFamilies(fonts: FontLibrary, ids: Set<String>): Map<String, FontFamily> {
    val state = produceState(ids.associateWith { fonts.cached(it) ?: FontFamily.Default }, ids) {
        value = if (ids.all { fonts.cached(it) != null }) {
            ids.associateWith { fonts.load(it) }
        } else {
            withContext(Dispatchers.IO) { ids.associateWith { fonts.load(it) } }
        }
    }
    return state.value
}

/** Estilo pronto de um texto da tela inicial. */
@Immutable
class ElementText(val style: TextStyle, private val uppercase: Boolean) {
    fun text(value: String) = if (uppercase) value.uppercase() else value
}

@Immutable
class ElementStyles(
    val clock: ElementText,
    val date: ElementText,
    val categoryTitle: ElementText,
    val cardLabel: ElementText,
)

val LocalElementStyles = staticCompositionLocalOf<ElementStyles> { error("ElementStyles não fornecido") }

/** Resolve os estilos de cada elemento sobre a tipografia do tema (que já tem a fonte e o tamanho da interface). */
@Composable
fun rememberElementStyles(config: FontConfig, families: Map<String, FontFamily>): ElementStyles {
    val type = MaterialTheme.typography
    return remember(config, families, type) {
        fun resolve(element: TextElement, base: TextStyle, color: Color) =
            resolveStyle(config[element], base, families[config[element].font ?: config.uiFont] ?: base.fontFamily, color)
        ElementStyles(
            clock = resolve(TextElement.CLOCK, type.displaySmall, Color.White),
            date = resolve(TextElement.DATE, type.titleSmall, Color.White.copy(alpha = 0.85f)),
            categoryTitle = resolve(TextElement.CATEGORY_TITLE, type.titleLarge, Color.White),
            cardLabel = resolve(TextElement.CARD_LABEL, type.labelLarge, Color.White),
        )
    }
}

private val SOFT_SHADOW = Shadow(Color.Black, blurRadius = 8f)
private val STRONG_SHADOW = Shadow(Color.Black, offset = Offset(0f, 2f), blurRadius = 14f)

private fun resolveStyle(spec: TextStyleSpec, base: TextStyle, family: FontFamily?, defaultColor: Color): ElementText {
    val style = base.copy(
        fontFamily = family,
        fontSize = base.fontSize * spec.scale,
        lineHeight = if (base.lineHeight.isSpecified) base.lineHeight * spec.scale else base.lineHeight,
        fontWeight = spec.weight.value?.let { FontWeight(it) } ?: base.fontWeight,
        fontStyle = if (spec.italic) FontStyle.Italic else FontStyle.Normal,
        color = spec.color?.let { Color(it) } ?: defaultColor,
        letterSpacing = if (spec.letterSpacing != 0f) spec.letterSpacing.em else base.letterSpacing,
        shadow = when (spec.shadow) {
            TextShadow.NONE -> null
            TextShadow.SOFT -> SOFT_SHADOW
            TextShadow.STRONG -> STRONG_SHADOW
        },
    )
    return ElementText(style, spec.uppercase)
}
