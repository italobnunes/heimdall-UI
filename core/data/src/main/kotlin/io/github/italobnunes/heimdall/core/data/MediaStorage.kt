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
        if (primary.canRead()) roots += Root(context.getString(R.string.data_storage_internal), primary)
        File("/storage").listFiles()
            ?.filter { it.isDirectory && it.name !in setOf("emulated", "self") && it.canRead() }
            ?.sortedBy { it.name }
            ?.forEach { roots += Root(context.getString(R.string.data_storage_external, it.name), it) }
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

    /**
     * Copia a imagem de um card para a pasta privada (assim ela continua valendo sem o pendrive).
     * A cópia anterior do mesmo app, se houver, é apagada.
     */
    fun importCardImage(source: File, appKey: String, previous: String?): File {
        val dir = File(context.filesDir, "cards").apply { mkdirs() }
        val safeKey = appKey.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val target = File(dir, "${safeKey}_${System.currentTimeMillis()}.${source.extension.lowercase()}")
        source.copyTo(target, overwrite = true)
        previous?.let { deleteOwnFile(it) }
        return target
    }

    /** Apaga um arquivo, desde que esteja dentro da pasta privada do app. */
    fun deleteOwnFile(path: String) {
        val file = File(path)
        if (file.canonicalPath.startsWith(context.filesDir.canonicalPath)) file.delete()
    }

    /** Fotos de uma pasta e subpastas (até 3 níveis, no máximo [MAX_PHOTOS]), em ordem de nome. */
    fun listPhotos(dir: File): List<File> {
        if (!dir.isDirectory) return emptyList()
        return dir.walkTopDown()
            .maxDepth(3)
            .onEnter { !it.isHidden }
            .filter { it.isFile && !it.isHidden && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .take(MAX_PHOTOS)
            .sortedBy { it.absolutePath.lowercase() }
            .toList()
    }

    companion object {
        /** Só fotos estáticas: sem GIF/vídeo, para manter o launcher leve. */
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")
        const val MAX_PHOTOS = 2000
    }
}
