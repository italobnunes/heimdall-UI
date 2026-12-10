package io.github.italobnunes.heimdall.install

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.IntentCompat
import io.github.italobnunes.heimdall.R
import java.io.File

/**
 * Instala APKs da memória da TV pelo instalador do sistema (PackageInstaller).
 * O Android sempre mostra a tela de confirmação dele: o Heimdall não instala nada sozinho.
 */
object ApkInstaller {

    /** O usuário liberou "Instalar apps desconhecidos" para o Heimdall? */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Android 11+: sem "acesso a todos os arquivos", o seletor não enxerga APKs (só fotos e vídeos). */
    fun needsAllFilesAccess(): Boolean = Build.VERSION.SDK_INT >= 30

    fun hasAllFilesAccess(): Boolean = !needsAllFilesAccess() || Environment.isExternalStorageManager()

    /** Abre a tela do sistema que libera a instalação de apps pelo Heimdall. false se a TV não tiver nenhuma. */
    fun openUnknownSourcesSettings(context: Context): Boolean = startFirst(
        context,
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
    )

    /** Abre a tela do sistema de "acesso a todos os arquivos". false se a TV não tiver nenhuma. */
    fun openAllFilesSettings(context: Context): Boolean = Build.VERSION.SDK_INT >= 30 && startFirst(
        context,
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
    )

    private fun startFirst(context: Context, vararg intents: Intent): Boolean = intents.any { intent ->
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    /**
     * Copia o APK para uma sessão de instalação e pede a confirmação do sistema.
     * Chamar fora da main thread. O resultado chega em [InstallResultReceiver].
     */
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(apk.length())
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val result = Intent(context, InstallResultReceiver::class.java)
                // Mutável: o sistema preenche o status e a tela de confirmação nesta intent (explícita, só para nós).
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(context, sessionId, result, flags)
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }
}

/** Recebe o andamento da instalação: abre a confirmação do sistema e avisa o resultado. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: ActivityNotFoundException) {
                    toast(context, context.getString(R.string.install_failed, e.message ?: ""))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                val name = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME).orEmpty()
                toast(context, context.getString(R.string.install_success, name))
            }
            // Cancelado na tela de confirmação: não precisa de aviso.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "($status)"
                toast(context, context.getString(R.string.install_failed, message))
            }
        }
    }

    private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}
