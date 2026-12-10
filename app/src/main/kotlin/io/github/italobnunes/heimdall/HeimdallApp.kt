package io.github.italobnunes.heimdall

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import okio.Path.Companion.toOkioPath
import io.github.italobnunes.heimdall.core.data.AppRepository
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.data.ConfigRepository
import io.github.italobnunes.heimdall.core.data.IconPacks
import io.github.italobnunes.heimdall.core.data.MediaStorage
import io.github.italobnunes.heimdall.core.data.WatchNextRepository
import io.github.italobnunes.heimdall.core.data.WatchNextState
import kotlinx.coroutines.flow.MutableSharedFlow
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import io.github.italobnunes.heimdall.backup.BackupManager
import io.github.italobnunes.heimdall.fonts.FontLibrary
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HeimdallApp : Application(), SingletonImageLoader.Factory {
    val container by lazy { AppContainer(this) }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    /**
     * Carregador de imagens econômico: o cache de memória é pequeno (cabe a foto atual e a próxima
     * do slideshow). O cache em disco é pequeno também: só guarda as miniaturas do "Ver a seguir"
     * baixadas da internet (as fotos do wallpaper são arquivos locais e não passam por ele).
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val lowRam = (getSystemService(ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
        return ImageLoader.Builder(context)
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, if (lowRam) 0.10 else 0.15).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("watch_next_images").toOkioPath())
                    .maxSizeBytes(20L * 1024 * 1024)
                    .build()
            }
            .build()
    }
}

val Context.container: AppContainer get() = (applicationContext as HeimdallApp).container

/** Dependências do app inteiro (injeção manual). */
class AppContainer(context: Context) {
    /** Escopo do processo: edições de configuração não são canceladas ao trocar de tela. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val configRepository = ConfigRepository(context, CoroutineScope(SupervisorJob() + Dispatchers.IO))
    val appRepository = AppRepository(context)
    val visuals = AppVisuals(context, IconPacks(context))
    val media = MediaStorage(context)
    val fonts = FontLibrary(context)

    val config: StateFlow<LauncherConfig?> =
        configRepository.config.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // Carrega as fontes em uso assim que a configuração é lida, antes da primeira tela.
        scope.launch(Dispatchers.IO) {
            config.filterNotNull().map { it.fonts.fontIds() }.distinctUntilChanged().collect { fonts.preload(it) }
        }
    }

    val apps: StateFlow<List<AppEntry>?> = appRepository.apps
        .onEach { list ->
            visuals.clear() // ícones podem ter mudado após uma atualização de app
            configRepository.seedIfNeeded(list)
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val backup = BackupManager(context, configRepository)

    val watchNextRepository = WatchNextRepository(context)
    private val watchNextRefresh = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** "Ver a seguir" de todos os apps; relido quando algum app muda a lista ou em [refreshWatchNext]. */
    val watchNext: StateFlow<WatchNextState> = watchNextRepository.programs(watchNextRefresh)
        .stateIn(scope, SharingStarted.Eagerly, WatchNextState.Loading)

    /** Relê o "Ver a seguir" (ao voltar ao launcher ou depois de conceder a permissão). */
    fun refreshWatchNext() {
        watchNextRefresh.tryEmit(Unit)
    }

    fun edit(block: suspend ConfigRepository.() -> Unit) {
        scope.launch { configRepository.block() }
    }

    /** Restaura um backup ou tema e devolve o tipo. Chamar fora da main thread. */
    suspend fun restore(file: File): BackupManager.Kind {
        val restored = backup.restore(file)
        configRepository.update { current ->
            when (restored.kind) {
                BackupManager.Kind.THEME -> BackupManager.applyTheme(current, restored.config)
                BackupManager.Kind.BACKUP ->
                    configRepository.migrate(restored.config).copy(seeded = true, backup = current.backup)
            }
        }
        visuals.clear()
        fonts.forgetAll()
        return restored.kind
    }

    /** Backup automático: no máximo um por dia, sobrescrevendo o anterior. Falhas são ignoradas. */
    fun maybeAutoBackup() {
        val cfg = config.value ?: return
        if (!cfg.backup.auto || System.currentTimeMillis() - cfg.backup.lastAuto < 24 * 60 * 60 * 1000L) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                backup.export(cfg, backup.primaryFolder(), BackupManager.Kind.BACKUP, BackupManager.AUTO_NAME)
                configRepository.update { it.copy(backup = it.backup.copy(lastAuto = System.currentTimeMillis())) }
            }
        }
    }
}
