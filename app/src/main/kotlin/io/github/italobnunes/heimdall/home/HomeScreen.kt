package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableIntStateOf
import io.github.italobnunes.heimdall.core.model.CategoryLayout
import kotlin.math.max
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.core.model.ClockConfig
import io.github.italobnunes.heimdall.core.model.ClockFormat
import io.github.italobnunes.heimdall.core.model.LauncherConfig
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import androidx.compose.ui.res.stringResource
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.ui.MenuOption
import io.github.italobnunes.heimdall.ui.displayName
import io.github.italobnunes.heimdall.ui.OptionsDialog
import io.github.italobnunes.heimdall.ui.TextInputDialog
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ações que a tela inicial dispara (implementadas na Activity). */
interface HomeActions {
    fun launch(app: AppEntry)
    fun openSettings()
    fun openAppInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun hide(app: AppEntry)
    fun rename(app: AppEntry, label: String)
    fun addToCategory(categoryId: String, app: AppEntry)
    fun removeFromCategory(categoryId: String, app: AppEntry)
    fun moveInCategory(categoryId: String, app: AppEntry, delta: Int)
    fun nextWallpaperPhoto()
    fun customizeCard(app: AppEntry)
    /** Executa [action] direto, ou depois do PIN se o controle parental proteger os ajustes. */
    fun guardSettings(action: () -> Unit)
}

/** Teclas do controle que passam para a próxima foto do slideshow. */
private val NEXT_PHOTO_KEYS = setOf(
    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    android.view.KeyEvent.KEYCODE_MEDIA_NEXT,
    android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
)

private sealed interface MenuState {
    data class Main(val app: AppEntry, val category: Category) : MenuState
    data class AddTo(val app: AppEntry) : MenuState
    data class Rename(val app: AppEntry) : MenuState
}

/** Itens da lista vertical da tela inicial: título, fileira ou linha de grade. */
private sealed interface HomeItem {
    val key: String

    data class Title(val row: HomeRow, val rowIndex: Int) : HomeItem {
        override val key get() = "t:${row.category.id}"
    }

    data class Row(val row: HomeRow, val rowIndex: Int) : HomeItem {
        override val key get() = "r:${row.category.id}"
    }

    data class GridLine(val row: HomeRow, val rowIndex: Int, val line: Int, val apps: List<AppEntry>) : HomeItem {
        override val key get() = "g:${row.category.id}:$line"
    }
}

private fun homeItems(rows: List<HomeRow>, columns: Int): List<HomeItem> = buildList {
    rows.forEachIndexed { index, row ->
        add(HomeItem.Title(row, index))
        if (row.category.layout == CategoryLayout.GRID) {
            val lines = row.apps.chunked(columns)
            val limited = if (row.category.maxRows > 0) lines.take(row.category.maxRows) else lines
            limited.forEachIndexed { line, apps -> add(HomeItem.GridLine(row, index, line, apps)) }
        } else {
            add(HomeItem.Row(row, index))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    config: LauncherConfig,
    rows: List<HomeRow>,
    visuals: AppVisuals,
    homeTick: Int,
    actions: HomeActions,
) {
    val firstCard = remember { FocusRequester() }
    var menu by remember { mutableStateOf<MenuState?>(null) }
    val styles = LocalElementStyles.current
    val listState = rememberLazyListState()
    var startTitleIndex by remember { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.keyCode !in NEXT_PHOTO_KEYS) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) actions.nextWallpaperPhoto()
                true
            },
    ) {
        TopBar(config.clock, onOpenSettings = actions::openSettings)

        if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.home_searching_apps), color = Color.White)
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val spacing = config.cards.spacing.dp
            val cardWidth = cardSize(config.cards.shape, config.cards.size).width
            val columns = max(1, ((maxWidth - 96.dp + spacing) / (cardWidth + spacing)).toInt())
            val items = remember(rows, columns) { homeItems(rows, columns) }
            // Fileira inicial: a escolhida nos ajustes (se estiver visível) ou a primeira.
            val startRow = rows.indexOfFirst { it.category.id == config.startCategoryId }.coerceAtLeast(0)
            startTitleIndex = items.indexOfFirst { it is HomeItem.Title && it.rowIndex == startRow }.coerceAtLeast(0)

            @Composable
            fun Card(app: AppEntry, row: HomeRow, rowIndex: Int) {
                val isStart = rowIndex == startRow && app == row.apps.first()
                AppCard(
                    app = app,
                    style = config.cards,
                    override = config.cardOverrides[app.key],
                    visuals = visuals,
                    onClick = { actions.launch(app) },
                    onLongClick = { actions.guardSettings { menu = MenuState.Main(app, row.category) } },
                    modifier = if (isStart) Modifier.focusRequester(firstCard) else Modifier,
                )
            }

            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 48.dp)) {
                items(items, key = { it.key }) { item ->
                    when (item) {
                        is HomeItem.Title -> Text(
                            text = styles.categoryTitle.text(item.row.category.displayName()),
                            style = styles.categoryTitle.style,
                            modifier = Modifier.padding(start = 48.dp, top = 12.dp, bottom = 4.dp),
                        )
                        is HomeItem.Row -> LazyRow(
                            modifier = Modifier.focusRestorer(),
                            // Respiro vertical para o zoom e o brilho do card focado não serem cortados.
                            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            items(item.row.apps, key = { it.key }) { app -> Card(app, item.row, item.rowIndex) }
                        }
                        // Grade: cada linha é um item da lista, então só as linhas visíveis são desenhadas.
                        is HomeItem.GridLine -> Row(
                            modifier = Modifier.padding(horizontal = 48.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            item.apps.forEach { app -> Card(app, item.row, item.rowIndex) }
                        }
                    }
                }
            }
        }
    }

    // Foco na categoria inicial ao abrir e sempre que o botão Home for apertado.
    val hasRows = rows.isNotEmpty()
    LaunchedEffect(homeTick, hasRows) {
        if (hasRows) {
            listState.scrollToItem(startTitleIndex)
            awaitFrame()
            runCatching { firstCard.requestFocus() }
        }
    }

    when (val m = menu) {
        null -> Unit
        is MenuState.Main -> OptionsDialog(
            title = m.app.label,
            options = buildList {
                val custom = m.category.type == CategoryType.CUSTOM
                if (custom) {
                    add(MenuOption(stringResource(R.string.home_move_left)) { actions.moveInCategory(m.category.id, m.app, -1) })
                    add(MenuOption(stringResource(R.string.home_move_right)) { actions.moveInCategory(m.category.id, m.app, +1) })
                }
                add(MenuOption(stringResource(R.string.home_add_to_category)) { menu = MenuState.AddTo(m.app) })
                if (custom) {
                    add(MenuOption(stringResource(R.string.home_remove_from_category, m.category.displayName())) {
                        actions.removeFromCategory(m.category.id, m.app)
                    })
                }
                add(MenuOption(stringResource(R.string.home_customize_card)) { actions.customizeCard(m.app) })
                add(MenuOption(stringResource(R.string.home_rename)) { menu = MenuState.Rename(m.app) })
                if (m.app.isInput) {
                    add(MenuOption(stringResource(R.string.home_hide_input)) { actions.hide(m.app) })
                } else {
                    add(MenuOption(stringResource(R.string.home_hide_app)) { actions.hide(m.app) })
                    add(MenuOption(stringResource(R.string.home_app_info)) { actions.openAppInfo(m.app) })
                    add(MenuOption(stringResource(R.string.home_uninstall)) { actions.uninstall(m.app) })
                }
            },
            onDismiss = { if (menu === m) menu = null },
        )
        is MenuState.AddTo -> {
            val targets = config.categories.filter { it.type == CategoryType.CUSTOM && m.app.key !in it.appKeys }
            OptionsDialog(
                title = stringResource(R.string.home_add_to_title, m.app.label),
                options = if (targets.isEmpty()) {
                    listOf(MenuOption(stringResource(R.string.home_no_categories)) {})
                } else {
                    targets.map { cat -> MenuOption(cat.displayName()) { actions.addToCategory(cat.id, m.app) } }
                },
                onDismiss = { if (menu === m) menu = null },
            )
        }
        is MenuState.Rename -> TextInputDialog(
            title = stringResource(R.string.home_rename_title),
            initial = m.app.label,
            onConfirm = { actions.rename(m.app, it) },
            onDismiss = { if (menu === m) menu = null },
        )
    }
}

@Composable
private fun TopBar(clock: ClockConfig, onOpenSettings: () -> Unit) {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(1_000)
        }
    }
    val timeFormat = remember(clock.format) {
        when (clock.format) {
            ClockFormat.SYSTEM -> DateFormat.getTimeInstance(DateFormat.SHORT)
            ClockFormat.H24 -> SimpleDateFormat("HH:mm")
            ClockFormat.H12 -> SimpleDateFormat("h:mm a")
        }
    }
    val dateFormat = remember {
        val locale = Locale.getDefault()
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 48.dp, end = 48.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = onOpenSettings) { Text("⚙  " + stringResource(R.string.home_settings_button)) }
        Spacer(Modifier.weight(1f))
        val styles = LocalElementStyles.current
        Column(horizontalAlignment = Alignment.End) {
            Text(styles.clock.text(timeFormat.format(now)), style = styles.clock.style)
            if (clock.showDate) {
                Text(
                    styles.date.text(dateFormat.format(now).replaceFirstChar { it.uppercase() }),
                    style = styles.date.style,
                )
            }
        }
        Spacer(Modifier.width(0.dp))
    }
    Spacer(Modifier.height(4.dp))
}
