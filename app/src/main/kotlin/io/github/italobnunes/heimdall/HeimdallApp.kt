package io.github.italobnunes.heimdall

import android.app.Application
import android.content.Context
import io.github.italobnunes.heimdall.core.data.AppRepository
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.data.ConfigRepository
import io.github.italobnunes.heimdall.core.data.MediaStorage
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HeimdallApp : Application() {
    val container by lazy { AppContainer(this) }
}

val Context.container: AppContainer get() = (applicationContext as HeimdallApp).container

/** Dependências do app inteiro (injeção manual). */
class AppContainer(context: Context) {
    /** Escopo do processo: edições de configuração não são canceladas ao trocar de tela. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val configRepository = ConfigRepository(context, CoroutineScope(SupervisorJob() + Dispatchers.IO))
    val appRepository = AppRepository(context)
    val visuals = AppVisuals(context)
    val media = MediaStorage(context)

    val config: StateFlow<LauncherConfig?> =
        configRepository.config.stateIn(scope, SharingStarted.Eagerly, null)

    val apps: StateFlow<List<AppEntry>?> = appRepository.apps
        .onEach { list ->
            visuals.clear() // ícones podem ter mudado após uma atualização de app
            configRepository.seedIfNeeded(list)
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    fun edit(block: suspend ConfigRepository.() -> Unit) {
        scope.launch { configRepository.block() }
    }
}
