package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import io.github.italobnunes.heimdall.core.model.WallpaperConfig
import io.github.italobnunes.heimdall.core.model.WallpaperType
import java.io.File

/** Presets de cor e degradê oferecidos nas configurações. */
object WallpaperPresets {
    val colors: List<Pair<String, Long>> = listOf(
        "Azul-noite" to 0xFF0B1020,
        "Preto" to 0xFF000000,
        "Grafite" to 0xFF1E1F24,
        "Verde-floresta" to 0xFF0F2A1D,
        "Vinho" to 0xFF2A0F18,
        "Roxo" to 0xFF1E1233,
    )

    val gradients: List<Pair<String, List<Color>>> = listOf(
        "Aurora" to listOf(Color(0xFF0B1020), Color(0xFF1B2A4A), Color(0xFF0E3B43)),
        "Crepúsculo" to listOf(Color(0xFF1A1033), Color(0xFF4A1E3F), Color(0xFF7A3B1E)),
        "Oceano" to listOf(Color(0xFF02111F), Color(0xFF053052), Color(0xFF0A5C73)),
        "Floresta" to listOf(Color(0xFF08130E), Color(0xFF14321F), Color(0xFF2E4A1A)),
        "Grafite" to listOf(Color(0xFF0D0D10), Color(0xFF26262C), Color(0xFF3A3A42)),
    )
}

/** Camada de fundo: cor, degradê ou imagem, com escurecimento por cima. */
@Composable
fun WallpaperLayer(config: WallpaperConfig, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        val gradient = WallpaperPresets.gradients.getOrElse(config.gradientIndex) { WallpaperPresets.gradients[0] }.second
        val gradientModifier = Modifier.fillMaxSize().background(Brush.linearGradient(gradient))

        when (config.type) {
            WallpaperType.COLOR -> Box(Modifier.fillMaxSize().background(Color(config.color)))
            WallpaperType.GRADIENT -> Box(gradientModifier)
            WallpaperType.IMAGE -> {
                val path = config.imagePath
                if (path != null && File(path).exists()) {
                    AsyncImage(
                        model = File(path),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(gradientModifier)
                }
            }
        }
        if (config.dim > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = config.dim.coerceIn(0f, 0.9f))))
        }
    }
}
