package io.github.italobnunes.heimdall.core.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.tv.TvInputManager
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.CardOverride
import io.github.italobnunes.heimdall.core.model.CardShape
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Imagem que um card exibe.
 * @param fills true quando a imagem cobre o card inteiro (banner, imagem própria, ícone largo de pacote).
 * @param averageColor cor média da imagem (ARGB), para o fundo "cor do ícone".
 */
class CardArt(val bitmap: Bitmap?, val fills: Boolean, val averageColor: Int)

/** Carrega (com cache em memória) banners, ícones, ícones de pacotes e imagens próprias dos cards. */
class AppVisuals(private val context: Context, val packs: IconPacks) {

    // ~12 MB de cache: ~40 banners 320x180 + ícones; pequeno para TVs com 1 GB de RAM.
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Banner declarado pelo app, ou null se ele não tiver um. Chamar fora da main thread. */
    fun banner(app: AppEntry): Bitmap? = cached("b:${app.key}") {
        if (app.isInput) return@cached null
        val pm = context.packageManager
        val drawable = runCatching { pm.getActivityBanner(ComponentName(app.packageName, app.activityName)) }.getOrNull()
            ?: runCatching { pm.getApplicationBanner(app.packageName) }.getOrNull()
        drawable?.toBitmap(BANNER_W, BANNER_H)
    }

    /** Ícone do app (sempre existe). Chamar fora da main thread. */
    fun icon(app: AppEntry): Bitmap? = cached("i:${app.key}") {
        val pm = context.packageManager
        // Entrada de TV: ícone da própria entrada; sem ele, o do app de TV que a fornece.
        app.inputId?.let { id ->
            val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            val inputIcon = runCatching { manager?.getTvInputInfo(id)?.loadIcon(context) }.getOrNull()
            val drawable = inputIcon ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
            return@cached drawable?.toBitmap(ICON_SIZE, ICON_SIZE)
        }
        val drawable = runCatching { pm.getActivityIcon(ComponentName(app.packageName, app.activityName)) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        drawable?.toBitmap(ICON_SIZE, ICON_SIZE)
    }

    /** Ícone de um pacote de ícones, mantendo a proporção. Chamar fora da main thread. */
    fun packIcon(pack: String, drawable: String, maxSide: Int = PACK_SIZE): Bitmap? =
        cached("p:$pack:$drawable:$maxSide") { packs.load(pack, drawable, maxSide) }

    /** Imagem própria de um card, reduzida para no máximo [CUSTOM_MAX] pixels de lado. */
    fun customImage(path: String): Bitmap? = cached("c:$path") { decodeSampled(File(path), CUSTOM_MAX) }

    /**
     * Decide o que o card mostra, nesta ordem: imagem própria, ícone escolhido num pacote,
     * banner do app (cards 16:9), ícone do pacote global e, por fim, o ícone do app.
     */
    fun cardArt(app: AppEntry, shape: CardShape, iconPack: String?, override: CardOverride?): CardArt {
        override?.imagePath?.let { path -> customImage(path)?.let { return CardArt(it, true, averageColor(it)) } }
        override?.packIcon?.let { pi ->
            packIcon(pi.pack, pi.drawable)?.let { bmp ->
                val wide = bmp.width >= bmp.height * 1.4f
                return CardArt(bmp, wide && shape == CardShape.BANNER, averageColor(bmp))
            }
        }
        if (shape == CardShape.BANNER) banner(app)?.let { return CardArt(it, true, 0) }
        val fromPack = iconPack?.let { pack -> packs.drawableFor(pack, app)?.let { packIcon(pack, it) } }
        val icon = fromPack ?: icon(app)
        return CardArt(icon, false, icon?.let(::averageColor) ?: 0)
    }

    /** Ícone para listas: o do pacote global, se houver, senão o do app. */
    fun listIcon(app: AppEntry, iconPack: String?): Bitmap? =
        iconPack?.let { pack -> packs.drawableFor(pack, app)?.let { packIcon(pack, it) } } ?: icon(app)

    fun clear() {
        cache.evictAll()
        packs.forgetAll()
    }

    private inline fun cached(key: String, load: () -> Bitmap?): Bitmap? {
        cache.get(key)?.let { return it }
        return load()?.also { cache.put(key, it) }
    }

    private fun decodeSampled(file: File, maxSide: Int): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val longest = max(bmp.width, bmp.height)
        if (longest <= maxSide) return bmp
        val f = maxSide.toFloat() / longest
        return bmp.scale((bmp.width * f).roundToInt(), (bmp.height * f).roundToInt())
    }

    /** Cor média ponderada pela opacidade (áreas transparentes não contam), amostrando 1 a cada 4 pixels. */
    private fun averageColor(bmp: Bitmap): Int {
        var r = 0L; var g = 0L; var b = 0L; var weight = 0L
        val step = 4
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val c = bmp.getPixel(x, y)
                val a = c ushr 24
                if (a > 32) {
                    r += ((c shr 16) and 0xFF) * a; g += ((c shr 8) and 0xFF) * a; b += (c and 0xFF) * a; weight += a
                }
                x += step
            }
            y += step
        }
        if (weight == 0L) return 0
        return (0xFF shl 24) or ((r / weight).toInt() shl 16) or ((g / weight).toInt() shl 8) or (b / weight).toInt()
    }

    companion object {
        const val BANNER_W = 320
        const val BANNER_H = 180
        const val ICON_SIZE = 192
        const val PACK_SIZE = 256
        const val CUSTOM_MAX = 480
    }
}
