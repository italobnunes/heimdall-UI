package io.github.italobnunes.heimdall.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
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

@Composable
fun HeimdallTheme(content: @Composable () -> Unit) {
    // Fase 4: a tipografia passará a vir das configurações de fontes do usuário.
    MaterialTheme(colorScheme = HeimdallColors, content = content)
}
