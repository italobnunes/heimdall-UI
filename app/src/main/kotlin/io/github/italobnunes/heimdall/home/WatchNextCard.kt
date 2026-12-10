package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.github.italobnunes.heimdall.core.data.AppVisuals
import io.github.italobnunes.heimdall.core.model.AppEntry
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.CardStyle
import io.github.italobnunes.heimdall.core.model.WatchNextProgram
import io.github.italobnunes.heimdall.fonts.LocalElementStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tamanho do card do "Ver a seguir" (16:9, maior que o banner dos apps para a miniatura ser legível). */
fun watchNextCardSize(size: CardSize): DpSize = when (size) {
    CardSize.SMALL -> DpSize(192.dp, 108.dp)
    CardSize.MEDIUM -> DpSize(240.dp, 135.dp)
    CardSize.LARGE -> DpSize(288.dp, 162.dp)
}

/**
 * Card de um item do "Ver a seguir": miniatura, barra de progresso, selo com o ícone do app
 * e, embaixo, o título e o nome do app.
 */
@Composable
fun WatchNextCard(
    program: WatchNextProgram,
    /** App que publicou o item (null se estiver oculto ou não for encontrado). */
    app: AppEntry?,
    style: CardStyle,
    visuals: AppVisuals,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = watchNextCardSize(style.size)
    val shape = RoundedCornerShape(style.cornerRadius.dp)
    val primary = MaterialTheme.colorScheme.primary
    val icon by produceState<ImageBitmap?>(null, app?.key) {
        value = app?.let { withContext(Dispatchers.IO) { visuals.icon(it)?.asImageBitmap() } }
    }
    val label = LocalElementStyles.current.cardLabel

    Column(modifier.width(size.width)) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier.size(size),
            shape = CardDefaults.shape(shape),
            scale = CardDefaults.scale(focusedScale = style.focusScale),
            border = if (style.focusBorder) {
                CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, primary), shape = shape))
            } else {
                CardDefaults.border(focusedBorder = Border.None)
            },
            colors = CardDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (program.imageUri != null) {
                    AsyncImage(
                        model = program.imageUri,
                        contentDescription = program.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // Sem miniatura: o título sobre o fundo do card.
                    Text(
                        program.title,
                        style = label.style.copy(shadow = null),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    )
                }
                // Selo do app no canto, para saber de onde vem o conteúdo.
                icon?.let {
                    Box(
                        Modifier
                            .padding(8.dp)
                            .size(30.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(3.dp),
                    ) {
                        Image(it, contentDescription = app?.label, modifier = Modifier.fillMaxSize())
                    }
                }
                program.progress?.let { progress ->
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceAtLeast(0.03f))
                                .background(primary, RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = label.text(program.title),
            style = label.style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val detail = listOfNotNull(app?.label, program.subtitle).joinToString(" · ")
        if (detail.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = detail,
                    style = label.style.copy(fontSize = label.style.fontSize * 0.8f, color = label.style.color.copy(alpha = 0.75f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
