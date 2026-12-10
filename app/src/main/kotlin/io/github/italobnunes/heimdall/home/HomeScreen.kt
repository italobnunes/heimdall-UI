package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberUpdatedState
import io.github.italobnunes.heimdall.core.model.CategorySort
import io.github.italobnunes.heimdall.core.model.HomeShortcut
import io.github.italobnunes.heimdall.core.model.WatchNextProgram
import io.github.italobnunes.heimdall.core.model.manualOrder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
    /** Configurações de Wi-Fi/rede do Android (botão da barra superior). */
    fun openWifiSettings()
    fun openAppInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun hide(app: AppEntry)
    fun rename(app: AppEntry, label: String)
    fun addToCategory(categoryId: String, app: AppEntry)
    fun removeFromCategory(categoryId: String, app: AppEntry)
    /** Move [app] entre os apps visíveis da fileira ([visible] = chaves na ordem da tela). */
    fun moveInCategory(categoryId: String, app: AppEntry, delta: Int, visible: List<String>)
    fun setFavorite(app: AppEntry, favorite: Boolean)
    /** Abre um item do "Ver a seguir" direto no app que o publicou. */
    fun openProgram(program: WatchNextProgram, app: AppEntry?)
    /** Pede a permissão de ler o "Ver a seguir" dos outros apps. */
    fun requestWatchNextPermission()
    /** Atalho da fileira "Configuração". */
    fun openShortcut(shortcut: HomeShortcut)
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
    data class Program(val program: WatchNextProgram, val app: AppEntry?) : MenuState
}

/** Card sendo movido com as setas do controle (modo "Mover"). */
private data class MoveState(val categoryId: String, val appKey: String)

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
        if (row.category.layout == CategoryLayout.GRID && !row.isWatchNext && !row.isShortcuts) {
            val lines = row.apps.chunked(columns)
            val limited = if (row.category.maxRows > 0) lines.take(row.category.maxRows) else lines
            limited.forEachIndexed { line, apps -> add(HomeItem.GridLine(row, index, line, apps)) }
        } else {
            add(HomeItem.Row(row, index))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    config: LauncherConfig,
    rows: List<HomeRow>,
    visuals: AppVisuals,
    /** Apps visíveis, para identificar o app de cada item do "Ver a seguir". */
    apps: List<AppEntry>,
    homeTick: Int,
    actions: HomeActions,
) {
    val firstCard = remember { FocusRequester() }
    var menu by remember { mutableStateOf<MenuState?>(null) }
    var moving by remember { mutableStateOf<MoveState?>(null) }
    val styles = LocalElementStyles.current
    val listState = rememberLazyListState()
    var startTitleIndex by remember { mutableIntStateOf(0) }
    val appsByPackage = remember(apps) { apps.filter { !it.isInput }.associateBy { it.packageName } }
    val currentRows by rememberUpdatedState(rows)
    // Menu lateral: primeiro card de cada fileira (para entrar nela pelo menu), fileira atual e posição de cada título.
    val rowFirst = remember { mutableMapOf<String, FocusRequester>() }
    fun firstOf(row: HomeRow) = Modifier.focusRequester(rowFirst.getOrPut(row.category.id) { FocusRequester() })
    var currentCategory by remember { mutableStateOf<String?>(null) }
    var titleIndices by remember { mutableStateOf(emptyMap<String, Int>()) }
    val scope = rememberCoroutineScope()
    fun trackRow(row: HomeRow) = Modifier.onFocusChanged { if (it.hasFocus) currentCategory = row.category.id }

    // O card sumiu da fileira (ocultado, desinstalado, ordenação mudou): sai do modo Mover.
    LaunchedEffect(rows) {
        val m = moving ?: return@LaunchedEffect
        if (rows.none { r -> r.category.id == m.categoryId && r.apps.any { it.key == m.appKey } }) moving = null
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = RAIL_COLLAPSED_WIDTH)
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val m = moving
                if (m != null) {
                    // Modo Mover: ◀ ▶ movem o card; OK ou Voltar concluem; as outras teclas ficam paradas.
                    val row = currentRows.firstOrNull { it.category.id == m.categoryId }
                    val app = row?.apps?.firstOrNull { it.key == m.appKey }
                    if (row == null || app == null) {
                        moving = null
                        return@onPreviewKeyEvent false
                    }
                    when (code) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (event.type == KeyEventType.KeyDown) {
                                val delta = if (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT) -1 else +1
                                actions.moveInCategory(m.categoryId, app, delta, row.apps.map { it.key })
                            }
                        }
                        in FINISH_MOVE_KEYS -> if (event.type == KeyEventType.KeyUp) moving = null
                    }
                    return@onPreviewKeyEvent true
                }
                if (code !in NEXT_PHOTO_KEYS) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) actions.nextWallpaperPhoto()
                true
            },
    ) {
        TopBar(config.clock, onOpenWifi = actions::openWifiSettings, onOpenSettings = actions::openSettings)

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
            titleIndices = items.withIndex()
                .mapNotNull { (i, item) -> (item as? HomeItem.Title)?.let { it.row.category.id to i } }
                .toMap()

            @Composable
            fun Card(app: AppEntry, row: HomeRow, rowIndex: Int) {
                val isStart = rowIndex == startRow && app == row.apps.first()
                val isMoving = moving?.let { it.categoryId == row.category.id && it.appKey == app.key } == true
                val moveFocus = remember { FocusRequester() }
                val bringIntoView = remember { BringIntoViewRequester() }
                if (isMoving) {
                    // A cada passo o card muda de lugar: mantém o foco nele e a fileira rolando junto
                    // (na grade, ele pode passar para outra linha).
                    val position = row.apps.indexOf(app)
                    LaunchedEffect(position) {
                        awaitFrame()
                        runCatching { moveFocus.requestFocus() }
                        bringIntoView.bringIntoView()
                    }
                }
                Box {
                    AppCard(
                        app = app,
                        style = config.cards,
                        override = config.cardOverrides[app.key],
                        visuals = visuals,
                        onClick = { actions.launch(app) },
                        onLongClick = { actions.guardSettings { menu = MenuState.Main(app, row.category) } },
                        modifier = Modifier
                            .bringIntoViewRequester(bringIntoView)
                            .focusRequester(moveFocus)
                            .then(if (isStart) Modifier.focusRequester(firstCard) else Modifier)
                            .then(if (app == row.apps.first()) firstOf(row) else Modifier),
                        forceFocused = isMoving,
                    )
                    if (isMoving) MoveArrows(cardSize(config.cardOverrides[app.key]?.shape ?: config.cards.shape, config.cards.size).height)
                }
            }

            @Composable
            fun ProgramCard(program: WatchNextProgram, row: HomeRow, rowIndex: Int) {
                val isStart = rowIndex == startRow && program == row.programs.first()
                val app = appsByPackage[program.packageName]
                WatchNextCard(
                    program = program,
                    app = app,
                    style = config.cards,
                    visuals = visuals,
                    onClick = { actions.openProgram(program, app) },
                    onLongClick = { menu = MenuState.Program(program, app) },
                    modifier = (if (isStart) Modifier.focusRequester(firstCard) else Modifier)
                        .then(if (program == row.programs.first()) firstOf(row) else Modifier),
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
                        is HomeItem.Row -> if (item.row.needsPermission) {
                            WatchNextPermissionHint(
                                onGrant = actions::requestWatchNextPermission,
                                modifier = (if (item.rowIndex == startRow) Modifier.focusRequester(firstCard) else Modifier)
                                    .then(firstOf(item.row))
                                    .then(trackRow(item.row)),
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier.focusRestorer().then(trackRow(item.row)),
                                // Respiro vertical para o zoom e o brilho do card focado não serem cortados.
                                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(spacing),
                            ) {
                                if (item.row.isWatchNext) {
                                    items(item.row.programs, key = { it.id }) { p -> ProgramCard(p, item.row, item.rowIndex) }
                                } else if (item.row.isShortcuts) {
                                    items(item.row.shortcuts, key = { it.name }) { s ->
                                        val isStart = item.rowIndex == startRow && s == item.row.shortcuts.first()
                                        ShortcutCard(
                                            shortcut = s,
                                            style = config.cards,
                                            onClick = { actions.openShortcut(s) },
                                            modifier = (if (isStart) Modifier.focusRequester(firstCard) else Modifier)
                                                .then(if (s == item.row.shortcuts.first()) firstOf(item.row) else Modifier),
                                        )
                                    }
                                } else {
                                    items(item.row.apps, key = { it.key }) { app -> Card(app, item.row, item.rowIndex) }
                                }
                            }
                        }
                        // Grade: cada linha é um item da lista, então só as linhas visíveis são desenhadas.
                        is HomeItem.GridLine -> Row(
                            modifier = Modifier.padding(horizontal = 48.dp, vertical = 12.dp).then(trackRow(item.row)),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            item.apps.forEach { app -> key(app.key) { Card(app, item.row, item.rowIndex) } }
                        }
                    }
                }
            }
        }
    }

        CategoryRail(
            rows = rows,
            currentId = currentCategory,
            onFocusRow = { row ->
                currentCategory = row.category.id
                titleIndices[row.category.id]?.let { scope.launch { listState.animateScrollToItem(it) } }
            },
            onOpenRow = { row ->
                scope.launch {
                    titleIndices[row.category.id]?.let { listState.scrollToItem(it) }
                    awaitFrame()
                    runCatching { rowFirst[row.category.id]?.requestFocus() }
                }
            },
            modifier = Modifier.align(Alignment.CenterStart),
        )

        if (moving != null) MoveHintBar(Modifier.align(Alignment.BottomCenter))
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
                val isFavoritesRow = m.category.id == Category.FAVORITES_ID
                val favorites = config.categories.firstOrNull { it.id == Category.FAVORITES_ID }
                val rowSize = rows.firstOrNull { it.category.id == m.category.id }?.apps?.size ?: 0
                if (m.category.type.manualOrder && m.category.sort == CategorySort.DEFAULT && rowSize > 1) {
                    add(MenuOption(stringResource(R.string.home_move)) { moving = MoveState(m.category.id, m.app.key) })
                }
                if (favorites != null) {
                    if (m.app.key in favorites.appKeys) {
                        add(MenuOption(stringResource(R.string.home_remove_favorite)) { actions.setFavorite(m.app, false) })
                    } else {
                        add(MenuOption(stringResource(R.string.home_add_favorite)) { actions.setFavorite(m.app, true) })
                    }
                }
                add(MenuOption(stringResource(R.string.home_add_to_category)) { menu = MenuState.AddTo(m.app) })
                if (custom && !isFavoritesRow) {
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
        is MenuState.Program -> OptionsDialog(
            title = m.program.title,
            options = buildList {
                add(MenuOption(stringResource(R.string.home_watch_next_play)) { actions.openProgram(m.program, m.app) })
                if (m.app != null) {
                    add(MenuOption(stringResource(R.string.home_watch_next_open_app, m.app.label)) { actions.launch(m.app) })
                    add(MenuOption(stringResource(R.string.home_app_info)) { actions.openAppInfo(m.app) })
                }
            },
            onDismiss = { if (menu === m) menu = null },
        )
        is MenuState.Rename -> TextInputDialog(
            title = stringResource(R.string.home_rename_title),
            initial = m.app.label,
            onConfirm = { actions.rename(m.app, it) },
            onDismiss = { if (menu === m) menu = null },
        )
    }
}

/** Teclas que concluem o modo Mover. */
private val FINISH_MOVE_KEYS = setOf(
    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
    android.view.KeyEvent.KEYCODE_ENTER,
    android.view.KeyEvent.KEYCODE_NUMPAD_ENTER,
    android.view.KeyEvent.KEYCODE_BACK,
    android.view.KeyEvent.KEYCODE_ESCAPE,
)

/** Setas dos dois lados do card que está sendo movido. */
@Composable
private fun BoxScope.MoveArrows(cardHeight: androidx.compose.ui.unit.Dp) {
    val arrow = MaterialTheme.typography.titleLarge.copy(color = Color.White)
    Row(
        Modifier.matchParentSize(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("◀", style = arrow, modifier = Modifier.offset(x = (-26).dp, y = cardHeight / 2 - 14.dp))
        Text("▶", style = arrow, modifier = Modifier.offset(x = 26.dp, y = cardHeight / 2 - 14.dp))
    }
}

/** Barra de instruções do modo Mover. */
@Composable
private fun MoveHintBar(modifier: Modifier) {
    Text(
        stringResource(R.string.home_move_hint),
        style = MaterialTheme.typography.titleMedium,
        color = Color.White,
        modifier = modifier
            .padding(bottom = 24.dp)
            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

/** "Ver a seguir" sem permissão: explica e oferece o pedido de permissão. */
@Composable
private fun WatchNextPermissionHint(onGrant: () -> Unit, modifier: Modifier) {
    Column(Modifier.padding(horizontal = 48.dp, vertical = 12.dp)) {
        Text(
            stringResource(R.string.home_watch_next_permission_text),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = onGrant, modifier = modifier) { Text(stringResource(R.string.home_watch_next_permission_button)) }
    }
}

@Composable
private fun TopBar(clock: ClockConfig, onOpenWifi: () -> Unit, onOpenSettings: () -> Unit) {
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
        Spacer(Modifier.weight(1f))
        // À esquerda do relógio: Wi-Fi, ajustes do Heimdall e bateria do controle remoto.
        StatusIcons(
            wifiLabel = stringResource(R.string.home_wifi_button),
            settingsLabel = stringResource(R.string.home_settings_button),
            remoteLabel = stringResource(R.string.home_remote_battery),
            onOpenWifi = onOpenWifi,
            onOpenSettings = onOpenSettings,
        )
        Spacer(Modifier.width(28.dp))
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
