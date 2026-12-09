package io.github.italobnunes.heimdall.core.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import io.github.italobnunes.heimdall.core.model.AppEntry

/** Carrega (com cache em memória) o banner 16:9 e o ícone de cada app. */
class AppVisuals(private val context: Context) {

    // ~12 MB de cache: ~40 banners 320x180 + ícones; pequeno para TVs com 1 GB de RAM.
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Banner declarado pelo app, ou null se ele não tiver um. Chamar fora da main thread. */
    fun banner(app: AppEntry): Bitmap? = cached("b:${app.key}") {
        val pm = context.packageManager
        val drawable = runCatching { pm.getActivityBanner(ComponentName(app.packageName, app.activityName)) }.getOrNull()
            ?: runCatching { pm.getApplicationBanner(app.packageName) }.getOrNull()
        drawable?.toBitmap(BANNER_W, BANNER_H)
    }

    /** Ícone do app (sempre existe). Chamar fora da main thread. */
    fun icon(app: AppEntry): Bitmap? = cached("i:${app.key}") {
        val pm = context.packageManager
        val drawable = runCatching { pm.getActivityIcon(ComponentName(app.packageName, app.activityName)) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        drawable?.toBitmap(ICON_SIZE, ICON_SIZE)
    }

    fun clear() = cache.evictAll()

    private inline fun cached(key: String, load: () -> Bitmap?): Bitmap? {
        cache.get(key)?.let { return it }
        return load()?.also { cache.put(key, it) }
    }

    companion object {
        const val BANNER_W = 320
        const val BANNER_H = 180
        const val ICON_SIZE = 192
    }
}
