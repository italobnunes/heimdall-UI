package io.github.italobnunes.heimdall.core.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.AppUsage
import io.github.italobnunes.heimdall.core.model.CardOverride
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private object ConfigSerializer : Serializer<LauncherConfig> {
    override val defaultValue = LauncherConfig()

    override suspend fun readFrom(input: InputStream): LauncherConfig = try {
        json.decodeFromString(LauncherConfig.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Configuração inválida", e)
    }

    override suspend fun writeTo(t: LauncherConfig, output: OutputStream) {
        output.write(json.encodeToString(LauncherConfig.serializer(), t).encodeToByteArray())
    }
}

/** Lê e grava a configuração do launcher (arquivo JSON via DataStore). */
class ConfigRepository(context: Context, scope: CoroutineScope) {

    private val store: DataStore<LauncherConfig> = DataStoreFactory.create(
        serializer = ConfigSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { LauncherConfig() },
        scope = scope,
        produceFile = { context.dataStoreFile("launcher_config.json") },
    )

    val config: Flow<LauncherConfig> = store.data

    /** Texto JSON da configuração (para o backup). */
    fun toJson(config: LauncherConfig): String = json.encodeToString(LauncherConfig.serializer(), config)

    /** @throws SerializationException se o texto não for uma configuração válida. */
    fun fromJson(text: String): LauncherConfig = json.decodeFromString(LauncherConfig.serializer(), text)

    suspend fun update(transform: (LauncherConfig) -> LauncherConfig) {
        store.updateData(transform)
    }

    // ---- Operações comuns -------------------------------------------------

    /** Na primeira execução, preenche Favoritos com alguns apps de TV. */
    suspend fun seedIfNeeded(apps: List<AppEntry>) = update { raw ->
        val c = migrate(raw)
        if (c.seeded || apps.isEmpty()) return@update c
        val favorites = apps.filter { it.isTvApp }.take(8).map { it.key }
        c.copy(
            seeded = true,
            categories = c.categories.map {
                if (it.id == Category.FAVORITES_ID && it.appKeys.isEmpty()) it.copy(appKeys = favorites) else it
            },
        )
    }

    /** Atualiza configurações de versões anteriores (e backups antigos restaurados). */
    fun migrate(c: LauncherConfig): LauncherConfig {
        if (c.version >= LauncherConfig.CURRENT_VERSION) return c
        var categories = c.categories
        // v1: categoria "Entradas" (HDMI/AV), logo antes de "Todos os apps".
        if (categories.none { it.type == CategoryType.INPUTS }) {
            val inputs = Category("inputs", "", CategoryType.INPUTS)
            val at = categories.indexOfFirst { it.type == CategoryType.ALL_APPS }
            categories = if (at < 0) categories + inputs else categories.toMutableList().apply { add(at, inputs) }
        }
        // v3: nomes padrão em português viram "" (nome traduzido); nomes escolhidos pelo usuário ficam.
        if (c.version < 3) {
            categories = categories.map {
                val builtIn = it.type != CategoryType.CUSTOM || it.id == Category.FAVORITES_ID
                if (builtIn && it.name in Category.LEGACY_DEFAULT_NAMES) it.copy(name = "") else it
            }
        }
        // v4: fileira "Ver a seguir" e ordem no estilo Projectivy: Favoritos, Apps de TV, Ver a seguir, o resto.
        if (c.version < 4) {
            if (categories.none { it.type == CategoryType.WATCH_NEXT }) {
                categories = categories + Category(Category.WATCH_NEXT_ID, "", CategoryType.WATCH_NEXT)
            }
            val leading = listOfNotNull(
                categories.firstOrNull { it.id == Category.FAVORITES_ID },
                categories.firstOrNull { it.type == CategoryType.TV_APPS },
                categories.firstOrNull { it.type == CategoryType.WATCH_NEXT },
            )
            categories = leading + categories.filterNot { it in leading }
        }
        // v5: fileira "Configuração" logo depois do "Ver a seguir"; "Todos os apps" vira atalho e é ocultada.
        if (c.version < 5) {
            if (categories.none { it.type == CategoryType.SHORTCUTS }) {
                val shortcuts = Category(Category.SHORTCUTS_ID, "", CategoryType.SHORTCUTS)
                val after = categories.indexOfFirst { it.type == CategoryType.WATCH_NEXT }
                categories = categories.toMutableList().apply { add(if (after < 0) size else after + 1, shortcuts) }
            }
            categories = categories.map { if (it.type == CategoryType.ALL_APPS) it.copy(hidden = true) else it }
        }
        // v6: fileira "Aplicativos" (instalar APK) logo depois da "Configuração".
        if (c.version < 6 && categories.none { it.type == CategoryType.APP_TOOLS }) {
            val tools = Category(Category.APP_TOOLS_ID, "", CategoryType.APP_TOOLS)
            val after = categories.indexOfFirst { it.type == CategoryType.SHORTCUTS }
            categories = categories.toMutableList().apply { add(if (after < 0) size else after + 1, tools) }
        }
        // v7: "Sistema" logo depois de "Aplicativos"; "Sobre" no fim.
        if (c.version < 7) {
            if (categories.none { it.type == CategoryType.SYSTEM }) {
                val system = Category(Category.SYSTEM_ID, "", CategoryType.SYSTEM)
                val after = categories.indexOfFirst { it.type == CategoryType.APP_TOOLS }
                categories = categories.toMutableList().apply { add(if (after < 0) size else after + 1, system) }
            }
            if (categories.none { it.type == CategoryType.ABOUT }) {
                categories = categories + Category(Category.ABOUT_ID, "", CategoryType.ABOUT)
            }
        }
        return c.copy(version = LauncherConfig.CURRENT_VERSION, categories = categories)
    }

    suspend fun recordLaunch(appKey: String) = update { c ->
        val old = c.usage[appKey] ?: AppUsage()
        c.copy(usage = c.usage + (appKey to AppUsage(old.launchCount + 1, System.currentTimeMillis())))
    }

    suspend fun setHidden(appKey: String, hidden: Boolean) = update { c ->
        c.copy(hiddenApps = if (hidden) c.hiddenApps + appKey else c.hiddenApps - appKey)
    }

    suspend fun setCustomLabel(appKey: String, label: String?) = update { c ->
        c.copy(customLabels = if (label.isNullOrBlank()) c.customLabels - appKey else c.customLabels + (appKey to label.trim()))
    }

    /** Altera a personalização de um card; personalizações vazias são removidas. */
    suspend fun editCardOverride(appKey: String, transform: (CardOverride) -> CardOverride) = update { c ->
        val updated = transform(c.cardOverrides[appKey] ?: CardOverride())
        c.copy(cardOverrides = if (updated.isEmpty) c.cardOverrides - appKey else c.cardOverrides + (appKey to updated))
    }

    /** [name] vazio numa categoria automática = nome padrão traduzido. */
    suspend fun addCategory(name: String, type: CategoryType = CategoryType.CUSTOM) = update { c ->
        c.copy(categories = c.categories + Category(UUID.randomUUID().toString(), name.trim(), type))
    }

    suspend fun renameCategory(id: String, name: String) = updateCategory(id) { it.copy(name = name.trim()) }

    suspend fun deleteCategory(id: String) = update { c -> c.copy(categories = c.categories.filterNot { it.id == id }) }

    suspend fun moveCategory(id: String, delta: Int) = update { c ->
        c.copy(categories = c.categories.moved(c.categories.indexOfFirst { it.id == id }, delta))
    }

    suspend fun setCategoryApps(id: String, appKeys: List<String>) = updateCategory(id) { it.copy(appKeys = appKeys) }

    suspend fun addToCategory(id: String, appKey: String) = updateCategory(id) {
        if (appKey in it.appKeys) it else it.copy(appKeys = it.appKeys + appKey)
    }

    suspend fun removeFromCategory(id: String, appKey: String) = updateCategory(id) { it.copy(appKeys = it.appKeys - appKey) }

    /**
     * Move um app [delta] posições entre os apps visíveis da fileira ([visible], na ordem da tela).
     * Apps guardados mas invisíveis (ocultos, desinstalados) não contam como posição: assim cada
     * aperto do controle sempre move o card. Funciona também nas categorias automáticas com ordem
     * manual (Apps de TV etc.), onde [visible] traz os apps que ainda não tinham posição salva.
     */
    suspend fun moveInCategory(id: String, appKey: String, delta: Int, visible: List<String>) = updateCategory(id) {
        val visibleSet = visible.toSet()
        val stored = it.appKeys.toSet()
        // Mesma ordem que a tela mostra: os já posicionados e, depois, os novos.
        val order = it.appKeys.filter { k -> k in visibleSet } + visible.filter { k -> k !in stored }
        val moved = order.moved(order.indexOf(appKey), delta)
        it.copy(appKeys = moved + it.appKeys.filter { k -> k !in visibleSet })
    }

    suspend fun setFavorite(appKey: String, favorite: Boolean) =
        if (favorite) addToCategory(Category.FAVORITES_ID, appKey) else removeFromCategory(Category.FAVORITES_ID, appKey)

    private suspend fun updateCategory(id: String, transform: (Category) -> Category) = update { c ->
        c.copy(categories = c.categories.map { if (it.id == id) transform(it) else it })
    }
}

private fun <T> List<T>.moved(index: Int, delta: Int): List<T> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}
