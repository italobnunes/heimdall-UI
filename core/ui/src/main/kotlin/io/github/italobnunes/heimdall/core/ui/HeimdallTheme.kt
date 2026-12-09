package io.github.italobnunes.heimdall.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.isSpecified
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

/** Paleta base do Heimdall: tons de azul-noite com destaque âmbar. */
private val HeimdallColors = darkColorScheme(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF2A1800),
    secondary = Color(0xFF80CBC4),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE6E9F2),
    surface = Color(0xFF161C2E),
    onSurface = Color(0xFFE6E9F2),
    surfaceVariant = Color(0xFF232A40),
    onSurfaceVariant = Color(0xFFB8BFD3),
)

/**
 * Tema do launcher. [fontFamily] e [textScale] vêm dos ajustes de fontes
 * e valem para todos os textos da interface.
 */
@Composable
fun HeimdallTheme(
    fontFamily: FontFamily = FontFamily.Default,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val typography = remember(fontFamily, textScale) { scaledTypography(fontFamily, textScale) }
    MaterialTheme(colorScheme = HeimdallColors, typography = typography, content = content)
}

private fun scaledTypography(family: FontFamily, scale: Float): Typography {
    fun TextStyle.adjust() = copy(
        fontFamily = family,
        fontSize = fontSize * scale,
        lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
    )
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.adjust(),
        displayMedium = base.displayMedium.adjust(),
        displaySmall = base.displaySmall.adjust(),
        headlineLarge = base.headlineLarge.adjust(),
        headlineMedium = base.headlineMedium.adjust(),
        headlineSmall = base.headlineSmall.adjust(),
        titleLarge = base.titleLarge.adjust(),
        titleMedium = base.titleMedium.adjust(),
        titleSmall = base.titleSmall.adjust(),
        bodyLarge = base.bodyLarge.adjust(),
        bodyMedium = base.bodyMedium.adjust(),
        bodySmall = base.bodySmall.adjust(),
        labelLarge = base.labelLarge.adjust(),
        labelMedium = base.labelMedium.adjust(),
        labelSmall = base.labelSmall.adjust(),
    )
}
