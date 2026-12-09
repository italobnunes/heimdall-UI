package io.github.italobnunes.heimdall.homekey

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.italobnunes.heimdall.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Abre o Heimdall quando a TV termina de ligar (se a opção estiver ativa). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val config = withTimeoutOrNull(5_000) { app.container.config.filterNotNull().first() }
                if (config?.homeKey?.openOnWake == true) HomeLaunchers.openHeimdall(app)
            } finally {
                pending.finish()
            }
        }
    }
}
