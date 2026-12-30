package io.github.italobnunes.heimdall.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.R
import kotlinx.coroutines.android.awaitFrame

/** Uma opção de menu. */
data class MenuOption(val label: String, val onSelect: () -> Unit)

private val CONFIRM_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
)

/**
 * Ignora o OK até ele ser apertado de novo com o diálogo aberto. Sem isso, num diálogo aberto por clique longo,
 * soltar o botão acionaria o item que recebeu o foco.
 */
@Composable
fun Modifier.ignoreHeldConfirmKey(): Modifier {
    var pressedHere by remember { mutableStateOf(false) }
    return onPreviewKeyEvent { event ->
        if (event.nativeKeyEvent.keyCode !in CONFIRM_KEYS) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) pressedHere = true
        !pressedHere
    }
}

@Composable
private fun DialogPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .width(520.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(24.dp)
            .ignoreHeldConfirmKey(),
    ) { content() }
}

/** Lista de opções navegável pelo controle. Fecha sozinha ao escolher. */
@Composable
fun OptionsDialog(title: String, options: List<MenuOption>, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(options) { index, option ->
                    ListItem(
                        selected = false,
                        onClick = {
                            onDismiss()
                            option.onSelect()
                        },
                        headlineContent = { Text(option.label) },
                        modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** Pergunta de confirmação simples (Sim / Cancelar). */
@Composable
fun ConfirmDialog(title: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    OptionsDialog(
        title = title,
        options = listOf(MenuOption(confirmLabel, onConfirm), MenuOption(stringResource(R.string.common_cancel)) {}),
        onDismiss = onDismiss,
    )
}

/** Campo de texto para renomear/criar itens; abre o teclado da TV ao apertar OK. */
@Composable
fun TextInputDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val field = remember { FocusRequester() }
    val confirm = {
        if (text.isNotBlank()) {
            onDismiss()
            onConfirm(text)
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = confirm) { Text(stringResource(R.string.settings_save)) }
                Button(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { field.requestFocus() }
    }
}
