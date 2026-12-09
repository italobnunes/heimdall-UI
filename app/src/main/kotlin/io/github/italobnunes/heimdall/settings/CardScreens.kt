package io.github.italobnunes.heimdall.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.AppContainer
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.Screen
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.data.IconPacks
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.CardBackground
import io.github.italobnunes.heimdall.core.model.CardOverride
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.CardStyle
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.IconInBanner
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.core.model.PackIcon
import io.github.italobnunes.heimdall.home.AppCard
import io.github.italobnunes.heimdall.home.visibleApps
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.SettingHeader
import io.github.italobnunes.heimdall.ui.SettingItem
import io.github.italobnunes.heimdall.ui.SettingNote
import io.github.italobnunes.heimdall.ui.SettingsPage
import io.github.italobnunes.heimdall.ui.TextInputDialog
import io.github.italobnunes.heimdall.ui.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext
import java.text.Normalizer
import kotlin.math.abs

private val RADII = listOf(0, 6, 12, 20, 28)
private val SPACINGS = listOf(12, 16, 22, 28, 36)
private val OPACITIES = listOf(1f, 0.85f, 0.7f, 0.5f, 0.3f)
private val ZOOMS = listOf(1f, 1.05f, 1.1f, 1.15f, 1.2f)

private fun closestInt(steps: List<Int>, value: Int) = steps.minBy { abs(it - value) }
private fun closestFloat(steps: List<Float>, value: Float) = steps.minBy { abs(it - value) }
private fun Float.percent() = "${(this * 100).toInt()}%"

/** Pacotes de ícones instalados, lidos fora da main thread. */
@Composable
private fun rememberIconPacks(visuals: AppVisuals): State<List<IconPacks.Pack>> =
    produceState(emptyList()) { value = withContext(Dispatchers.IO) { visuals.packs.installed() } }

/** App com o nome personalizado aplicado (inclusive se estiver oculto). */
private fun findApp(config: LauncherConfig, apps: List<AppEntry>, key: String): AppEntry? =
    apps.find { it.key == key }?.let { app -> config.customLabels[key]?.let { app.copy(label = it) } ?: app }

// ---- Ajustes globais dos cards -----------------------------------------------

@Composable
fun CardSettingsScreen(config: LauncherConfig, apps: List<AppEntry>, container: AppContainer) {
    val cards = config.cards
    fun edit(transform: (CardStyle) -> CardStyle) = container.edit { update { it.copy(cards = transform(it.cards)) } }
    val packs by rememberIconPacks(container.visuals)
    var choosePack by remember { mutableStateOf(false) }
    val samples = remember(config, apps) { previewApps(config, apps) }

    SettingsPage(
        title = stringResource(R.string.visual_cards_title),
        subtitle = stringResource(R.string.visual_cards_subtitle),
        preview = { CardsPreview(samples, config, container.visuals) },
    ) {
        item { SettingHeader(stringResource(R.string.visual_cards_header_shape)) }
        item { SettingItem(stringResource(R.string.visual_cards_shape), cards.shape.label()) { edit { it.copy(shape = CardShape.entries.next(it.shape)) } } }
        item { SettingItem(stringResource(R.string.visual_cards_size), cards.size.label()) { edit { it.copy(size = CardSize.entries.next(it.size)) } } }
        item {
            val current = closestInt(RADII, cards.cornerRadius)
            SettingItem(stringResource(R.string.visual_cards_corner_radius), "${cards.cornerRadius} dp") { edit { it.copy(cornerRadius = RADII.next(current)) } }
        }
        item { SettingItem(stringResource(R.string.visual_cards_app_name), cards.labelMode.label()) { edit { it.copy(labelMode = LabelMode.entries.next(it.labelMode)) } } }

        item { SettingHeader(stringResource(R.string.visual_cards_header_icons)) }
        item {
            val notInstalled = stringResource(R.string.visual_cards_pack_not_installed)
            val packLabel = cards.iconPack?.let { pkg -> packs.find { it.packageName == pkg }?.label ?: notInstalled } ?: stringResource(R.string.common_none)
            SettingItem(
                stringResource(R.string.visual_cards_icon_pack),
                packLabel,
                if (packs.isEmpty()) stringResource(R.string.visual_cards_icon_pack_none_installed)
                else stringResource(R.string.visual_cards_icon_pack_desc),
            ) { choosePack = true }
        }
        item {
            SettingItem(stringResource(R.string.visual_cards_icon_in_banner), cards.iconInBanner.label(), stringResource(R.string.visual_cards_icon_in_banner_desc)) {
                edit { it.copy(iconInBanner = IconInBanner.entries.next(it.iconInBanner)) }
            }
        }
        item {
            SettingItem(stringResource(R.string.visual_cards_background), cards.background.label(), stringResource(R.string.visual_cards_background_desc)) {
                edit { it.copy(background = CardBackground.entries.next(it.background)) }
            }
        }

        item { SettingHeader(stringResource(R.string.visual_cards_header_spacing)) }
        item {
            val current = closestInt(SPACINGS, cards.spacing)
            SettingItem(stringResource(R.string.visual_cards_spacing), "${cards.spacing} dp") { edit { it.copy(spacing = SPACINGS.next(current)) } }
        }
        item {
            val current = closestFloat(OPACITIES, cards.opacity)
            SettingItem(stringResource(R.string.visual_cards_opacity), current.percent()) { edit { it.copy(opacity = OPACITIES.next(current)) } }
        }

        item { SettingHeader(stringResource(R.string.visual_cards_header_focus)) }
        item {
            val current = closestFloat(ZOOMS, cards.focusScale)
            SettingItem(stringResource(R.string.visual_cards_zoom), if (current == 1f) stringResource(R.string.visual_cards_no_zoom) else current.percent()) {
                edit { it.copy(focusScale = ZOOMS.next(current)) }
            }
        }
        item { SettingItem(stringResource(R.string.visual_cards_border), stringResource(if (cards.focusBorder) R.string.common_yes else R.string.common_no)) { edit { it.copy(focusBorder = !it.focusBorder) } } }
        item { SettingItem(stringResource(R.string.visual_cards_glow), stringResource(if (cards.focusGlow) R.string.common_yes else R.string.common_no)) { edit { it.copy(focusGlow = !it.focusGlow) } } }

        item { SettingNote(stringResource(R.string.visual_cards_customize_note)) }
    }

    if (choosePack) {
        OptionsDialog(
            title = stringResource(R.string.visual_cards_icon_pack),
            options = listOf(MenuOption(stringResource(R.string.visual_cards_icon_pack_original)) { edit { it.copy(iconPack = null) } }) +
                packs.map { pack -> MenuOption(pack.label) { edit { it.copy(iconPack = pack.packageName) } } },
            onDismiss = { choosePack = false },
        )
    }
}

/** Alguns apps (de preferência os favoritos) para a pré-visualização. */
internal fun previewApps(config: LauncherConfig, apps: List<AppEntry>): List<AppEntry> {
    val visible = visibleApps(config, apps)
    val favorites = config.categories.find { it.id == Category.FAVORITES_ID }?.appKeys.orEmpty()
        .mapNotNull { key -> visible.find { it.key == key } }
    return (favorites + visible).distinct().take(2)
}

@Composable
private fun CardsPreview(samples: List<AppEntry>, config: LauncherConfig, visuals: AppVisuals) {
    // Em coluna: a área à direita do painel é estreita para cards lado a lado.
    Column(verticalArrangement = Arrangement.spacedBy(config.cards.spacing.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        samples.forEachIndexed { i, app ->
            AppCard(
                app = app,
                style = config.cards,
                override = config.cardOverrides[app.key],
                visuals = visuals,
                onClick = {},
                onLongClick = {},
                forceFocused = i == 0,
                interactive = false,
            )
        }
    }
}

// ---- Personalização de um card ---------------------------------------------

@Composable
fun CardEditorScreen(
    appKey: String,
    config: LauncherConfig,
    apps: List<AppEntry>,
    container: AppContainer,
    navigate: (Screen) -> Unit,
) {
    val app = remember(config, apps, appKey) { findApp(config, apps, appKey) }
    if (app == null) {
        SettingsPage(stringResource(R.string.visual_card_editor_title)) { item { SettingNote(stringResource(R.string.visual_card_editor_not_installed)) } }
        return
    }
    val override = config.cardOverrides[appKey]
    val packs by rememberIconPacks(container.visuals)
    var choosePack by remember { mutableStateOf(false) }

    SettingsPage(
        title = stringResource(R.string.visual_card_editor_title),
        subtitle = app.label,
        preview = {
            AppCard(app, config.cards, override, container.visuals, {}, {}, forceFocused = true, interactive = false)
        },
    ) {
        item { SettingHeader(stringResource(R.string.visual_card_editor_header_image)) }
        item {
            SettingItem(
                stringResource(R.string.visual_card_editor_own_image),
                value = if (override?.imagePath != null) stringResource(R.string.visual_card_editor_in_use) else null,
                description = stringResource(R.string.visual_card_editor_own_image_desc),
                selected = override?.imagePath != null,
            ) { navigate(Screen.CardImagePicker(appKey)) }
        }
        item {
            SettingItem(
                stringResource(R.string.visual_card_editor_pack_icon),
                value = override?.packIcon?.drawable,
                description = if (packs.isEmpty()) stringResource(R.string.visual_card_editor_pack_icon_none) else stringResource(R.string.visual_card_editor_pack_icon_desc),
                selected = override?.packIcon != null,
            ) {
                when (packs.size) {
                    0 -> Unit
                    1 -> navigate(Screen.IconPicker(appKey, packs.first().packageName))
                    else -> choosePack = true
                }
            }
        }

        item { SettingHeader(stringResource(R.string.visual_cards_header_shape)) }
        item {
            val options = listOf(null, CardShape.BANNER, CardShape.ICON)
            SettingItem(
                stringResource(R.string.visual_card_editor_shape),
                override?.shape?.label() ?: stringResource(R.string.visual_card_editor_shape_same),
                stringResource(R.string.visual_card_editor_shape_desc),
            ) {
                val nextShape = options.next(override?.shape)
                container.edit { editCardOverride(appKey) { it.copy(shape = nextShape) } }
            }
        }

        if (override != null) {
            item { SettingHeader(stringResource(R.string.visual_card_editor_header_original)) }
            item {
                SettingItem(stringResource(R.string.visual_card_editor_restore), description = stringResource(R.string.visual_card_editor_restore_desc)) {
                    container.restoreCard(appKey)
                }
            }
        }
    }

    if (choosePack) {
        OptionsDialog(
            title = stringResource(R.string.visual_card_editor_choose_pack),
            options = packs.map { pack -> MenuOption(pack.label) { navigate(Screen.IconPicker(appKey, pack.packageName)) } },
            onDismiss = { choosePack = false },
        )
    }
}

/** Usa um ícone de pacote no card (a imagem própria, se houver, é apagada). */
fun AppContainer.setCardPackIcon(appKey: String, pack: String, drawable: String) {
    val previous = config.value?.cardOverrides?.get(appKey)?.imagePath
    edit { editCardOverride(appKey) { it.copy(imagePath = null, packIcon = PackIcon(pack, drawable)) } }
    previous?.let { media.deleteOwnFile(it) }
}

/** Usa uma imagem já copiada para a pasta do app (o ícone de pacote, se houver, deixa de valer). */
suspend fun AppContainer.setCardImage(appKey: String, path: String) {
    configRepository.editCardOverride(appKey) { it.copy(imagePath = path, packIcon = null) }
}

fun AppContainer.restoreCard(appKey: String) {
    val previous = config.value?.cardOverrides?.get(appKey)?.imagePath
    edit { editCardOverride(appKey) { CardOverride() } }
    previous?.let { media.deleteOwnFile(it) }
}

// ---- Seletor de ícones de um pacote ----------------------------------------

@Composable
fun IconPickerScreen(
    appKey: String,
    pack: String,
    config: LauncherConfig,
    apps: List<AppEntry>,
    container: AppContainer,
    onPicked: (String) -> Unit,
) {
    val app = remember(config, apps, appKey) { findApp(config, apps, appKey) }
    val visuals = container.visuals
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var focusedName by remember { mutableStateOf<String?>(null) }

    val icons by produceState<List<String>?>(null, pack, app) {
        value = withContext(Dispatchers.IO) { orderedIcons(visuals.packs, pack, app) }
    }
    val shown = remember(icons, query) {
        val all = icons.orEmpty()
        val q = normalize(query)
        if (q.isEmpty()) all else all.filter { normalize(it).contains(q) }
    }
    val first = remember { FocusRequester() }
    val searchButton = remember { FocusRequester() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xF20B1020))
            .padding(start = 48.dp, end = 48.dp, top = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.visual_icon_picker_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                val status = when {
                    icons == null -> stringResource(R.string.visual_icon_picker_loading)
                    shown.isEmpty() && query.isNotEmpty() -> stringResource(R.string.visual_icon_picker_no_match, query)
                    shown.isEmpty() -> stringResource(R.string.visual_icon_picker_unreadable)
                    else -> buildString {
                        val appLabel = app?.label ?: ""
                        if (query.isNotEmpty()) {
                            append(pluralStringResource(R.plurals.visual_icon_picker_count_query, shown.size, appLabel, shown.size, query))
                        } else {
                            append(pluralStringResource(R.plurals.visual_icon_picker_count, shown.size, appLabel, shown.size))
                        }
                        focusedName?.let { append(" · $it") }
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { searching = true }, modifier = Modifier.focusRequester(searchButton)) {
                Text(if (query.isEmpty()) stringResource(R.string.visual_icon_picker_search) else stringResource(R.string.visual_icon_picker_search_query, query))
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp, start = 8.dp, end = 8.dp),
        ) {
            itemsIndexed(shown, key = { _, name -> name }) { index, name ->
                IconTile(
                    pack = pack,
                    name = name,
                    visuals = visuals,
                    onClick = { onPicked(name) },
                    onFocused = { focusedName = name },
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                )
            }
        }
    }

    // Foco no primeiro ícone ao abrir e após cada busca; sem resultados, no botão Buscar.
    LaunchedEffect(icons != null, query) {
        if (icons == null) return@LaunchedEffect
        awaitFrame()
        runCatching { if (shown.isNotEmpty()) first.requestFocus() else searchButton.requestFocus() }
    }

    if (searching) {
        TextInputDialog(
            title = stringResource(R.string.visual_icon_picker_search_dialog),
            initial = query,
            onConfirm = { query = it.trim() },
            onDismiss = { searching = false },
        )
    }
}

@Composable
private fun IconTile(
    pack: String,
    name: String,
    visuals: AppVisuals,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<ImageBitmap?>(null, pack, name) {
        value = withContext(Dispatchers.IO) { visuals.packIcon(pack, name, TILE_PX)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(12.dp)
    Card(
        onClick = onClick,
        modifier = modifier.size(104.dp).onFocusChanged { if (it.isFocused) onFocused() },
        shape = CardDefaults.shape(shape),
        scale = CardDefaults.scale(focusedScale = 1.1f),
        border = CardDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), shape = shape),
        ),
        colors = CardDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
            bitmap?.let { Image(it, contentDescription = name, modifier = Modifier.fillMaxSize()) }
        }
    }
}

/** Ícones pequenos o bastante para a grade, sem pesar na memória. */
private const val TILE_PX = 128

/** Ícones do pacote, com os mais prováveis para este app primeiro. */
private fun orderedIcons(packs: IconPacks, pack: String, app: AppEntry?): List<String> {
    val all = packs.allIcons(pack)
    if (app == null) return all
    val tokens = (normalizeWords(app.label) + app.packageName.split('.').drop(1).map(::normalize))
        .filter { it.length >= 3 && it !in IGNORED_TOKENS }
        .distinct()
    val mapped = listOfNotNull(packs.drawableFor(pack, app))
    val similar = if (tokens.isEmpty()) emptyList() else all.filter { name ->
        val n = normalize(name)
        tokens.any { n.contains(it) }
    }
    return (mapped + similar + all).distinct()
}

/** Partes do nome do pacote que não ajudam a achar o ícone. */
private val IGNORED_TOKENS = setOf("com", "android", "google", "apps", "app", "tv", "atv", "leanback", "launcher", "mobile", "player")

private fun normalize(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]"), "")

private fun normalizeWords(text: String): List<String> =
    text.split(Regex("[^\\p{L}\\p{N}]+")).map(::normalize).filter { it.isNotEmpty() }
