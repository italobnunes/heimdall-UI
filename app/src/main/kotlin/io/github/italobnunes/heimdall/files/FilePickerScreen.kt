package io.github.italobnunes.heimdall.files

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import io.github.italobnunes.heimdall.core.data.MediaStorage
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class Entry(val file: File, val label: String, val isDir: Boolean)

/**
 * Navegador de arquivos próprio, feito para o controle remoto.
 * Não depende do seletor do sistema, que falta em muitas TVs.
 */
@Composable
fun FilePickerScreen(
    title: String,
    media: MediaStorage,
    extensions: Set<String>,
    onPicked: (File) -> Unit,
    /** Modo pasta: mostra só pastas e a opção "Usar esta pasta"; [onPicked] recebe a pasta. */
    pickFolder: Boolean = false,
    /** Ícone mostrado ao lado de cada arquivo. */
    fileIcon: String = "🖼",
) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) requestPermission.launch(permission) }

    // null = lista de unidades (raízes)
    var dir by remember { mutableStateOf<File?>(null) }
    val roots by produceState(emptyList<MediaStorage.Root>(), granted) {
        value = withContext(Dispatchers.IO) { media.roots() }
    }
    // Fotos diretamente na pasta atual (no modo pasta, para mostrar a contagem).
    var photosHere by remember { mutableStateOf(0) }
    val entries by produceState<List<Entry>?>(null, dir, granted) {
        value = null
        val current = dir ?: return@produceState
        value = withContext(Dispatchers.IO) {
            val all = (current.listFiles() ?: emptyArray()).filter { !it.isHidden }
            photosHere = all.count { it.isFile && it.extension.lowercase() in extensions }
            all.filter { it.isDirectory || (!pickFolder && it.extension.lowercase() in extensions) }
                .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                .map { Entry(it, it.name, it.isDirectory) }
        }
    }

    BackHandler(enabled = dir != null) {
        val current = dir
        dir = if (current == null || roots.any { it.dir == current }) null else current.parentFile
    }

    SettingsPage(
        title = title,
        subtitle = dir?.absolutePath ?: "Escolha uma unidade",
        focusKey = listOf(granted, dir, entries == null, roots.size),
    ) {
        if (!granted) {
            item { SettingNote("O Heimdall precisa de permissão para ler seus arquivos.") }
            item { SettingItem("Conceder permissão") { requestPermission.launch(permission) } }
            return@SettingsPage
        }
        val current = dir
        if (current == null) {
            if (roots.isEmpty()) item { SettingNote("Nenhuma unidade encontrada.") }
            items(roots, key = { it.dir.absolutePath }) { root ->
                SettingItem("💾  ${root.label}", description = root.dir.absolutePath) { dir = root.dir }
            }
        } else {
            item {
                SettingItem("⬅  Voltar") {
                    dir = if (roots.any { it.dir == current }) null else current.parentFile
                }
            }
            val list = entries
            if (pickFolder && list != null) {
                item {
                    SettingItem(
                        "✔  Usar esta pasta",
                        value = if (photosHere == 1) "1 foto" else "$photosHere fotos",
                        description = "Fotos das subpastas também entram no slideshow",
                    ) { onPicked(current) }
                }
            }
            when {
                list == null -> item { SettingNote("Carregando…") }
                list.isEmpty() -> item { SettingNote(if (pickFolder) "Nenhuma subpasta aqui." else "Nenhuma pasta ou arquivo compatível aqui.") }
                else -> items(list, key = { it.file.absolutePath }) { e ->
                    if (e.isDir) {
                        SettingItem("📁  ${e.label}") { dir = e.file }
                    } else {
                        SettingItem("$fileIcon  ${e.label}", value = "${(e.file.length() + 1023) / 1024} KB") { onPicked(e.file) }
                    }
                }
            }
        }
    }
}
