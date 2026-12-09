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
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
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

    SettingsPage(stringResource(R.string.fonts_backup_title), stringResource(R.string.fonts_backup_subtitle)) {
        item {
            SettingItem(stringResource(R.string.fonts_backup_now), description = stringResource(R.string.fonts_backup_now_desc)) {
                navigate(Screen.BackupExport(themeOnly = false))
            }
        }
        item {
            SettingItem(stringResource(R.string.fonts_backup_export_theme), description = stringResource(R.string.fonts_backup_export_theme_desc)) {
                navigate(Screen.BackupExport(themeOnly = true))
            }
        }
        item {
            SettingItem(stringResource(R.string.fonts_backup_restore), description = stringResource(R.string.fonts_backup_restore_desc)) {
                navigate(Screen.BackupImportPicker)
            }
        }
        item {
            val last = if (backup.lastAuto > 0) {
                stringResource(
                    R.string.fonts_backup_last,
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(backup.lastAuto)),
                )
            } else {
                null
            }
            SettingItem(
                stringResource(R.string.fonts_backup_auto),
                stringResource(if (backup.auto) R.string.common_yes else R.string.common_no),
                listOfNotNull(stringResource(R.string.fonts_backup_auto_desc, BackupManager.AUTO_NAME), last).joinToString(" · "),
            ) {
                container.edit { update { it.copy(backup = it.backup.copy(auto = !it.backup.auto)) } }
            }
        }
        if (!canWrite) item { SettingNote(stringResource(R.string.fonts_backup_no_permission)) }
        item { SettingNote(stringResource(R.string.fonts_backup_restore_note)) }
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

    SettingsPage(
        stringResource(if (themeOnly) R.string.fonts_backup_export_title_theme else R.string.fonts_backup_export_title_backup),
        stringResource(R.string.fonts_backup_where),
    ) {
        if (destinations.isEmpty()) item { SettingNote(stringResource(R.string.fonts_backup_no_destination)) }
        items(destinations, key = { it.dir.absolutePath }) { dest ->
            SettingItem(dest.label, description = dest.dir.absolutePath) {
                if (busy) return@SettingItem
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { container.backup.export(config, dest.dir, kind) } }
                    busy = false
                    result.onSuccess {
                        Toast.makeText(context, context.getString(R.string.fonts_backup_saved, it.absolutePath), Toast.LENGTH_LONG).show()
                        back()
                    }.onFailure {
                        Toast.makeText(context, context.getString(R.string.fonts_backup_save_failed, it.message), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        if (busy) item { SettingNote(stringResource(R.string.fonts_backup_saving)) }
    }
}
