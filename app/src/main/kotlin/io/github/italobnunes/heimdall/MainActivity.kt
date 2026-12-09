package io.github.italobnunes.heimdall

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import io.github.italobnunes.heimdall.core.data.AppRepository
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.ui.HeimdallTheme
import io.github.italobnunes.heimdall.home.HomeScreen

class MainActivity : ComponentActivity() {

    private val appRepository by lazy { AppRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Na tela inicial, "Voltar" não deve fechar o launcher.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            HeimdallTheme {
                HomeScreen(
                    loadApps = appRepository::loadLaunchableApps,
                    onAppClick = ::launchApp,
                    onOpenSystemSettings = { startSafely(Intent(Settings.ACTION_SETTINGS)) },
                )
            }
        }
    }

    private fun launchApp(app: AppEntry) {
        startSafely(
            Intent(Intent.ACTION_MAIN)
                .setClassName(app.packageName, app.activityName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Não foi possível abrir", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, "Sem permissão para abrir", Toast.LENGTH_SHORT).show()
        }
    }
}
