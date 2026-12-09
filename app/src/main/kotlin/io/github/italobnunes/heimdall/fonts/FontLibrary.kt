package io.github.italobnunes.heimdall.fonts

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.model.FontConfig
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Fontes disponíveis: as do Android e os arquivos TTF/OTF importados pelo usuário,
 * copiados para a pasta privada do app (continuam valendo sem o pendrive).
 *
 * Cada fonte é carregada uma vez por processo e fica em cache.
 */
class FontLibrary(private val context: Context) {

    data class FontOption(val id: String, val name: String, val sizeBytes: Long = 0)

    private val dir get() = File(context.filesDir, "fonts")
    private val cache = ConcurrentHashMap<String, FontFamily>()

    /** Lido a cada acesso, para os nomes seguirem o idioma atual. */
    val systemFonts: List<FontOption>
        get() = listOf(
            FontOption(FontConfig.SYSTEM_DEFAULT, context.getString(R.string.fonts_system_default)),
            FontOption("system:condensed", context.getString(R.string.fonts_system_condensed)),
            FontOption("system:serif", context.getString(R.string.fonts_system_serif)),
            FontOption("system:mono", context.getString(R.string.fonts_system_mono)),
            FontOption("system:casual", context.getString(R.string.fonts_system_casual)),
            FontOption("system:cursive", context.getString(R.string.fonts_system_cursive)),
            FontOption("system:smallcaps", context.getString(R.string.fonts_system_smallcaps)),
        )

    /** Fontes importadas, em ordem de nome. Lê o disco: chamar fora da main thread. */
    fun imported(): List<FontOption> =
        dir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in EXTENSIONS }
            ?.sortedBy { it.name.lowercase() }
            ?.map { FontOption(FontConfig.FILE_PREFIX + it.name, displayName(it), it.length()) }
            .orEmpty()

    fun displayName(id: String): String = when {
        id.startsWith(FontConfig.FILE_PREFIX) -> displayName(File(id.removePrefix(FontConfig.FILE_PREFIX)))
        else -> systemFonts.let { fonts -> fonts.find { it.id == id }?.name ?: fonts.first().name }
    }

    private fun displayName(file: File) = file.nameWithoutExtension.replace('_', ' ').trim()

    /** Família já carregada, ou null (use [load] fora da main thread). */
    fun cached(id: String): FontFamily? = cache[id]

    /** Carrega a fonte (com cache). Fonte ausente ou ilegível vira a padrão, sem travar o app. */
    fun load(id: String): FontFamily = cache[id] ?: create(id).also { cache[id] = it }

    fun preload(ids: Collection<String>) = ids.forEach { load(it) }

    /** Depois de restaurar um backup: os arquivos podem ter mudado. */
    fun forgetAll() = cache.clear()

    private fun create(id: String): FontFamily = when (id) {
        "system:serif" -> FontFamily.Serif
        "system:mono" -> FontFamily.Monospace
        "system:cursive" -> FontFamily.Cursive
        "system:condensed" -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
        "system:casual" -> FontFamily(Typeface.create("casual", Typeface.NORMAL))
        "system:smallcaps" -> FontFamily(Typeface.create("sans-serif-smallcaps", Typeface.NORMAL))
        else -> if (id.startsWith(FontConfig.FILE_PREFIX)) {
            fileTypeface(File(dir, id.removePrefix(FontConfig.FILE_PREFIX)))?.let { FontFamily(it) } ?: FontFamily.Default
        } else {
            FontFamily.Default
        }
    }

    /** O Android devolve a fonte padrão (sem erro) quando não consegue ler o arquivo. */
    private fun fileTypeface(file: File): Typeface? {
        if (!file.isFile) return null
        return try {
            Typeface.createFromFile(file).takeIf { it != Typeface.DEFAULT }
        } catch (e: RuntimeException) {
            null
        }
    }

    /**
     * Copia um arquivo de fonte para a pasta privada.
     * @throws IllegalArgumentException se o arquivo não for uma fonte que o Android consiga usar.
     */
    fun import(source: File): FontOption {
        require(source.length() in 1..MAX_BYTES) { context.getString(R.string.fonts_error_size) }
        require(hasFontSignature(source)) { context.getString(R.string.fonts_error_not_font) }
        dir.mkdirs()
        val base = source.nameWithoutExtension.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(60).ifBlank { "fonte" }
        val ext = source.extension.lowercase()
        var target = File(dir, "$base.$ext")
        var n = 2
        while (target.exists()) target = File(dir, "${base}_${n++}.$ext")
        source.copyTo(target)
        if (fileTypeface(target) == null) {
            target.delete()
            throw IllegalArgumentException(context.getString(R.string.fonts_error_unreadable))
        }
        val id = FontConfig.FILE_PREFIX + target.name
        cache.remove(id)
        return FontOption(id, displayName(target), target.length())
    }

    /** Apaga uma fonte importada (só arquivos da pasta privada). */
    fun delete(id: String) {
        if (!id.startsWith(FontConfig.FILE_PREFIX)) return
        val file = File(dir, id.removePrefix(FontConfig.FILE_PREFIX))
        if (file.canonicalFile.parentFile == dir.canonicalFile) file.delete()
        cache.remove(id)
    }

    /** TrueType (00 01 00 00 ou "true"), OpenType ("OTTO") ou coleção ("ttcf"). */
    private fun hasFontSignature(file: File): Boolean {
        val head = ByteArray(4)
        val read = file.inputStream().use { it.read(head) }
        if (read != 4) return false
        val tag = String(head, Charsets.ISO_8859_1)
        return tag == "OTTO" || tag == "true" || tag == "ttcf" || head.contentEquals(byteArrayOf(0, 1, 0, 0))
    }

    companion object {
        val EXTENSIONS = setOf("ttf", "otf")
        private const val MAX_BYTES = 30L * 1024 * 1024
    }
}
