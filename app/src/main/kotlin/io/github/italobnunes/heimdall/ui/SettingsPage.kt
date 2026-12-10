package io.github.italobnunes.heimdall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.foundation.Image
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext

/**
 * Página de configurações: painel escuro à esquerda sobre o wallpaper,
 * que fica visível à direita como pré-visualização.
 */
@Composable
fun SettingsPage(
    title: String,
    subtitle: String? = null,
    /** Quando muda (ex.: nova pasta aberta), o foco volta ao primeiro item da lista. */
    focusKey: Any? = Unit,
    /** Pré-visualização opcional, desenhada à direita do painel, sobre o wallpaper. */
    preview: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val list = remember { FocusRequester() }
    Box(Modifier.fillMaxSize()) {
        if (preview != null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(start = 620.dp),
                contentAlignment = Alignment.Center,
            ) { preview() }
        }
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(620.dp)
                .background(Color(0xE60B1020))
                .padding(start = 48.dp, end = 32.dp, top = 32.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))
            LazyColumn(
                modifier = Modifier.focusRequester(list),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp),
                content = content,
            )
        }
    }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(focusKey) {
        // Se um diálogo (ex.: PIN) ainda estiver fechando, espera a janela voltar a ter o foco;
        // pedir o foco antes disso deixa o item focado sem o destaque visível.
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        awaitFrame()
        runCatching { list.requestFocus() }
    }
}

/** Item de configuração: título, descrição opcional e valor atual à direita. */
@Composable
fun SettingItem(
    title: String,
    value: String? = null,
    description: String? = null,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    /** Desenha o título nesta fonte (lista de fontes). */
    titleFont: FontFamily? = null,
    onClick: () -> Unit,
) {
    ListItem(
        selected = selected,
        onClick = onClick,
        headlineContent = { Text(title, fontFamily = titleFont) },
        supportingContent = description?.let { { Text(it) } },
        trailingContent = value?.let { { Text(it, style = MaterialTheme.typography.labelLarge) } },
        leadingContent = leading?.let { content -> { content() } },
    )
}

/** Título de seção dentro de uma página de configurações. */
@Composable
fun SettingHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 2.dp),
    )
}

/** Texto informativo (não focável) dentro de uma página de configurações. */
@Composable
fun SettingNote(text: String, monospace: Boolean = false) {
    Text(
        text = text,
        style = if (monospace) {
            MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        } else {
            MaterialTheme.typography.bodyMedium
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Ícone pequeno do app, carregado fora da main thread. */
@Composable
fun AppIcon(app: AppEntry, visuals: AppVisuals, size: Dp = 40.dp) {
    val bitmap by produceState<ImageBitmap?>(null, app.key) {
        value = withContext(Dispatchers.IO) { visuals.icon(app)?.asImageBitmap() }
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, contentDescription = null, modifier = Modifier.size(size)) }
    }
}
