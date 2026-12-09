package io.github.italobnunes.heimdall.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.ClockFormat
import io.github.italobnunes.heimdall.core.model.FontConfig
import io.github.italobnunes.heimdall.core.model.FontWeightChoice
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.TextElement
import io.github.italobnunes.heimdall.core.model.TextShadow
import io.github.italobnunes.heimdall.core.model.TextStyleSpec
import io.github.italobnunes.heimdall.fonts.FontLibrary
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import io.github.italobnunes.heimdall.fonts.rememberFontFamilies
import io.github.italobnunes.heimdall.home.AppCard
import io.github.italobnunes.heimdall.ui.ConfirmDialog
import io.github.italobnunes.heimdall.ui.SettingHeader
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val UI_SCALES = listOf(0.9f, 1f, 1.1f, 1.2f)
private val ELEMENT_SCALES = listOf(0.8f, 0.9f, 1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f)
private val LETTER_SPACINGS = listOf(0f, 0.03f, 0.06f, 0.1f, 0.15f, -0.02f)
private val LETTER_SPACING_LABELS = mapOf(
    0f to "Normal", 0.03f to "Leve", 0.06f to "Médio", 0.1f to "Largo", 0.15f to "Bem largo", -0.02f to "Justo",
)

/** Cores para os textos; null = branco (padrão). */
private val TEXT_COLORS: List<Pair<Long?, String>> = listOf(
    null to "Branco (padrão)",
    0xFFFFB74D to "Âmbar",
    0xFFFFE082 to "Amarelo-claro",
    0xFF80CBC4 to "Verde-água",
    0xFF90CAF9 to "Azul-claro",
    0xFFCE93D8 to "Lilás",
    0xFFEF9A9A to "Rosa",
    0xFFB0BEC5 to "Cinza",
    0xFF000000 to "Preto",
)

private fun closest(steps: List<Float>, value: Float) = steps.minBy { abs(it - value) }
private fun Float.percent() = "${(this * 100).toInt()}%"

private fun AppContainer.editFonts(transform: (FontConfig) -> FontConfig) =
    edit { update { it.copy(fonts = transform(it.fonts)) } }

/** Resumo de um estilo para a lista (ex.: "Serifada · 130%"). */
private fun summary(spec: TextStyleSpec, library: FontLibrary): String {
    if (spec.isDefault) return "Padrão"
    return buildList {
        spec.font?.let { add(library.displayName(it)) }
        if (spec.scale != 1f) add(spec.scale.percent())
        if (spec.weight != FontWeightChoice.DEFAULT) add(spec.weight.label)
    }.joinToString(" · ").ifEmpty { "Personalizado" }
}

// ---- Tela principal ----------------------------------------------------------

@Composable
fun FontSettingsScreen(
    config: LauncherConfig,
    apps: List<AppEntry>,
    container: AppContainer,
    navigate: (Screen) -> Unit,
) {
    val fonts = config.fonts
    val library = container.fonts
    val imported by produceState(emptyList<FontLibrary.FontOption>()) {
        value = withContext(Dispatchers.IO) { library.imported() }
    }
    var confirmReset by remember { mutableStateOf(false) }
    val samples = remember(config, apps) { previewApps(config, apps) }

    SettingsPage(
        title = "Fontes",
        subtitle = "As mudanças aparecem na hora, na prévia ao lado",
        preview = { FontsPreview(samples, config, container) },
    ) {
        item { SettingHeader("Interface") }
        item {
            SettingItem("Fonte da interface", library.displayName(fonts.uiFont), "Menus, ajustes e textos sem estilo próprio") {
                navigate(Screen.FontPicker(null))
            }
        }
        item {
            val current = closest(UI_SCALES, fonts.uiScale)
            SettingItem("Tamanho dos textos", current.percent(), "Aperte OK para alternar") {
                container.editFonts { it.copy(uiScale = UI_SCALES.next(current)) }
            }
        }

        item { SettingHeader("Tela inicial") }
        items(TextElement.entries) { element ->
            SettingItem(element.label, summary(fonts[element], library), "Fonte, tamanho, peso, cor, sombra e espaçamento") {
                navigate(Screen.FontElementEditor(element))
            }
        }

        item { SettingHeader("Minhas fontes") }
        item {
            SettingItem("Gerenciar fontes", "${imported.size}", "Importar arquivos TTF/OTF da TV ou de um pendrive") {
                navigate(Screen.FontManager)
            }
        }
        item { SettingItem("Restaurar fontes padrão") { confirmReset = true } }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Voltar todas as fontes e estilos ao padrão?",
            confirmLabel = "Restaurar",
            onConfirm = { container.editFonts { FontConfig() } },
            onDismiss = { confirmReset = false },
        )
    }
}

// ---- Estilo de um elemento ----------------------------------------------------

@Composable
fun FontElementScreen(
    element: TextElement,
    config: LauncherConfig,
    apps: List<AppEntry>,
    container: AppContainer,
    navigate: (Screen) -> Unit,
) {
    val spec = config.fonts[element]
    val library = container.fonts
    val samples = remember(config, apps) { previewApps(config, apps) }
    fun edit(transform: (TextStyleSpec) -> TextStyleSpec) =
        container.editFonts { it.with(element, transform(it[element])) }

    SettingsPage(
        title = element.label,
        subtitle = "Aperte OK para alternar entre as opções",
        preview = { FontsPreview(samples, config, container) },
    ) {
        item {
            SettingItem("Fonte", spec.font?.let(library::displayName) ?: "Igual à interface") {
                navigate(Screen.FontPicker(element))
            }
        }
        item {
            val current = closest(ELEMENT_SCALES, spec.scale)
            SettingItem("Tamanho", current.percent()) { edit { it.copy(scale = ELEMENT_SCALES.next(current)) } }
        }
        item { SettingItem("Peso", spec.weight.label) { edit { it.copy(weight = FontWeightChoice.entries.next(it.weight)) } } }
        item { SettingItem("Itálico", if (spec.italic) "Sim" else "Não") { edit { it.copy(italic = !it.italic) } } }
        item {
            val current = TEXT_COLORS.firstOrNull { it.first == spec.color } ?: TEXT_COLORS.first()
            SettingItem("Cor", current.second) { edit { it.copy(color = TEXT_COLORS.next(current).first) } }
        }
        item { SettingItem("Sombra", spec.shadow.label) { edit { it.copy(shadow = TextShadow.entries.next(it.shadow)) } } }
        item {
            val current = closest(LETTER_SPACINGS, spec.letterSpacing)
            SettingItem("Espaço entre letras", LETTER_SPACING_LABELS[current]) {
                edit { it.copy(letterSpacing = LETTER_SPACINGS.next(current)) }
            }
        }
        item { SettingItem("Letras maiúsculas", if (spec.uppercase) "Sim" else "Não") { edit { it.copy(uppercase = !it.uppercase) } } }
        item { SettingItem("Restaurar o padrão deste texto") { edit { TextStyleSpec() } } }
        if (element == TextElement.CLOCK) {
            item { SettingNote("Formato da hora e data: Ajustes › Relógio.") }
        }
    }
}

// ---- Escolha de fonte ---------------------------------------------------------

@Composable
fun FontPickerScreen(
    element: TextElement?,
    config: LauncherConfig,
    container: AppContainer,
    navigate: (Screen) -> Unit,
    onDone: () -> Unit,
) {
    val library = container.fonts
    val imported by produceState<List<FontLibrary.FontOption>?>(null) {
        value = withContext(Dispatchers.IO) { library.imported() }
    }
    val options = library.systemFonts + imported.orEmpty()
    val families = rememberFontFamilies(library, options.map { it.id }.toSet())
    val current = if (element == null) config.fonts.uiFont else config.fonts[element].font

    fun choose(id: String?) {
        container.editFonts { fonts ->
            if (element == null) fonts.copy(uiFont = id ?: FontConfig.SYSTEM_DEFAULT)
            else fonts.with(element, fonts[element].copy(font = id))
        }
        onDone()
    }

    SettingsPage(
        title = if (element == null) "Fonte da interface" else "Fonte: ${element.label}",
        subtitle = "Cada nome aparece na própria fonte",
        focusKey = imported == null,
    ) {
        if (element != null) {
            item {
                SettingItem(
                    "Igual à interface",
                    if (current == null) "Em uso" else null,
                    library.displayName(config.fonts.uiFont),
                ) { choose(null) }
            }
        }
        item { SettingHeader("Fontes do sistema") }
        items(library.systemFonts, key = { it.id }) { font ->
            SettingItem(font.name, if (current == font.id) "Em uso" else null, titleFont = families[font.id]) { choose(font.id) }
        }
        item { SettingHeader("Minhas fontes") }
        val list = imported
        when {
            list == null -> item { SettingNote("Carregando…") }
            list.isEmpty() -> item { SettingNote("Nenhuma fonte importada ainda.") }
            else -> items(list, key = { it.id }) { font ->
                SettingItem(font.name, if (current == font.id) "Em uso" else null, titleFont = families[font.id]) { choose(font.id) }
            }
        }
        item { SettingItem("＋  Importar fonte (TTF/OTF)…") { navigate(Screen.FontImportPicker) } }
    }
}

// ---- Gerenciador --------------------------------------------------------------

@Composable
fun FontManagerScreen(container: AppContainer, navigate: (Screen) -> Unit) {
    val library = container.fonts
    var reload by remember { mutableIntStateOf(0) }
    val imported by produceState<List<FontLibrary.FontOption>?>(null, reload) {
        value = withContext(Dispatchers.IO) { library.imported() }
    }
    val families = rememberFontFamilies(library, imported.orEmpty().map { it.id }.toSet())
    var toDelete by remember { mutableStateOf<FontLibrary.FontOption?>(null) }

    SettingsPage(
        title = "Minhas fontes",
        subtitle = "Aperte OK numa fonte para excluí-la",
        focusKey = imported?.size,
    ) {
        item {
            SettingItem("＋  Importar fonte (TTF/OTF)…", description = "Da memória da TV ou de um pendrive") {
                navigate(Screen.FontImportPicker)
            }
        }
        val list = imported
        when {
            list == null -> item { SettingNote("Carregando…") }
            list.isEmpty() -> item {
                SettingNote(
                    "Nenhuma fonte importada. Copie arquivos .ttf ou .otf para um pendrive ou para a TV " +
                        "(por exemplo, fontes de licença livre do Google Fonts baixadas no computador).",
                )
            }
            else -> items(list, key = { it.id }) { font ->
                SettingItem(font.name, "${(font.sizeBytes + 1023) / 1024} KB", titleFont = families[font.id]) { toDelete = font }
            }
        }
    }

    toDelete?.let { font ->
        ConfirmDialog(
            title = "Excluir a fonte \"${font.name}\"? Textos que a usam voltam à fonte padrão.",
            confirmLabel = "Excluir",
            onConfirm = {
                container.editFonts { it.withoutFont(font.id) }
                library.delete(font.id)
                reload++
            },
            onDismiss = { toDelete = null },
        )
    }
}

// ---- Pré-visualização ---------------------------------------------------------

/** Miniatura da tela inicial com os estilos atuais: relógio, data, título de categoria e cards. */
@Composable
private fun FontsPreview(samples: List<AppEntry>, config: LauncherConfig, container: AppContainer) {
    val styles = LocalElementStyles.current
    val now = remember { Date() }
    val time = remember(config.clock.format) {
        when (config.clock.format) {
            ClockFormat.SYSTEM -> DateFormat.getTimeInstance(DateFormat.SHORT)
            ClockFormat.H24 -> SimpleDateFormat("HH:mm", Locale.getDefault())
            ClockFormat.H12 -> SimpleDateFormat("h:mm a", Locale.getDefault())
        }.format(now)
    }
    val date = remember {
        val locale = Locale.getDefault()
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
            .format(now).replaceFirstChar { it.uppercase() }
    }
    // Na prévia o nome aparece sempre, para mostrar o estilo dos nomes dos apps.
    val cardStyle = config.cards.copy(labelMode = LabelMode.ALWAYS)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(styles.clock.text(time), style = styles.clock.style)
        if (config.clock.showDate) Text(styles.date.text(date), style = styles.date.style)
        Spacer(Modifier.height(20.dp))
        Text(styles.categoryTitle.text("Favoritos"), style = styles.categoryTitle.style)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            samples.forEachIndexed { i, app ->
                AppCard(
                    app = app,
                    style = cardStyle,
                    override = config.cardOverrides[app.key],
                    visuals = container.visuals,
                    onClick = {},
                    onLongClick = {},
                    forceFocused = i == 0,
                    interactive = false,
                )
            }
        }
    }
}
