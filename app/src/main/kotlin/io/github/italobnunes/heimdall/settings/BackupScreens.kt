package io.github.italobnunes.heimdall.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.backup.BackupManager
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** No Android 9 e anteriores, gravar na memória da TV pede permissão. */
@Composable
private fun rememberWritePermission(): Boolean {
    if (Build.VERSION.SDK_INT > 28) return true
    val context = LocalContext.current
    val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) request.launch(permission) }
    return granted
}

@Composable
fun BackupScreen(config: LauncherConfig, container: AppContainer, navigate: (Screen) -> Unit) {
    val canWrite = rememberWritePermission()
    val backup = config.backup

    SettingsPage("Backup e temas", "Arquivos .zip com configuração, imagens e fontes") {
        item {
            SettingItem("Fazer backup agora…", description = "Categorias, apps ocultos, nomes, cards, wallpaper, fontes e ajustes") {
                navigate(Screen.BackupExport(themeOnly = false))
            }
        }
        item {
            SettingItem("Exportar tema…", description = "Só a aparência: wallpaper, estilo dos cards, fontes e relógio") {
                navigate(Screen.BackupExport(themeOnly = true))
            }
        }
        item {
            SettingItem("Restaurar backup ou tema…", description = "Escolha um arquivo .zip da TV ou de um pendrive") {
                navigate(Screen.BackupImportPicker)
            }
        }
        item {
            val last = if (backup.lastAuto > 0) "Último: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(backup.lastAuto))}" else null
            SettingItem(
                "Backup automático diário",
                if (backup.auto) "Sim" else "Não",
                listOfNotNull("Salva ${BackupManager.AUTO_NAME} na pasta Heimdall da memória da TV", last).joinToString(" · "),
            ) {
                container.edit { update { it.copy(backup = it.backup.copy(auto = !it.backup.auto)) } }
            }
        }
        if (!canWrite) item { SettingNote("Sem permissão para gravar na memória da TV: só os pendrives estarão disponíveis.") }
        item { SettingNote("Restaurar um backup substitui a configuração atual. Um tema muda só a aparência.") }
    }
}

@Composable
fun BackupExportScreen(themeOnly: Boolean, config: LauncherConfig, container: AppContainer, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canWrite = rememberWritePermission()
    val destinations = remember(canWrite) { container.backup.destinations().let { if (canWrite) it else it.drop(1) } }
    var busy by remember { mutableStateOf(false) }
    val kind = if (themeOnly) BackupManager.Kind.THEME else BackupManager.Kind.BACKUP

    SettingsPage(if (themeOnly) "Exportar tema" else "Fazer backup", "Onde salvar o arquivo?") {
        if (destinations.isEmpty()) item { SettingNote("Nenhum local disponível. Conecte um pendrive ou conceda a permissão de armazenamento.") }
        items(destinations, key = { it.dir.absolutePath }) { dest ->
            SettingItem(dest.label, description = dest.dir.absolutePath) {
                if (busy) return@SettingItem
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { container.backup.export(config, dest.dir, kind) } }
                    busy = false
                    result.onSuccess {
                        Toast.makeText(context, "Salvo: ${it.absolutePath}", Toast.LENGTH_LONG).show()
                        back()
                    }.onFailure {
                        Toast.makeText(context, "Não foi possível salvar: ${it.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        if (busy) item { SettingNote("Salvando…") }
    }
}
