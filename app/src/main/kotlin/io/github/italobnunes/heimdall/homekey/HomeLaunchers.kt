package io.github.italobnunes.heimdall.homekey

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import io.github.italobnunes.heimdall.MainActivity

/** Utilidades sobre o launcher de fábrica e o estado do serviço de acessibilidade. */
object HomeLaunchers {

    /** Launchers de fábrica conhecidos (Google TV, Android TV, Fire TV, Xiaomi). */
    private val KNOWN = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.amazon.tv.launcher",
        "com.mitv.tvhome",
    )

    /** Pacotes que não devem ser tratados como launcher (assistentes de configuração etc.). */
    private val IGNORED = setOf("com.android.settings", "com.android.tv.settings")

    fun stockLauncherPackages(context: Context): Set<String> {
        val homes = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_ALL,
        ).map { it.activityInfo.packageName }
        return (homes + KNOWN)
            .filter { it != context.packageName && it !in IGNORED && "setup" !in it && "provision" !in it }
            .toSet()
    }

    /** Launcher de fábrica instalado neste aparelho (para o comando ADB opcional). */
    fun installedStockLauncher(context: Context): String? {
        val pm = context.packageManager
        return stockLauncherPackages(context).firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    /** Traz o Heimdall para a frente (tecla Home, boot, saída do standby). */
    fun openHeimdall(context: Context) {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    fun serviceComponent(context: Context) = ComponentName(context, HomeKeyService::class.java)

    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = serviceComponent(context)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}
