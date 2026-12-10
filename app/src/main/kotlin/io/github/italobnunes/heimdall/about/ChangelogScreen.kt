package io.github.italobnunes.heimdall.about

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.BuildConfig
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.ui.SettingHeader
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Uma versão do CHANGELOG: número e itens (já sem a marcação Markdown). */
private data class Release(val version: String, val items: List<String>)

/**
 * Lê o CHANGELOG.md que o build copia para os assets. Formato: "## versão" e itens "- texto",
 * com linhas seguintes indentadas continuando o item.
 */
private fun readChangelog(context: Context): List<Release> {
    val text = runCatching { context.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() } }
        .getOrNull() ?: return emptyList()
    val releases = mutableListOf<Release>()
    var version: String? = null
    val items = mutableListOf<String>()
    fun flush() {
        version?.let { releases += Release(it, items.toList()) }
        items.clear()
    }
    for (raw in text.lines()) {
        val line = raw.trimEnd()
        when {
            line.startsWith("## ") -> {
                flush()
                version = line.removePrefix("## ").trim()
            }
            line.startsWith("- ") -> items += line.removePrefix("- ").trim()
            line.startsWith("  ") && line.isNotBlank() && items.isNotEmpty() ->
                items[items.lastIndex] = items.last() + " " + line.trim()
        }
    }
    flush()
    return releases.map { r -> r.copy(items = r.items.map(::plain)) }
}

/** Tira a marcação Markdown que não faz sentido na TV (negrito e código). */
private fun plain(text: String) = text.replace("**", "").replace("`", "")

/** "Novidades desta versão": a versão instalada primeiro, depois as anteriores. */
@Composable
fun ChangelogScreen() {
    val context = LocalContext.current
    val res = LocalResources.current
    val releases by produceState<List<Release>?>(null) { value = withContext(Dispatchers.IO) { readChangelog(context) } }
    val current = BuildConfig.VERSION_NAME.substringBefore("-") // "1.1.0-debug" → "1.1.0"

    SettingsPage(stringResource(R.string.about_whats_new), "Heimdall UI ${BuildConfig.VERSION_NAME}") {
        val list = releases ?: return@SettingsPage
        if (list.isEmpty()) {
            item { SettingNote(stringResource(R.string.about_changelog_missing)) }
            return@SettingsPage
        }
        // A versão instalada em destaque; se não estiver no CHANGELOG, a mais recente.
        val highlighted = list.firstOrNull { it.version == current } ?: list.first()
        val ordered = listOf(highlighted) + list.filter { it !== highlighted }
        ordered.forEachIndexed { index, release ->
            val header = if (index == 0) {
                res.getString(R.string.about_changelog_this_version, release.version)
            } else {
                res.getString(R.string.about_changelog_version, release.version)
            }
            item { SettingHeader(header) }
            release.items.forEach { text -> item { SettingItem("• $text") {} } }
        }
    }
}
