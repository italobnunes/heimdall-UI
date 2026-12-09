package io.github.italobnunes.heimdall.home

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.data.MediaStorage
import io.github.italobnunes.heimdall.core.model.SlideshowOrder
import io.github.italobnunes.heimdall.core.model.WallpaperConfig
import io.github.italobnunes.heimdall.core.model.WallpaperScale
import io.github.italobnunes.heimdall.core.model.WallpaperTransition
import io.github.italobnunes.heimdall.core.model.WallpaperType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** Presets de cor e degradê oferecidos nas configurações. */
object WallpaperPresets {
    /** Nome (recurso de texto) e cor. */
    val colors: List<Pair<Int, Long>> = listOf(
        R.string.visual_color_night_blue to 0xFF0B1020,
        R.string.visual_color_black to 0xFF000000,
        R.string.visual_color_graphite to 0xFF1E1F24,
        R.string.visual_color_forest_green to 0xFF0F2A1D,
        R.string.visual_color_wine to 0xFF2A0F18,
        R.string.visual_color_purple to 0xFF1E1233,
    )

    /** Nome (recurso de texto) e cores do degradê. */
    val gradients: List<Pair<Int, List<Color>>> = listOf(
        R.string.visual_gradient_aurora to listOf(Color(0xFF0B1020), Color(0xFF1B2A4A), Color(0xFF0E3B43)),
        R.string.visual_gradient_twilight to listOf(Color(0xFF1A1033), Color(0xFF4A1E3F), Color(0xFF7A3B1E)),
        R.string.visual_gradient_ocean to listOf(Color(0xFF02111F), Color(0xFF053052), Color(0xFF0A5C73)),
        R.string.visual_gradient_forest to listOf(Color(0xFF08130E), Color(0xFF14321F), Color(0xFF2E4A1A)),
        R.string.visual_gradient_graphite to listOf(Color(0xFF0D0D10), Color(0xFF26262C), Color(0xFF3A3A42)),
    )
}

/**
 * Camada de fundo: cor, degradê, foto fixa ou slideshow de fotos, com escurecimento por cima.
 * [nextPhotoTick] muda quando o usuário pede a próxima foto pelo controle.
 */
@Composable
fun WallpaperLayer(
    config: WallpaperConfig,
    media: MediaStorage,
    nextPhotoTick: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        when (config.type) {
            WallpaperType.COLOR -> Box(Modifier.fillMaxSize().background(Color(config.color)))
            WallpaperType.GRADIENT -> GradientLayer(config)
            WallpaperType.IMAGE -> {
                val path = config.imagePath
                if (path != null && File(path).exists()) PhotoLayer(File(path), config) else GradientLayer(config)
            }
            WallpaperType.SLIDESHOW -> SlideshowLayer(config, media, nextPhotoTick)
        }
        if (config.dim > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = config.dim.coerceIn(0f, 0.9f))))
        }
    }
}

@Composable
private fun GradientLayer(config: WallpaperConfig) {
    val colors = WallpaperPresets.gradients.getOrElse(config.gradientIndex) { WallpaperPresets.gradients[0] }.second
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
}

// ---- Slideshow ----------------------------------------------------------------

/** Fila que passa por todas as fotos antes de repetir; no modo aleatório, reembaralha a cada volta. */
private class PhotoQueue(private val photos: List<File>, private val shuffle: Boolean) {
    private val pending = ArrayDeque<File>()
    private var last: File? = null

    fun next(): File {
        if (pending.isEmpty()) {
            var round = if (shuffle) photos.shuffled() else photos
            // Evita mostrar a mesma foto duas vezes seguidas na virada da volta.
            if (round.size > 1 && round.first() == last) round = round.drop(1) + round.first()
            pending.addAll(round)
        }
        return pending.removeFirst().also { last = it }
    }

    fun peek(): File? {
        if (pending.isEmpty()) return photos.firstOrNull()
        return pending.first()
    }
}

@Composable
private fun SlideshowLayer(config: WallpaperConfig, media: MediaStorage, nextPhotoTick: Int) {
    val folder = config.folderPath
    val photos by produceState<List<File>?>(null, folder, config.slideshowOrder) {
        value = withContext(Dispatchers.IO) { folder?.let { media.listPhotos(File(it)) }.orEmpty() }
    }
    val list = photos
    if (list.isNullOrEmpty()) {
        GradientLayer(config)
        return
    }

    val context = LocalContext.current
    val queue = remember(list) { PhotoQueue(list, config.slideshowOrder == SlideshowOrder.SHUFFLE) }
    var current by remember(queue) { mutableStateOf(queue.next()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Próxima foto pelo controle (Play/Pause ou Avançar).
    LaunchedEffect(nextPhotoTick) {
        if (nextPhotoTick > 0) current = queue.next()
    }

    // Timer: só corre com o launcher visível; antes de trocar, pré-carrega a próxima foto.
    LaunchedEffect(queue, current, config.slideshowIntervalSec) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(config.slideshowIntervalSec.coerceAtLeast(10) * 1000L)
            queue.peek()?.let { preload(context, it, config) }
            current = queue.next()
        }
    }

    if (config.transition == WallpaperTransition.FADE) {
        Crossfade(targetState = current, animationSpec = tween(900), label = "slideshow") { file ->
            PhotoLayer(file, config)
        }
    } else {
        PhotoLayer(current, config)
    }
}

// ---- Foto -------------------------------------------------------------------------

private fun screenSize(context: Context): Pair<Int, Int> {
    val m = context.resources.displayMetrics
    return maxOf(m.widthPixels, m.heightPixels) to minOf(m.widthPixels, m.heightPixels)
}

/** Pedido de imagem no tamanho da tela (ou em miniatura, para o desfoque barato). */
private fun photoRequest(context: Context, file: File, small: Boolean): ImageRequest {
    val (w, h) = screenSize(context)
    val divisor = if (small) 24 else 1
    return ImageRequest.Builder(context)
        .data(file)
        .size(w / divisor, h / divisor)
        // A miniatura precisa ser realmente pequena (é ela que gera o desfoque),
        // então tem chave de cache própria e tamanho exato.
        .precision(if (small) Precision.EXACT else Precision.INEXACT)
        .apply { if (small) memoryCacheKey("${file.absolutePath}#blur") }
        .build()
}

private suspend fun preload(context: Context, file: File, config: WallpaperConfig) {
    val loader = SingletonImageLoader.get(context)
    loader.execute(photoRequest(context, file, small = config.blur || config.scaleMode == WallpaperScale.FIT))
    if (!config.blur) loader.execute(photoRequest(context, file, small = false))
}

@Composable
private fun PhotoLayer(file: File, config: WallpaperConfig) {
    val context = LocalContext.current
    val filter = remember(config.saturation) {
        if (config.saturation >= 0.99f) null
        else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(config.saturation) })
    }

    Box(Modifier.fillMaxSize()) {
        // Fundo desfocado: usado no modo "Ajustar" e quando o desfoque está ligado.
        if (config.blur || config.scaleMode == WallpaperScale.FIT) {
            AsyncImage(
                model = remember(file) { photoRequest(context, file, small = true) },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                colorFilter = filter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!config.blur) {
            AsyncImage(
                model = remember(file) { photoRequest(context, file, small = false) },
                contentDescription = null,
                contentScale = when (config.scaleMode) {
                    WallpaperScale.CROP -> ContentScale.Crop
                    WallpaperScale.FIT -> ContentScale.Fit
                    WallpaperScale.STRETCH -> ContentScale.FillBounds
                },
                colorFilter = filter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
