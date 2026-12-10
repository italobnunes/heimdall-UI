package io.github.italobnunes.heimdall.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.core.model.Category
import io.github.italobnunes.heimdall.core.model.CategoryType
import io.github.italobnunes.heimdall.ui.displayName

/** Largura do menu lateral fechado; o conteúdo da tela inicial começa depois dele. */
val RAIL_COLLAPSED_WIDTH = 64.dp
private val RAIL_EXPANDED_WIDTH = 260.dp

/** Ícone de cada categoria no menu lateral (símbolos de texto, sem pacote de ícones). */
fun Category.railIcon(): String = when {
    id == Category.FAVORITES_ID -> "★"
    else -> when (type) {
        CategoryType.CUSTOM -> "◆"
        CategoryType.RECENT -> "↺"
        CategoryType.MOST_USED -> "♥︎"
        CategoryType.TV_APPS -> "▣"
        CategoryType.ALL_APPS -> "▦"
        CategoryType.INPUTS -> "⇄"
        CategoryType.WATCH_NEXT -> "▶︎"
        CategoryType.SHORTCUTS -> "⚙︎"
        CategoryType.APP_TOOLS -> "⬇︎"
        CategoryType.SYSTEM -> "◎"
        CategoryType.ABOUT -> "ⓘ"
    }
}

/**
 * Menu lateral com as fileiras da tela inicial. Fechado, mostra só os ícones; com o foco, abre e mostra
 * os nomes. ▲ ▼ percorrem as categorias (a tela rola junto); ▶ ou OK entram na fileira escolhida.
 * Ao chegar pela esquerda, o foco cai na categoria da fileira onde o usuário estava.
 */
@Composable
fun CategoryRail(
    rows: List<HomeRow>,
    currentId: String?,
    onFocusRow: (HomeRow) -> Unit,
    onOpenRow: (HomeRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (rows.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val requesters = remember(rows.map { it.category.id }) { rows.associate { it.category.id to FocusRequester() } }
    val width by animateDpAsState(if (expanded) RAIL_EXPANDED_WIDTH else RAIL_COLLAPSED_WIDTH, label = "rail")
    val shade by animateFloatAsState(if (expanded) 1f else 0f, label = "railShade")

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(width)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Black.copy(alpha = 0.45f + 0.4f * shade), Color.Black.copy(alpha = 0.25f * shade)),
                ),
            )
            .onFocusChanged { expanded = it.hasFocus }
            .focusProperties {
                onEnter = {
                    val target = requesters[currentId] ?: requesters.values.first()
                    target.requestFocus()
                }
            }
            .focusGroup()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Spacer(Modifier.height(72.dp)) // abaixo do relógio e do botão de ajustes
        rows.forEach { row ->
            val id = row.category.id
            Surface(
                onClick = { onOpenRow(row) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .focusRequester(requesters.getValue(id))
                    .onFocusChanged { if (it.isFocused) onFocusRow(row) }
                    .onPreviewKeyEvent { event ->
                        // ▶ entra na fileira (em vez de procurar o card mais próximo na tela).
                        if (event.nativeKeyEvent.keyCode != android.view.KeyEvent.KEYCODE_DPAD_RIGHT) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) onOpenRow(row)
                        true
                    },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (id == currentId) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black,
                ),
            ) {
                Row(Modifier.fillMaxHeight().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        Text(row.category.railIcon(), fontSize = 20.sp, textAlign = TextAlign.Center)
                    }
                    if (expanded) {
                        Text(
                            row.category.displayName(),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
