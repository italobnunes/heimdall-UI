package io.github.italobnunes.heimdall.settings

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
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
import io.github.italobnunes.heimdall.ui.label
import io.github.italobnunes.heimdall.ui.labelRes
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
    0f to R.string.fonts_letter_spacing_normal,
    0.03f to R.string.fonts_letter_spacing_slight,
    0.06f to R.string.fonts_letter_spacing_medium,
    0.1f to R.string.fonts_letter_spacing_wide,
    0.15f to R.string.fonts_letter_spacing_extra_wide,
    -0.02f to R.string.fonts_letter_spacing_tight,
)

/** Cores para os textos; null = branco (padrão). */
private val TEXT_COLORS: List<Pair<Long?, Int>> = listOf(
    null to R.string.fonts_color_white,
    0xFFFFB74D to R.string.fonts_color_amber,
    0xFFFFE082 to R.string.fonts_color_light_yellow,
    0xFF80CBC4 to R.string.fonts_color_aqua,
    0xFF90CAF9 to R.string.fonts_color_light_blue,
    0xFFCE93D8 to R.string.fonts_color_lilac,
    0xFFEF9A9A to R.string.fonts_color_pink,
    0xFFB0BEC5 to R.string.fonts_color_gray,
    0xFF000000 to R.string.fonts_color_black,
)

private fun closest(steps: List<Float>, value: Float) = steps.minBy { abs(it - value) }
private fun Float.percent() = "${(this * 100).toInt()}%"

private fun AppContainer.editFonts(transform: (FontConfig) -> FontConfig) =
    edit { update { it.copy(fonts = transform(it.fonts)) } }

/** Resumo de um estilo para a lista (ex.: "Serifada · 130%"). */
private fun summary(spec: TextStyleSpec, library: FontLibrary, context: Context): String {
    if (spec.isDefault) return context.getString(R.string.fonts_summary_default)
    return buildList {
        spec.font?.let { add(library.displayName(it)) }
        if (spec.scale != 1f) add(spec.scale.percent())
        if (spec.weight != FontWeightChoice.DEFAULT) add(context.getString(spec.weight.labelRes))
    }.joinToString(" · ").ifEmpty { context.getString(R.string.fonts_summary_custom) }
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
    val context = LocalContext.current

    SettingsPage(
        title = stringResource(R.string.fonts_title),
        subtitle = stringResource(R.string.fonts_subtitle),
        preview = { FontsPreview(samples, config, container) },
    ) {
        item { SettingHeader(stringResource(R.string.fonts_header_interface)) }
        item {
            SettingItem(stringResource(R.string.fonts_ui_font), library.displayName(fonts.uiFont), stringResource(R.string.fonts_ui_font_desc)) {
                navigate(Screen.FontPicker(null))
            }
        }
        item {
            val current = closest(UI_SCALES, fonts.uiScale)
            SettingItem(stringResource(R.string.fonts_text_size), current.percent(), stringResource(R.string.fonts_press_ok_toggle)) {
                container.editFonts { it.copy(uiScale = UI_SCALES.next(current)) }
            }
        }

        item { SettingHeader(stringResource(R.string.fonts_header_home)) }
        items(TextElement.entries) { element ->
            SettingItem(element.label(), summary(fonts[element], library, context), stringResource(R.string.fonts_element_desc)) {
                navigate(Screen.FontElementEditor(element))
            }
        }

        item { SettingHeader(stringResource(R.string.fonts_header_my_fonts)) }
        item {
            SettingItem(stringResource(R.string.fonts_manage), "${imported.size}", stringResource(R.string.fonts_manage_desc)) {
                navigate(Screen.FontManager)
            }
        }
        item { SettingItem(stringResource(R.string.fonts_reset_all)) { confirmReset = true } }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(R.string.fonts_reset_all_confirm),
            confirmLabel = stringResource(R.string.fonts_restore),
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
        title = element.label(),
        subtitle = stringResource(R.string.fonts_element_subtitle),
        preview = { FontsPreview(samples, config, container) },
    ) {
        item {
            SettingItem(stringResource(R.string.fonts_font), spec.font?.let(library::displayName) ?: stringResource(R.string.fonts_same_as_interface)) {
                navigate(Screen.FontPicker(element))
            }
        }
        item {
            val current = closest(ELEMENT_SCALES, spec.scale)
            SettingItem(stringResource(R.string.fonts_size), current.percent()) { edit { it.copy(scale = ELEMENT_SCALES.next(current)) } }
        }
        item { SettingItem(stringResource(R.string.fonts_weight), spec.weight.label()) { edit { it.copy(weight = FontWeightChoice.entries.next(it.weight)) } } }
        item {
            SettingItem(stringResource(R.string.fonts_italic), stringResource(if (spec.italic) R.string.common_yes else R.string.common_no)) {
                edit { it.copy(italic = !it.italic) }
            }
        }
        item {
            val current = TEXT_COLORS.firstOrNull { it.first == spec.color } ?: TEXT_COLORS.first()
            SettingItem(stringResource(R.string.fonts_color), stringResource(current.second)) { edit { it.copy(color = TEXT_COLORS.next(current).first) } }
        }
        item { SettingItem(stringResource(R.string.fonts_shadow), spec.shadow.label()) { edit { it.copy(shadow = TextShadow.entries.next(it.shadow)) } } }
        item {
            val current = closest(LETTER_SPACINGS, spec.letterSpacing)
            SettingItem(stringResource(R.string.fonts_letter_spacing), LETTER_SPACING_LABELS[current]?.let { stringResource(it) }) {
                edit { it.copy(letterSpacing = LETTER_SPACINGS.next(current)) }
            }
        }
        item {
            SettingItem(stringResource(R.string.fonts_uppercase), stringResource(if (spec.uppercase) R.string.common_yes else R.string.common_no)) {
                edit { it.copy(uppercase = !it.uppercase) }
            }
        }
        item { SettingItem(stringResource(R.string.fonts_reset_element)) { edit { TextStyleSpec() } } }
        if (element == TextElement.CLOCK) {
            item { SettingNote(stringResource(R.string.fonts_clock_note)) }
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
    val systemFonts = library.systemFonts
    val options = systemFonts + imported.orEmpty()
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
        title = if (element == null) stringResource(R.string.fonts_ui_font) else stringResource(R.string.fonts_picker_title_element, element.label()),
        subtitle = stringResource(R.string.fonts_picker_subtitle),
        focusKey = imported == null,
    ) {
        if (element != null) {
            item {
                SettingItem(
                    stringResource(R.string.fonts_same_as_interface),
                    if (current == null) stringResource(R.string.fonts_in_use) else null,
                    library.displayName(config.fonts.uiFont),
                ) { choose(null) }
            }
        }
        item { SettingHeader(stringResource(R.string.fonts_header_system)) }
        items(systemFonts, key = { it.id }) { font ->
            SettingItem(font.name, if (current == font.id) stringResource(R.string.fonts_in_use) else null, titleFont = families[font.id]) { choose(font.id) }
        }
        item { SettingHeader(stringResource(R.string.fonts_header_my_fonts)) }
        val list = imported
        when {
            list == null -> item { SettingNote(stringResource(R.string.fonts_loading)) }
            list.isEmpty() -> item { SettingNote(stringResource(R.string.fonts_none_imported_yet)) }
            else -> items(list, key = { it.id }) { font ->
                SettingItem(font.name, if (current == font.id) stringResource(R.string.fonts_in_use) else null, titleFont = families[font.id]) { choose(font.id) }
            }
        }
        item { SettingItem("＋  " + stringResource(R.string.fonts_import)) { navigate(Screen.FontImportPicker) } }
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
        title = stringResource(R.string.fonts_header_my_fonts),
        subtitle = stringResource(R.string.fonts_manager_subtitle),
        focusKey = imported?.size,
    ) {
        item {
            SettingItem("＋  " + stringResource(R.string.fonts_import), description = stringResource(R.string.fonts_import_desc)) {
                navigate(Screen.FontImportPicker)
            }
        }
        val list = imported
        when {
            list == null -> item { SettingNote(stringResource(R.string.fonts_loading)) }
            list.isEmpty() -> item { SettingNote(stringResource(R.string.fonts_none_imported_help)) }
            else -> items(list, key = { it.id }) { font ->
                SettingItem(font.name, "${(font.sizeBytes + 1023) / 1024} KB", titleFont = families[font.id]) { toDelete = font }
            }
        }
    }

    toDelete?.let { font ->
        ConfirmDialog(
            title = stringResource(R.string.fonts_delete_confirm, font.name),
            confirmLabel = stringResource(R.string.fonts_delete),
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
        Text(styles.categoryTitle.text(stringResource(R.string.category_favorites)), style = styles.categoryTitle.style)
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
