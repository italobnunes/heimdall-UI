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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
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
import io.github.italobnunes.heimdall.core.model.CardShape
import io.github.italobnunes.heimdall.core.model.CardSize
import io.github.italobnunes.heimdall.core.model.CardStyle
import io.github.italobnunes.heimdall.core.model.LabelMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun CardStyle.cardSize(): DpSize = when (shape) {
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

private data class CardVisual(val image: ImageBitmap?, val isBanner: Boolean)

/** Card de um app: banner 16:9 (ou ícone com nome, se o app não tem banner) ou ícone quadrado. */
@Composable
fun AppCard(
    app: AppEntry,
    style: CardStyle,
    visuals: AppVisuals,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = style.cardSize()
    val shape = RoundedCornerShape(style.cornerRadius.dp)
    var focused by remember { mutableStateOf(false) }

    val visual by produceState(CardVisual(null, false), app.key, style.shape) {
        value = withContext(Dispatchers.IO) {
            val banner = if (style.shape == CardShape.BANNER) visuals.banner(app) else null
            if (banner != null) CardVisual(banner.asImageBitmap(), true)
            else CardVisual(visuals.icon(app)?.asImageBitmap(), false)
        }
    }

    Column(modifier.width(size.width), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .size(size)
                .onFocusChanged { focused = it.isFocused || it.hasFocus },
            shape = CardDefaults.shape(shape),
            scale = CardDefaults.scale(focusedScale = 1.1f),
            border = CardDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), shape = shape),
            ),
            colors = CardDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            val image = visual.image
            when {
                visual.isBanner && image != null -> Image(
                    bitmap = image,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                style.shape == CardShape.BANNER -> FallbackBanner(app, image, size.height)
                else -> Box(Modifier.fillMaxSize().padding(size.width * 0.14f), contentAlignment = Alignment.Center) {
                    image?.let { Image(it, contentDescription = app.label, modifier = Modifier.fillMaxSize()) }
                }
            }
        }

        if (style.labelMode != LabelMode.NEVER) {
            Spacer(Modifier.height(10.dp))
            val visible = style.labelMode == LabelMode.ALWAYS || focused
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    shadow = Shadow(Color.Black, blurRadius = 6f),
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().alpha(if (visible) 1f else 0f),
            )
        }
    }
}

/** App sem banner próprio em modo banner: ícone + nome sobre o fundo do card. */
@Composable
private fun FallbackBanner(app: AppEntry, icon: ImageBitmap?, height: Dp) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(height * 0.5f)) }
        Text(
            text = app.label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
