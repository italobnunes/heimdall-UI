package io.github.italobnunes.heimdall.about

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.Display
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.BuildConfig
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.data.WatchNextRepository
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.homekey.HomeLaunchers
import io.github.italobnunes.heimdall.install.ApkInstaller
import io.github.italobnunes.heimdall.ui.SettingHeader
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingsPage
import java.net.Inet4Address
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Linha de informação: só leitura (o OK não faz nada). */
private data class Info(val title: String, val value: String, val action: (() -> Unit)? = null)

private fun yesNo(context: Context, ok: Boolean) =
    context.getString(if (ok) R.string.about_status_on else R.string.about_status_off)

private fun date(millis: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** Sobre › Heimdall: versão, data, repositório e o estado das permissões do launcher. */
@Composable
fun AboutHeimdallScreen(config: LauncherConfig, appCount: Int, resumeTick: Int, onOpenChangelog: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val sections = remember(resumeTick, config, appCount, res) {
        val pm = context.packageManager
        val pkg = pm.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode.toLong()
        val releaseDate = runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(BuildConfig.RELEASE_DATE)!!
            DateFormat.getDateInstance(DateFormat.LONG).format(parsed)
        }.getOrDefault(BuildConfig.RELEASE_DATE)
        val repo = BuildConfig.REPOSITORY_URL
        val isHome = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            ?.activityInfo?.packageName == context.packageName

        listOf(
            R.string.about_section_version to listOf(
                Info(res.getString(R.string.about_version), "${pkg.versionName} ($code)"),
                Info(res.getString(R.string.about_whats_new), "›", onOpenChangelog),
                Info(res.getString(R.string.about_release_date), releaseDate),
                Info(
                    res.getString(R.string.about_build),
                    res.getString(if (BuildConfig.DEBUG) R.string.about_build_debug else R.string.about_build_release),
                ),
                Info(res.getString(R.string.about_repository), repo.removePrefix("https://")) { openUrl(context, repo) },
                Info(res.getString(R.string.about_package), context.packageName),
                Info(res.getString(R.string.about_installed), date(pkg.firstInstallTime)),
                Info(res.getString(R.string.about_updated), date(pkg.lastUpdateTime)),
            ),
            R.string.about_section_status to buildList {
                add(Info(res.getString(R.string.about_default_home), yesNo(context, isHome)))
                add(Info(res.getString(R.string.about_home_service), yesNo(context, HomeLaunchers.isServiceEnabled(context))))
                add(
                    Info(
                        res.getString(R.string.about_watch_next_permission),
                        yesNo(context, WatchNextRepository(context).hasPermission()),
                    ),
                )
                add(Info(res.getString(R.string.about_install_permission), yesNo(context, ApkInstaller.canInstall(context))))
                if (ApkInstaller.needsAllFilesAccess()) {
                    add(Info(res.getString(R.string.about_files_permission), yesNo(context, ApkInstaller.hasAllFilesAccess())))
                }
                add(Info(res.getString(R.string.about_parental), yesNo(context, config.parental.hasPin)))
            },
            R.string.about_section_config to listOf(
                Info(res.getString(R.string.about_apps_count), "$appCount"),
                Info(
                    res.getString(R.string.about_categories_count),
                    res.getString(
                        R.string.about_categories_value,
                        config.categories.count { !it.hidden },
                        config.categories.size,
                    ),
                ),
                Info(res.getString(R.string.about_hidden_apps), "${config.hiddenApps.size}"),
            ),
        )
    }
    // QR code à direita, sobre o wallpaper: abre o repositório no celular (a maioria das TVs não tem navegador).
    val qrCaption = stringResource(R.string.about_qr_caption)
    InfoPage(stringResource(R.string.shortcut_about_heimdall), "Heimdall UI ${BuildConfig.VERSION_NAME}", sections) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            QrCodeCard(BuildConfig.REPOSITORY_URL, qrCaption)
        }
    }
}

/** Sobre › Este dispositivo: aparelho, Android, hardware, tela, rede e ADB. */
@Composable
fun AboutDeviceScreen(resumeTick: Int) {
    val context = LocalContext.current
    val sections = remember(resumeTick) { deviceSections(context) }
    InfoPage(stringResource(R.string.shortcut_about_device), "${Build.MANUFACTURER} ${Build.MODEL}", sections)
}

@Composable
private fun InfoPage(
    title: String,
    subtitle: String,
    sections: List<Pair<Int, List<Info>>>,
    preview: (@Composable () -> Unit)? = null,
) {
    SettingsPage(title, subtitle, preview = preview) {
        sections.forEach { (header, infos) ->
            item { SettingHeader(stringResource(header)) }
            infos.forEach { info -> item { SettingItem(info.title, info.value) { info.action?.invoke() } } }
        }
    }
}

private fun deviceSections(context: Context): List<Pair<Int, List<Info>>> {
    fun s(id: Int) = context.getString(id)
    val unknown = s(R.string.about_unknown)

    val deviceName = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    val processor = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) {
        "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
    } else {
        Build.HARDWARE
    }

    val memory = ActivityManager.MemoryInfo().also {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
    }
    val storage = StatFs(Environment.getDataDirectory().path)
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)

    val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    val mode = display?.mode
    val resolution = mode?.let { "${it.physicalWidth} × ${it.physicalHeight} · ${"%.0f".format(it.refreshRate)} Hz" } ?: unknown
    @Suppress("DEPRECATION")
    val hdrTypes = display?.hdrCapabilities?.supportedHdrTypes?.toList()?.mapNotNull { type ->
        when (type) {
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
            Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
            Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
            else -> null
        }
    }?.distinct()
    val hdr = if (hdrTypes.isNullOrEmpty()) s(R.string.about_hdr_none) else hdrTypes.joinToString(", ")

    val (networkType, ip) = network(context)
    val adb = Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1

    return listOf(
        R.string.about_section_device to listOfNotNull(
            Info(s(R.string.about_model), "${Build.MANUFACTURER} ${Build.MODEL}"),
            deviceName?.takeIf { it.isNotBlank() }?.let { Info(s(R.string.about_device_name), it) },
            Info(s(R.string.about_processor), "$processor · ${Runtime.getRuntime().availableProcessors()} ${s(R.string.about_cores)}"),
            Info(s(R.string.about_architecture), Build.SUPPORTED_ABIS.firstOrNull() ?: unknown),
            Info(
                s(R.string.about_ram),
                context.getString(R.string.about_free_of, size(memory.availMem), size(memory.totalMem)),
            ),
            Info(
                s(R.string.about_storage),
                context.getString(R.string.about_free_of, size(storage.availableBytes), size(storage.totalBytes)),
            ),
        ),
        R.string.about_section_android to listOf(
            Info(s(R.string.about_android_version), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            Info(s(R.string.about_security_patch), Build.VERSION.SECURITY_PATCH.ifBlank { unknown }),
            Info(s(R.string.about_build_number), Build.DISPLAY),
            Info(s(R.string.about_kernel), System.getProperty("os.version") ?: unknown),
            Info(s(R.string.about_uptime), DateUtils.formatElapsedTime(SystemClock.elapsedRealtime() / 1000)),
            Info(s(R.string.about_language), Locale.getDefault().displayName),
            Info(s(R.string.about_timezone), TimeZone.getDefault().getDisplayName(false, TimeZone.LONG)),
        ),
        R.string.about_section_display to listOf(
            Info(s(R.string.about_resolution), resolution),
            Info(s(R.string.about_hdr), hdr),
        ),
        R.string.about_section_network to listOf(
            Info(s(R.string.about_connection), networkType),
            Info(s(R.string.about_ip), ip ?: unknown),
            Info(s(R.string.about_adb), yesNo(context, adb)),
        ),
    )
}

/** Tipo de conexão e IP (útil para o "adb connect"). */
private fun network(context: Context): Pair<String, String?> {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val active = cm?.activeNetwork ?: return context.getString(R.string.about_network_none) to null
    val caps = cm.getNetworkCapabilities(active)
    val type = when {
        caps == null -> context.getString(R.string.about_network_none)
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        else -> context.getString(R.string.about_network_other)
    }
    val ip = cm.getLinkProperties(active)?.linkAddresses
        ?.map { it.address }
        ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
        ?.hostAddress
    return type to ip
}

/** Abre o link no navegador; muitas TVs não têm navegador, então avisa e mostra o endereço. */
private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.about_no_browser, url), Toast.LENGTH_LONG).show()
    }
}
