package io.github.italobnunes.heimdall.core.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.util.DisplayMetrics
import androidx.core.graphics.drawable.toBitmap
import io.github.italobnunes.heimdall.core.model.AppEntry
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pacotes de ícones no formato padrão dos launchers de celular (ADW, Nova, Candybar, Blueprint):
 * `appfilter.xml` liga cada componente a um drawable; `drawable.xml` lista os ícones para escolha.
 *
 * O pacote é lido uma vez, sob demanda e fora da main thread, e fica só o mapa de nomes em memória.
 */
class IconPacks(private val context: Context) {

    data class Pack(val packageName: String, val label: String)

    private class PackData(
        val res: Resources,
        /** "pacote/atividade" → drawable. */
        val byComponent: Map<String, String>,
        /** pacote → drawable (usado quando a atividade do app de TV difere da do celular). */
        val byPackage: Map<String, String>,
        /** Todos os ícones do pacote, na ordem do autor, sem repetição. */
        val all: List<String>,
    )

    private val loaded = ConcurrentHashMap<String, PackData>()

    /** Pacotes de ícones instalados. Chamar fora da main thread. */
    fun installed(): List<Pack> {
        val pm = context.packageManager
        return THEME_ACTIONS
            .flatMap { action -> runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList()) }
            .map { it.activityInfo.packageName }
            .distinct()
            .mapNotNull { pkg ->
                runCatching {
                    Pack(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString())
                }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
    }

    /** Nome do drawable do pacote para este app, ou null se o pacote não o cobre. */
    fun drawableFor(pack: String, app: AppEntry): String? {
        val data = data(pack) ?: return null
        return data.byComponent["${app.packageName}/${app.activityName}"] ?: data.byPackage[app.packageName]
    }

    /** Todos os ícones do pacote (para o seletor). */
    fun allIcons(pack: String): List<String> = data(pack)?.all.orEmpty()

    /**
     * Carrega um ícone do pacote mantendo a proporção original (alguns pacotes de TV trazem banners),
     * com o lado maior igual a [maxSide] pixels.
     */
    @SuppressLint("DiscouragedApi")
    fun load(pack: String, drawable: String, maxSide: Int): Bitmap? {
        val data = data(pack) ?: return null
        val id = data.res.getIdentifier(drawable, "drawable", pack).takeIf { it != 0 }
            ?: data.res.getIdentifier(drawable, "mipmap", pack).takeIf { it != 0 }
            ?: return null
        val d = runCatching { data.res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXHIGH, null) }.getOrNull()
            ?: return null
        val w = d.intrinsicWidth.takeIf { it > 0 } ?: maxSide
        val h = d.intrinsicHeight.takeIf { it > 0 } ?: maxSide
        val scale = maxSide.toFloat() / max(w, h)
        return runCatching {
            d.toBitmap((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
        }.getOrNull()
    }

    /** Esquece os pacotes lidos (ex.: algum app foi instalado, atualizado ou removido). */
    fun forgetAll() = loaded.clear()

    private fun data(pack: String): PackData? = loaded[pack] ?: runCatching { parse(pack) }.getOrNull()?.also { loaded[pack] = it }

    @SuppressLint("DiscouragedApi")
    private fun parse(pack: String): PackData {
        val res = context.packageManager.getResourcesForApplication(pack)
        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        val all = LinkedHashSet<String>()

        withXml(res, pack, "appfilter") { parser ->
            if (parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && !drawable.isNullOrBlank()) {
                    parseComponent(component)?.let { (pkg, activity) ->
                        byComponent.putIfAbsent("$pkg/$activity", drawable)
                        byPackage.putIfAbsent(pkg, drawable)
                    }
                    all += drawable
                }
            }
        }
        // drawable.xml traz a lista "oficial" de ícones, inclusive os que não estão no appfilter.
        val listed = LinkedHashSet<String>()
        withXml(res, pack, "drawable") { parser ->
            if (parser.name == "item") parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let { listed += it }
        }
        return PackData(res, byComponent, byPackage, (listed + all).toList())
    }

    /** Lê res/xml/<name>.xml ou, se não existir, assets/<name>.xml do pacote. */
    @SuppressLint("DiscouragedApi")
    private fun withXml(res: Resources, pack: String, name: String, onTag: (XmlPullParser) -> Unit) {
        val id = res.getIdentifier(name, "xml", pack)
        val stream = if (id == 0) runCatching { res.assets.open("$name.xml") }.getOrNull() ?: return else null
        val parser: XmlPullParser = if (stream == null) {
            res.getXml(id)
        } else {
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream.reader()) }
        }
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) onTag(parser)
                event = parser.next()
            }
        } catch (_: Exception) {
            // XML malformado: fica com o que foi lido até aqui.
        } finally {
            stream?.close()
            (parser as? android.content.res.XmlResourceParser)?.close()
        }
    }

    companion object {
        /** Intents que os pacotes de ícones declaram para serem encontrados pelos launchers. */
        val THEME_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME",
        )

        /** "ComponentInfo{pacote/atividade}" → (pacote, atividade completa). */
        fun parseComponent(raw: String): Pair<String, String>? {
            val inner = raw.substringAfter('{', "").substringBefore('}', "")
            val pkg = inner.substringBefore('/', "").trim()
            var activity = inner.substringAfter('/', "").trim()
            if (pkg.isEmpty() || activity.isEmpty()) return null
            if (activity.startsWith(".")) activity = pkg + activity
            return pkg to activity
        }
    }
}
