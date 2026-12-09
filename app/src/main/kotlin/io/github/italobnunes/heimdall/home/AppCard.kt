package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.CardBackground
import io.github.italobnunes.heimdall.core.model.CardOverride
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.CardStyle
import io.github.italobnunes.heimdall.core.model.IconInBanner
import io.github.italobnunes.heimdall.core.model.LabelMode
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun cardSize(shape: CardShape, size: CardSize): DpSize = when (shape) {
    CardShape.BANNER -> when (size) {
        CardSize.SMALL -> DpSize(128.dp, 72.dp)
        CardSize.MEDIUM -> DpSize(160.dp, 90.dp)
        CardSize.LARGE -> DpSize(208.dp, 117.dp)
    }
    CardShape.ICON -> when (size) {
        CardSize.SMALL -> DpSize(72.dp, 72.dp)
        CardSize.MEDIUM -> DpSize(92.dp, 92.dp)
        CardSize.LARGE -> DpSize(120.dp, 120.dp)
    }
}

/** Imagem já convertida para o Compose, com as informações de como desenhá-la. */
private class CardVisual(val image: ImageBitmap?, val fills: Boolean, val averageColor: Int)

/** Card de um app, com o estilo global e a personalização deste app (se houver). */
@Composable
fun AppCard(
    app: AppEntry,
    style: CardStyle,
    override: CardOverride?,
    visuals: AppVisuals,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Pré-visualização: desenha o card como se estivesse focado. */
    forceFocused: Boolean = false,
    /** false na pré-visualização: o card não recebe foco. */
    interactive: Boolean = true,
) {
    val shapeKind = override?.shape ?: style.shape
    val size = cardSize(shapeKind, style.size)
    val shape = RoundedCornerShape(style.cornerRadius.dp)
    var focused by remember { mutableStateOf(false) }

    val visual by produceState<CardVisual?>(null, app.key, shapeKind, style.iconPack, override) {
        value = withContext(Dispatchers.IO) {
            val art = visuals.cardArt(app, shapeKind, style.iconPack, override)
            CardVisual(art.bitmap?.asImageBitmap(), art.fills, art.averageColor)
        }
    }

    val surface = MaterialTheme.colorScheme.surfaceVariant
    val average = visual?.averageColor ?: 0
    val base = if (style.background == CardBackground.DYNAMIC && average != 0) {
        lerp(Color(average), Color.Black, 0.35f)
    } else {
        surface
    }
    val container = base.copy(alpha = style.opacity.coerceIn(0f, 1f))
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier.width(size.width), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .then(
                    if (style.focusGlow && (focused || forceFocused)) {
                        Modifier.drawBehind { drawGlow(primary, style.cornerRadius.dp.toPx(), style.focusScale) }
                    } else {
                        Modifier
                    },
                )
                .size(size)
                .focusProperties { canFocus = interactive }
                .onFocusChanged { focused = it.isFocused || it.hasFocus },
            shape = CardDefaults.shape(shape),
            scale = if (forceFocused) {
                CardDefaults.scale(scale = style.focusScale)
            } else {
                CardDefaults.scale(focusedScale = style.focusScale)
            },
            border = if (style.focusBorder) {
                val border = Border(BorderStroke(3.dp, primary), shape = shape)
                if (forceFocused) CardDefaults.border(border = border) else CardDefaults.border(focusedBorder = border)
            } else {
                CardDefaults.border(focusedBorder = Border.None)
            },
            colors = CardDefaults.colors(containerColor = container, focusedContainerColor = container),
        ) {
            val v = visual
            val image = v?.image
            when {
                image == null -> Unit
                v.fills -> CoverImage(image, app.label)
                shapeKind == CardShape.BANNER -> when (style.iconInBanner) {
                    IconInBanner.ICON_AND_NAME -> IconAndName(app, image, size.height)
                    IconInBanner.CENTER -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(image, contentDescription = app.label, modifier = Modifier.size(size.height * 0.66f))
                    }
                    IconInBanner.FILL -> CoverImage(image, app.label)
                }
                else -> Box(Modifier.fillMaxSize().padding(size.width * 0.14f), contentAlignment = Alignment.Center) {
                    Image(image, contentDescription = app.label, modifier = Modifier.fillMaxSize())
                }
            }
        }

        if (style.labelMode != LabelMode.NEVER) {
            Spacer(Modifier.height(10.dp))
            val visible = style.labelMode == LabelMode.ALWAYS || focused || forceFocused
            val label = LocalElementStyles.current.cardLabel
            Text(
                text = label.text(app.label),
                style = label.style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().alpha(if (visible) 1f else 0f),
            )
        }
    }
}

/**
 * Brilho em volta do card focado: camadas de cor cada vez mais transparentes.
 * Desenhado à mão (sem sombras do sistema) para funcionar igual no Android 9.
 * O card é ampliado pelo zoom do foco, então o brilho começa na borda já ampliada.
 */
private fun DrawScope.drawGlow(color: Color, cornerPx: Float, scale: Float) {
    val growX = size.width * (scale - 1f) / 2f
    val growY = size.height * (scale - 1f) / 2f
    // 6 camadas de 2 dp: cabe no respiro vertical da fileira (ver HomeScreen).
    val layers = 6
    val step = 2.dp.toPx()
    for (i in 0 until layers) {
        val spread = (i + 1) * step
        drawRoundRect(
            color = color.copy(alpha = 0.2f * (1f - i / layers.toFloat())),
            topLeft = Offset(-growX - spread, -growY - spread),
            size = Size(size.width + 2 * (growX + spread), size.height + 2 * (growY + spread)),
            cornerRadius = CornerRadius(cornerPx * scale + spread),
        )
    }
}

@Composable
private fun CoverImage(image: ImageBitmap, label: String) {
    Image(
        bitmap = image,
        contentDescription = label,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

/** Ícone + nome sobre o fundo do card (app sem banner num card 16:9). */
@Composable
private fun IconAndName(app: AppEntry, icon: ImageBitmap, height: Dp) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(icon, contentDescription = null, modifier = Modifier.size(height * 0.5f))
        // Mesma fonte dos nomes dos apps, sem sombra (fica sobre o fundo do card).
        val label = LocalElementStyles.current.cardLabel
        Text(
            text = label.text(app.label),
            style = label.style.copy(shadow = null),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
