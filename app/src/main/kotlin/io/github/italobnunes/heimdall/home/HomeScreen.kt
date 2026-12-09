package io.github.italobnunes.heimdall.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.core.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * Tela inicial da Fase 0: relógio, lista simples de apps e atalho para as configurações.
 * Serve para validar instalação, foco pelo D-pad e abertura de apps nos aparelhos.
 */
@Composable
fun HomeScreen(
    loadApps: () -> List<AppEntry>,
    onAppClick: (AppEntry) -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    val apps by produceState<List<AppEntry>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadApps() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 48.dp, vertical = 27.dp),
    ) {
        TopBar()
        Spacer(Modifier.height(32.dp))

        Text("Heimdall UI", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(
            text = when (val list = apps) {
                null -> "Procurando apps…"
                else -> "Fase 0 · ${list.size} apps encontrados"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(32.dp))

        apps?.let { list -> AppRow(list, onAppClick) }

        Spacer(Modifier.height(32.dp))
        Button(onClick = onOpenSystemSettings) { Text("Configurações da TV") }
    }
}

@Composable
private fun TopBar() {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(1_000)
        }
    }
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.FULL) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(horizontalAlignment = Alignment.End) {
            Text(timeFormat.format(now), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(dateFormat.format(now), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppRow(apps: List<AppEntry>, onAppClick: (AppEntry) -> Unit) {
    val firstFocus = remember { FocusRequester() }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(apps, key = { it.key }) { app ->
            val isFirst = app == apps.first()
            Card(
                onClick = { onAppClick(app) },
                modifier = Modifier
                    .size(width = 196.dp, height = 110.dp)
                    .then(if (isFirst) Modifier.focusRequester(firstFocus) else Modifier),
            ) {
                Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    // Foco inicial no primeiro app, para o controle remoto funcionar de imediato.
    LaunchedEffect(apps.isNotEmpty()) {
        if (apps.isNotEmpty()) runCatching { firstFocus.requestFocus() }
    }
}
