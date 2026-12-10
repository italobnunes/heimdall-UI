package io.github.italobnunes.heimdall

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.italobnunes.heimdall.core.data.MediaStorage
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.FontConfig
import io.github.italobnunes.heimdall.core.model.WallpaperType
import io.github.italobnunes.heimdall.core.ui.HeimdallTheme
import io.github.italobnunes.heimdall.files.FilePickerScreen
import io.github.italobnunes.heimdall.fonts.FontLibrary
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import io.github.italobnunes.heimdall.fonts.rememberElementStyles
import io.github.italobnunes.heimdall.fonts.rememberFontFamilies
import io.github.italobnunes.heimdall.settings.FontElementScreen
import io.github.italobnunes.heimdall.settings.FontManagerScreen
import io.github.italobnunes.heimdall.settings.FontPickerScreen
import io.github.italobnunes.heimdall.settings.FontSettingsScreen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import android.view.KeyEvent
import io.github.italobnunes.heimdall.backup.BackupManager
import io.github.italobnunes.heimdall.settings.BackupExportScreen
import io.github.italobnunes.heimdall.settings.BackupScreen
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontFamily
import io.github.italobnunes.heimdall.home.HomeActions
import io.github.italobnunes.heimdall.home.HomeScreen
import io.github.italobnunes.heimdall.home.WallpaperLayer
import io.github.italobnunes.heimdall.home.buildRows
import io.github.italobnunes.heimdall.home.visibleApps
import io.github.italobnunes.heimdall.parental.LockedAppsScreen
import io.github.italobnunes.heimdall.parental.ParentalScreen
import io.github.italobnunes.heimdall.parental.Pin
import io.github.italobnunes.heimdall.parental.PinDialog
import android.media.tv.TvContract
import androidx.activity.result.contract.ActivityResultContracts
import io.github.italobnunes.heimdall.core.data.WatchNextRepository
import io.github.italobnunes.heimdall.core.model.WatchNextProgram
import io.github.italobnunes.heimdall.core.model.HomeShortcut
import io.github.italobnunes.heimdall.home.AllAppsScreen
import io.github.italobnunes.heimdall.install.ApkInstaller
import io.github.italobnunes.heimdall.about.AboutDeviceScreen
import io.github.italobnunes.heimdall.about.AboutHeimdallScreen
import io.github.italobnunes.heimdall.about.ChangelogScreen
import io.github.italobnunes.heimdall.install.InstallerScreen
import io.github.italobnunes.heimdall.homekey.HomeButtonScreen
import io.github.italobnunes.heimdall.homekey.HomeLaunchers
import io.github.italobnunes.heimdall.settings.CardEditorScreen
import io.github.italobnunes.heimdall.settings.CardSettingsScreen
import io.github.italobnunes.heimdall.settings.IconPickerScreen
import io.github.italobnunes.heimdall.settings.setCardImage
import io.github.italobnunes.heimdall.settings.setCardPackIcon
import io.github.italobnunes.heimdall.settings.CategoriesScreen
import io.github.italobnunes.heimdall.settings.CategoryAppsScreen
import io.github.italobnunes.heimdall.settings.CategoryEditScreen
import io.github.italobnunes.heimdall.settings.ClockSettingsScreen
import io.github.italobnunes.heimdall.settings.HiddenAppsScreen
import io.github.italobnunes.heimdall.settings.SettingsMainScreen
import io.github.italobnunes.heimdall.settings.WallpaperSettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity(), HomeActions {

    private val backStack = mutableStateListOf<Screen>(Screen.Home)
    private var homeTick by mutableIntStateOf(0)
    private var serviceEnabled by mutableStateOf(false)
    private var nextPhotoTick by mutableIntStateOf(0)
    private var resumeTick by mutableIntStateOf(0)
    /** Última tecla apertada (para a proteção de tela). */
    private var lastInput by mutableLongStateOf(SystemClock.uptimeMillis())
    private var dimmed by mutableStateOf(false)

    /** Com a tela escurecida, a primeira tecla só acorda a tela (não aciona nada). */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInput = SystemClock.uptimeMillis()
        if (dimmed) {
            if (event.action == KeyEvent.ACTION_UP) dimmed = false
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ThemedRoot() }
    }

    /** Tema com as fontes escolhidas pelo usuário (interface e estilo de cada texto da tela inicial). */
    @Composable
    private fun ThemedRoot() {
        val config by container.config.collectAsStateWithLifecycle()
        val fonts = config?.fonts ?: FontConfig()
        val families = rememberFontFamilies(container.fonts, fonts.fontIds())
        HeimdallTheme(fontFamily = families[fonts.uiFont] ?: FontFamily.Default, textScale = fonts.uiScale) {
            CompositionLocalProvider(LocalElementStyles provides rememberElementStyles(fonts, families)) {
                LauncherRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        serviceEnabled = HomeLaunchers.isServiceEnabled(this)
        resumeTick++
        container.refreshWatchNext()
        container.maybeAutoBackup()
    }

    /** Botão Home apertado com o launcher já aberto: volta ao início. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        backStack.clear()
        backStack.add(Screen.Home)
        homeTick++
    }

    private fun navigate(screen: Screen) {
        // Com PIN definido, a tela do controle parental sempre pede o PIN.
        if (screen == Screen.Parental && container.config.value?.parental?.hasPin == true) {
            requestPin(getString(R.string.home_pin_parental)) { backStack.add(screen) }
        } else {
            backStack.add(screen)
        }
    }

    // ---- Controle parental -------------------------------------------------

    private class PinRequest(val title: String, val onSuccess: () -> Unit)

    private var pinRequest by mutableStateOf<PinRequest?>(null)

    private fun requestPin(title: String, onSuccess: () -> Unit) {
        pinRequest = PinRequest(title, onSuccess)
    }

    override fun guardSettings(action: () -> Unit) {
        val p = container.config.value?.parental
        if (p != null && p.hasPin && p.lockSettings) requestPin(getString(R.string.home_pin_settings), action) else action()
    }

    private fun isLockedNow(app: AppEntry): Boolean {
        val p = container.config.value?.parental ?: return false
        return p.hasPin && app.key in p.lockedApps &&
            p.appsLockedAt(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
    }

    private fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    @Composable
    private fun LauncherRoot() {
        val config by container.config.collectAsStateWithLifecycle()
        val apps by container.apps.collectAsStateWithLifecycle()
        val info = remember { BuildConfigInfo(packageManager.getPackageInfo(packageName, 0).versionName ?: "") }

        Box(Modifier.fillMaxSize().background(Color(0xFF0B1020))) {
            val cfg = config ?: return@Box
            val appList = apps.orEmpty()
            WallpaperLayer(cfg.wallpaper, container.media, nextPhotoTick)

            // Na tela inicial, Voltar não faz nada; nas demais, volta uma tela.
            BackHandler { back() }

            when (val screen = backStack.last()) {
                Screen.Home -> {
                    val watchNext by container.watchNext.collectAsStateWithLifecycle()
                    val rows = remember(cfg, appList, watchNext) { buildRows(cfg, appList, watchNext) }
                    val visible = remember(cfg, appList) { visibleApps(cfg, appList) }
                    HomeScreen(cfg, rows, container.visuals, visible, homeTick, this@MainActivity)
                }
                Screen.AllApps -> AllAppsScreen(cfg, appList, container.visuals, this@MainActivity)
                Screen.ApkInstaller -> InstallerScreen(resumeTick) { navigate(Screen.ApkPicker) }
                Screen.AboutHeimdall -> AboutHeimdallScreen(cfg, appList.count { !it.isInput }, resumeTick) {
                    navigate(Screen.Changelog)
                }
                Screen.AboutDevice -> AboutDeviceScreen(resumeTick)
                Screen.Changelog -> ChangelogScreen()
                Screen.ApkPicker -> FilePickerScreen(
                    title = stringResource(R.string.install_pick_apk),
                    media = container.media,
                    extensions = setOf("apk"),
                    onPicked = ::installApk,
                    fileIcon = "📦",
                )
                Screen.Settings -> SettingsMainScreen(
                    config = cfg,
                    homeButtonActive = serviceEnabled,
                    navigate = ::navigate,
                    openSystemSettings = { startSafely(Intent(Settings.ACTION_SETTINGS)) },
                    info = info,
                    onEditConfig = { transform -> container.edit { update(transform) } },
                )
                Screen.Backup -> BackupScreen(cfg, container, ::navigate)
                is Screen.BackupExport -> BackupExportScreen(screen.themeOnly, cfg, container, ::back)
                Screen.BackupImportPicker -> FilePickerScreen(
                    title = stringResource(R.string.home_picker_restore),
                    media = container.media,
                    extensions = setOf("zip"),
                    onPicked = ::restoreBackup,
                    fileIcon = "📦",
                )
                Screen.Categories -> CategoriesScreen(cfg, container, ::navigate)
                is Screen.CategoryEdit -> CategoryEditScreen(screen.categoryId, cfg, container, ::navigate, ::back)
                is Screen.CategoryApps -> CategoryAppsScreen(screen.categoryId, cfg, appList, container)
                Screen.Wallpaper -> WallpaperSettingsScreen(cfg, container, ::navigate, ::nextWallpaperPhoto)
                Screen.WallpaperImagePicker -> FilePickerScreen(
                    title = stringResource(R.string.home_picker_photo),
                    media = container.media,
                    extensions = MediaStorage.IMAGE_EXTENSIONS,
                    onPicked = ::useWallpaperImage,
                )
                Screen.WallpaperFolderPicker -> FilePickerScreen(
                    title = stringResource(R.string.home_picker_slideshow_folder),
                    media = container.media,
                    extensions = MediaStorage.IMAGE_EXTENSIONS,
                    onPicked = ::useWallpaperFolder,
                    pickFolder = true,
                )
                Screen.Cards -> CardSettingsScreen(cfg, appList, container)
                is Screen.CardEditor -> CardEditorScreen(screen.appKey, cfg, appList, container, ::navigate)
                is Screen.CardImagePicker -> FilePickerScreen(
                    title = stringResource(R.string.home_picker_card_image),
                    media = container.media,
                    extensions = MediaStorage.IMAGE_EXTENSIONS,
                    onPicked = { file -> useCardImage(screen.appKey, file) },
                )
                is Screen.IconPicker -> IconPickerScreen(screen.appKey, screen.pack, cfg, appList, container) { drawable ->
                    container.setCardPackIcon(screen.appKey, screen.pack, drawable)
                    // Volta ao editor do card (pula a escolha do pacote, que é um diálogo).
                    back()
                }
                Screen.Fonts -> FontSettingsScreen(cfg, appList, container, ::navigate)
                is Screen.FontElementEditor -> FontElementScreen(screen.element, cfg, appList, container, ::navigate)
                is Screen.FontPicker -> FontPickerScreen(screen.element, cfg, container, ::navigate, onDone = ::back)
                Screen.FontManager -> FontManagerScreen(container, ::navigate)
                Screen.FontImportPicker -> FilePickerScreen(
                    title = stringResource(R.string.home_picker_font),
                    media = container.media,
                    extensions = FontLibrary.EXTENSIONS,
                    onPicked = ::importFont,
                    fileIcon = "🔤",
                )
                Screen.Clock -> ClockSettingsScreen(cfg, container, ::navigate)
                Screen.HiddenApps -> HiddenAppsScreen(cfg, appList, container)
                Screen.HomeButton -> HomeButtonScreen(
                    config = cfg,
                    serviceEnabled = serviceEnabled,
                    container = container,
                    openAccessibilitySettings = {
                        if (!startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), quiet = true)) {
                            startSafely(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                    openHomeSettings = {
                        if (!startSafely(Intent(Settings.ACTION_HOME_SETTINGS), quiet = true)) {
                            toast(getString(R.string.home_toast_home_settings_unsupported))
                        }
                    },
                )
                Screen.Parental -> ParentalScreen(cfg, container, ::navigate)
                Screen.LockedApps -> LockedAppsScreen(cfg, visibleApps(cfg, appList), container)
            }

            pinRequest?.let { request ->
                PinDialog(
                    title = request.title,
                    subtitle = stringResource(R.string.home_pin_enter),
                    onEntered = { pin ->
                        if (Pin.matches(cfg.parental, pin)) {
                            pinRequest = null
                            request.onSuccess()
                            null
                        } else {
                            getString(R.string.home_pin_wrong)
                        }
                    },
                    onDismiss = { if (pinRequest === request) pinRequest = null },
                )
            }

            // Proteção de tela: escurece a tela inicial parada; qualquer tecla acorda.
            val idleMinutes = cfg.idleDimMinutes
            val onHome = backStack.last() == Screen.Home
            LaunchedEffect(lastInput, idleMinutes, onHome, resumeTick) {
                dimmed = false
                if (idleMinutes > 0 && onHome) {
                    delay(idleMinutes * 60_000L)
                    dimmed = true
                }
            }
            val dim by animateFloatAsState(if (dimmed) 0.8f else 0f, tween(if (dimmed) 3_000 else 300), label = "dim")
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        }
    }

    private fun useWallpaperImage(file: File) {
        container.scope.launch {
            try {
                val copy = withContext(Dispatchers.IO) { container.media.importWallpaper(file) }
                container.configRepository.update {
                    it.copy(wallpaper = it.wallpaper.copy(type = WallpaperType.IMAGE, imagePath = copy.absolutePath))
                }
                withContext(Dispatchers.Main) { back() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toast(getString(R.string.home_toast_image_failed, e.message)) }
            }
        }
    }

    private fun useCardImage(appKey: String, file: File) {
        container.scope.launch {
            try {
                val previous = container.config.value?.cardOverrides?.get(appKey)?.imagePath
                val copy = withContext(Dispatchers.IO) { container.media.importCardImage(file, appKey, previous) }
                container.setCardImage(appKey, copy.absolutePath)
                withContext(Dispatchers.Main) { back() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toast(getString(R.string.home_toast_image_failed, e.message)) }
            }
        }
    }

    private fun restoreBackup(file: File) {
        container.scope.launch {
            try {
                val kind = withContext(Dispatchers.IO) { container.restore(file) }
                withContext(Dispatchers.Main) {
                    toast(getString(if (kind == BackupManager.Kind.THEME) R.string.home_toast_theme_applied else R.string.home_toast_backup_restored))
                    back()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toast(getString(R.string.home_toast_restore_failed, e.message)) }
            }
        }
    }

    /** Copia a fonte para o app e volta à tela anterior (lista de fontes ou gerenciador). */
    private fun importFont(file: File) {
        container.scope.launch {
            try {
                val font = withContext(Dispatchers.IO) { container.fonts.import(file) }
                withContext(Dispatchers.Main) {
                    toast(getString(R.string.home_toast_font_imported, font.name))
                    back()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toast(getString(R.string.home_toast_font_import_failed, e.message)) }
            }
        }
    }

    /** A pasta é lida no lugar (sem copiar), para não ocupar espaço na TV. */
    private fun useWallpaperFolder(folder: File) {
        container.edit {
            update { it.copy(wallpaper = it.wallpaper.copy(type = WallpaperType.SLIDESHOW, folderPath = folder.absolutePath)) }
        }
        back()
    }

    // ---- HomeActions -------------------------------------------------------

    override fun nextWallpaperPhoto() {
        nextPhotoTick++
    }

    override fun customizeCard(app: AppEntry) = navigate(Screen.CardEditor(app.key))

    override fun launch(app: AppEntry) {
        if (isLockedNow(app)) requestPin(app.label) { open(app) } else open(app)
    }

    private fun open(app: AppEntry) {
        val intent = if (app.inputId != null) {
            // Entrada HDMI/AV: o app de TV do sistema abre a entrada pela URI de passthrough.
            Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(app.inputId))
        } else {
            Intent(Intent.ACTION_MAIN).setClassName(app.packageName, app.activityName)
        }
        val opened = startSafely(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        if (opened) container.edit { recordLaunch(app.key) }
    }

    override fun openSettings() = guardSettings { navigate(Screen.Settings) }

    // Wi-Fi do Android; TVs sem essa tela abrem a de redes ou as configurações gerais.
    override fun openWifiSettings() = guardSettings {
        if (!startSafely(Intent(Settings.ACTION_WIFI_SETTINGS), quiet = true) &&
            !startSafely(Intent(Settings.ACTION_WIRELESS_SETTINGS), quiet = true)
        ) {
            startSafely(Intent(Settings.ACTION_SETTINGS))
        }
    }

    override fun openAppInfo(app: AppEntry) {
        startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))
    }

    override fun uninstall(app: AppEntry) {
        startSafely(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)))
    }

    override fun hide(app: AppEntry) = container.edit { setHidden(app.key, true) }

    override fun rename(app: AppEntry, label: String) = container.edit { setCustomLabel(app.key, label) }

    override fun addToCategory(categoryId: String, app: AppEntry) = container.edit { addToCategory(categoryId, app.key) }

    override fun removeFromCategory(categoryId: String, app: AppEntry) = container.edit { removeFromCategory(categoryId, app.key) }

    override fun moveInCategory(categoryId: String, app: AppEntry, delta: Int, visible: List<String>) =
        container.edit { moveInCategory(categoryId, app.key, delta, visible) }

    override fun setFavorite(app: AppEntry, favorite: Boolean) = container.edit { setFavorite(app.key, favorite) }

    override fun openProgram(program: WatchNextProgram, app: AppEntry?) {
        // Mesmo bloqueio do app: um item do "Ver a seguir" de um app com PIN também pede o PIN.
        if (app != null && isLockedNow(app)) requestPin(app.label) { playProgram(program, app) } else playProgram(program, app)
    }

    private fun playProgram(program: WatchNextProgram, app: AppEntry?) {
        // O link vem de outro app: não deixa abrir telas internas do Heimdall nem repassar acesso a arquivos.
        val intent = program.intentUri?.let { uri ->
            runCatching { Intent.parseUri(uri, Intent.URI_INTENT_SCHEME) }.getOrNull()
        }?.apply {
            selector = null
            flags = 0
        }?.takeIf { it.component?.packageName != packageName && it.`package` != packageName }
        val opened = intent != null && startSafely(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), quiet = true)
        when {
            opened -> app?.let { a -> container.edit { recordLaunch(a.key) } }
            // Sem link (ou link quebrado): abre o app.
            app != null -> open(app)
            else -> toast(getString(R.string.home_toast_open_failed))
        }
    }

    private val watchNextPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            container.refreshWatchNext()
        } else {
            toast(getString(R.string.home_watch_next_permission_denied, packageName))
        }
    }

    override fun openShortcut(shortcut: HomeShortcut) {
        when (shortcut) {
            HomeShortcut.ALL_APPS -> navigate(Screen.AllApps)
            HomeShortcut.CATEGORIES -> guardSettings { navigate(Screen.Categories) }
            HomeShortcut.LAUNCHER_SETTINGS -> openSettings()
            // Também protegido pelo PIN: os ajustes do Android permitem desinstalar apps, trocar o launcher etc.
            HomeShortcut.ANDROID_SETTINGS -> guardSettings { startSafely(Intent(Settings.ACTION_SETTINGS)) }
            // Instalar apps também passa pelo PIN quando os ajustes estão protegidos.
            HomeShortcut.INSTALL_APK -> guardSettings { navigate(Screen.ApkInstaller) }
            // Tela de acessibilidade do próprio Android (TVs sem ela abrem as configurações gerais).
            HomeShortcut.ACCESSIBILITY -> guardSettings {
                if (!startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), quiet = true)) {
                    startSafely(Intent(Settings.ACTION_SETTINGS))
                }
            }
            HomeShortcut.ABOUT_HEIMDALL -> navigate(Screen.AboutHeimdall)
            HomeShortcut.ABOUT_DEVICE -> navigate(Screen.AboutDevice)
            HomeShortcut.WHATS_NEW -> navigate(Screen.Changelog)
        }
    }

    /** Volta à tela do instalador e entrega o APK ao instalador do sistema, que pede a confirmação. */
    private fun installApk(file: File) {
        back()
        toast(getString(R.string.install_preparing, file.name))
        container.scope.launch(Dispatchers.IO) {
            try {
                ApkInstaller.install(applicationContext, file)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { toast(getString(R.string.install_failed, e.message ?: e.javaClass.simpleName)) }
            }
        }
    }

    override fun requestWatchNextPermission() {
        runCatching { watchNextPermission.launch(WatchNextRepository.PERMISSION) }
            .onFailure { toast(getString(R.string.home_watch_next_permission_denied, packageName)) }
    }

    // ---- utilidades --------------------------------------------------------

    private fun startSafely(intent: Intent, quiet: Boolean = false): Boolean = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        if (!quiet) toast(getString(R.string.home_toast_open_failed))
        false
    } catch (e: SecurityException) {
        if (!quiet) toast(getString(R.string.home_toast_no_permission))
        false
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
