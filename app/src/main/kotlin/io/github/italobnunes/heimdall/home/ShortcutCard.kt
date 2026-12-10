package io.github.italobnunes.heimdall.home

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardStyle
import io.github.italobnunes.heimdall.core.model.HomeShortcut
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.fonts.LocalElementStyles

val HomeShortcut.labelRes: Int
    @StringRes get() = when (this) {
        HomeShortcut.ALL_APPS -> R.string.shortcut_all_apps
        HomeShortcut.CATEGORIES -> R.string.shortcut_categories
        HomeShortcut.LAUNCHER_SETTINGS -> R.string.shortcut_launcher_settings
        HomeShortcut.ANDROID_SETTINGS -> R.string.shortcut_android_settings
        HomeShortcut.INSTALL_APK -> R.string.shortcut_install_apk
        HomeShortcut.ACCESSIBILITY -> R.string.shortcut_accessibility
        HomeShortcut.ABOUT_HEIMDALL -> R.string.shortcut_about_heimdall
        HomeShortcut.ABOUT_DEVICE -> R.string.shortcut_about_device
        HomeShortcut.WHATS_NEW -> R.string.about_whats_new
    }

/** Símbolo do atalho (texto, para não depender de pacotes de ícones). */
private val HomeShortcut.glyph: String
    get() = when (this) {
        HomeShortcut.ALL_APPS -> "▦"
        HomeShortcut.CATEGORIES -> "☰"
        HomeShortcut.LAUNCHER_SETTINGS -> "⚙"
        HomeShortcut.ANDROID_SETTINGS -> "⚒"
        HomeShortcut.INSTALL_APK -> "⬇"
        HomeShortcut.ACCESSIBILITY -> "◎"
        HomeShortcut.ABOUT_HEIMDALL -> "ⓘ"
        HomeShortcut.ABOUT_DEVICE -> "▭"
        HomeShortcut.WHATS_NEW -> "✦"
    }

/** Card de um atalho da fileira "Configuração", no mesmo formato e tamanho dos cards de app. */
@Composable
fun ShortcutCard(
    shortcut: HomeShortcut,
    style: CardStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = cardSize(style.shape, style.size)
    val shape = RoundedCornerShape(style.cornerRadius.dp)
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = style.opacity.coerceIn(0f, 1f))
    val name = stringResource(shortcut.labelRes)
    val label = LocalElementStyles.current.cardLabel
    var focused by remember { mutableStateOf(false) }
    val glyphStyle = TextStyle(color = Color.White, fontSize = (size.height.value * 0.38f).sp)

    Column(modifier.width(size.width), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            onClick = onClick,
            modifier = Modifier.size(size).onFocusChanged { focused = it.isFocused || it.hasFocus },
            shape = CardDefaults.shape(shape),
            scale = CardDefaults.scale(focusedScale = style.focusScale),
            border = if (style.focusBorder) {
                CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, primary), shape = shape))
            } else {
                CardDefaults.border(focusedBorder = Border.None)
            },
            colors = CardDefaults.colors(containerColor = container, focusedContainerColor = container),
        ) {
            if (style.shape == CardShape.BANNER) {
                // Banner: símbolo e nome dentro do card, como os apps sem banner.
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(shortcut.glyph, style = glyphStyle)
                    Text(
                        text = label.text(name),
                        style = label.style.copy(shadow = null),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(shortcut.glyph, style = glyphStyle)
                }
            }
        }

        if (style.labelMode != LabelMode.NEVER && style.shape == CardShape.ICON) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = label.text(name),
                style = label.style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().alpha(if (style.labelMode == LabelMode.ALWAYS || focused) 1f else 0f),
            )
        }
    }
}
