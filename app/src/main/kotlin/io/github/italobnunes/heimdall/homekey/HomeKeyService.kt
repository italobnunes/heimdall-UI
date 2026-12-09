package io.github.italobnunes.heimdall.homekey

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.github.italobnunes.heimdall.MainActivity
import io.github.italobnunes.heimdall.container
import io.github.italobnunes.heimdall.core.model.HomeKeyConfig
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Faz o Heimdall assumir o botão Home sem precisar ser o launcher padrão:
 * 1. intercepta a tecla Home do controle;
 * 2. se mesmo assim o launcher de fábrica aparecer, reabre o Heimdall por cima.
 */
class HomeKeyService : AccessibilityService() {

    private val scope = MainScope()

    @Volatile private var settings = HomeKeyConfig()
    private var stockLaunchers: Set<String> = emptySet()
    private var lastLaunch = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        stockLaunchers = HomeLaunchers.stockLauncherPackages(this)
        scope.launch {
            container.config.filterNotNull().collect { settings = it.homeKey }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!settings.interceptKey || event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_UP) openHeimdall()
        return true // consome DOWN e UP para o sistema não abrir o launcher de fábrica
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!settings.replaceStockLauncher) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in stockLaunchers) openHeimdall()
    }

    private fun openHeimdall() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 600) return // evita abrir duas vezes seguidas
        lastLaunch = now
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
