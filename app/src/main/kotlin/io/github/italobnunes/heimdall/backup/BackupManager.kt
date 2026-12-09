package io.github.italobnunes.heimdall.backup

import android.content.Context
import android.os.Environment
import androidx.annotation.StringRes
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.data.ConfigRepository
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Backup e temas em um arquivo .zip:
 * - heimdall.json: tipo (backup ou tema) e a pasta de origem dos arquivos;
 * - config.json: a configuração;
 * - files/…: wallpapers, imagens de cards e fontes copiados para o app.
 *
 * Um tema leva só a parte visual (wallpaper, cards, fontes e relógio).
 */
class BackupManager(private val context: Context, private val repo: ConfigRepository) {

    data class Destination(val label: String, val dir: File)

    enum class Kind(val id: String, @StringRes val labelRes: Int) {
        BACKUP("backup", R.string.fonts_backup_kind_backup),
        THEME("theme", R.string.fonts_backup_kind_theme),
    }

    class Restored(val kind: Kind, val config: LauncherConfig)

    private val filesDir get() = context.filesDir

    /** Pastas onde dá para salvar: memória da TV e pendrives (na pasta do app, a única gravável sem permissão especial). */
    fun destinations(): List<Destination> = buildList {
        add(Destination(context.getString(R.string.fonts_backup_dest_tv), File(Environment.getExternalStorageDirectory(), "Heimdall")))
        context.getExternalFilesDirs(null).drop(1).filterNotNull().forEachIndexed { i, dir ->
            add(Destination(context.getString(R.string.fonts_backup_dest_usb, i + 1), dir))
        }
    }

    fun primaryFolder() = destinations().first().dir

    /** Cria o .zip e devolve o arquivo. Lê o disco: chamar fora da main thread. */
    fun export(config: LauncherConfig, dir: File, kind: Kind, name: String = defaultName(kind)): File {
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException(context.getString(R.string.fonts_backup_error_mkdir, dir.absolutePath))
        val target = File(dir, name)
        val temp = File(dir, "$name.tmp")
        ZipOutputStream(temp.outputStream().buffered()).use { zip ->
            val manifest = JSONObject()
                .put("format", FORMAT)
                .put("kind", kind.id)
                .put("filesDir", filesDir.absolutePath)
                .put("createdAt", System.currentTimeMillis())
            zip.putText(MANIFEST, manifest.toString(2))
            zip.putText(CONFIG, repo.toJson(config))
            val folders = if (kind == Kind.THEME) THEME_FOLDERS else ALL_FOLDERS
            folders.forEach { folder ->
                File(filesDir, folder).listFiles()?.filter { it.isFile }?.forEach { file ->
                    zip.putNextEntry(ZipEntry("$FILES$folder/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        target.delete()
        if (!temp.renameTo(target)) throw IllegalStateException(context.getString(R.string.fonts_backup_error_save, target.name))
        return target
    }

    /**
     * Lê um .zip de backup ou tema, copia os arquivos para o app e devolve a configuração a aplicar.
     * @throws IllegalArgumentException se o arquivo não for um backup do Heimdall.
     */
    fun restore(file: File): Restored {
        ZipFile(file).use { zip ->
            val manifestEntry = zip.getEntry(MANIFEST) ?: throw IllegalArgumentException(context.getString(R.string.fonts_backup_error_not_backup))
            val manifest = JSONObject(zip.getInputStream(manifestEntry).bufferedReader().readText())
            val kind = Kind.entries.firstOrNull { it.id == manifest.optString("kind") } ?: Kind.BACKUP
            val oldFilesDir = manifest.optString("filesDir")
            val configEntry = zip.getEntry(CONFIG) ?: throw IllegalArgumentException(context.getString(R.string.fonts_backup_error_incomplete))
            var text = zip.getInputStream(configEntry).bufferedReader().readText()
            // Os caminhos dos arquivos copiados apontam para a pasta do app no aparelho de origem.
            if (oldFilesDir.isNotBlank()) text = text.replace(oldFilesDir, filesDir.absolutePath)
            val config = try {
                repo.fromJson(text)
            } catch (e: Exception) {
                throw IllegalArgumentException(context.getString(R.string.fonts_backup_error_invalid_config))
            }

            val folders = if (kind == Kind.THEME) THEME_FOLDERS else ALL_FOLDERS
            // Wallpapers e imagens de cards são substituídos; fontes são somadas às que já existem.
            folders.filter { it != "fonts" }.forEach { folder -> File(filesDir, folder).listFiles()?.forEach { it.delete() } }
            val root = filesDir.canonicalFile
            var total = 0L
            zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.startsWith(FILES) }
                .forEach { entry ->
                    val relative = entry.name.removePrefix(FILES)
                    val folder = relative.substringBefore('/')
                    if (folder !in folders) return@forEach
                    val target = File(filesDir, relative).canonicalFile
                    // Proteção contra caminhos maliciosos (../) dentro do zip.
                    if (target.parentFile?.parentFile != root) return@forEach
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().use { output -> total += input.copyTo(output) }
                    }
                    if (total > MAX_BYTES) throw IllegalArgumentException(context.getString(R.string.fonts_backup_error_too_big))
                }
            return Restored(kind, config)
        }
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray())
        closeEntry()
    }

    companion object {
        private const val FORMAT = 1
        private const val MANIFEST = "heimdall.json"
        private const val CONFIG = "config.json"
        private const val FILES = "files/"
        private val ALL_FOLDERS = listOf("wallpapers", "cards", "fonts")
        private val THEME_FOLDERS = listOf("wallpapers", "fonts")
        private const val MAX_BYTES = 200L * 1024 * 1024
        const val AUTO_NAME = "heimdall-auto.zip"

        fun defaultName(kind: Kind): String {
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
            return if (kind == Kind.THEME) "heimdall-tema-$stamp.zip" else "heimdall-backup-$stamp.zip"
        }

        /** Aplica um tema: só a parte visual muda. */
        fun applyTheme(current: LauncherConfig, theme: LauncherConfig) = current.copy(
            wallpaper = theme.wallpaper,
            cards = theme.cards,
            fonts = theme.fonts,
            clock = theme.clock,
        )
    }
}
