package io.github.italobnunes.heimdall.core.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * Acesso aos arquivos do usuário: raízes navegáveis (interno + USB)
 * e cópia de mídia escolhida para o armazenamento privado do app.
 */
class MediaStorage(private val context: Context) {

    data class Root(val label: String, val dir: File)

    /** Armazenamento interno e volumes externos (pendrives/HD) montados em /storage. */
    fun roots(): List<Root> {
        val roots = mutableListOf<Root>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary.canRead()) roots += Root("Armazenamento interno", primary)
        File("/storage").listFiles()
            ?.filter { it.isDirectory && it.name !in setOf("emulated", "self") && it.canRead() }
            ?.sortedBy { it.name }
            ?.forEach { roots += Root("Unidade externa (${it.name})", it) }
        return roots
    }

    /** Copia uma imagem para a pasta privada de wallpapers e remove as anteriores. */
    fun importWallpaper(source: File): File {
        val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val target = File(dir, "wallpaper_${System.currentTimeMillis()}.${source.extension.lowercase()}")
        source.copyTo(target, overwrite = true)
        dir.listFiles()?.filter { it != target }?.forEach { it.delete() }
        return target
    }

    companion object {
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
    }
}
