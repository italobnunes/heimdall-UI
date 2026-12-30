package io.github.italobnunes.heimdall.parental

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.italobnunes.heimdall.R
import io.github.italobnunes.heimdall.ui.ignoreHeldConfirmKey
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/** Tentativas erradas valem para o processo todo: fechar e reabrir o diálogo não zera a contagem. */
private object PinAttempts {
    private const val MAX_FAILURES = 5
    private const val LOCK_MS = 30_000L
    private var failures = 0
    private var lockedUntil = 0L

    fun remainingLockMs(): Long = (lockedUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0)

    fun failed() {
        failures++
        if (failures >= MAX_FAILURES) {
            failures = 0
            lockedUntil = SystemClock.elapsedRealtime() + LOCK_MS
        }
    }

    fun succeeded() {
        failures = 0
    }
}

/**
 * Pede um PIN de [Pin.LENGTH] dígitos, pelo teclado na tela ou pelos números do controle.
 * @param onEntered recebe o PIN digitado e devolve uma mensagem de erro, ou null se aceitou.
 *   Quem chama decide quando fechar o diálogo.
 * @param countsAttempts conta erros e bloqueia por 30 s após 5 (desligue ao criar um PIN novo).
 */
@Composable
fun PinDialog(
    title: String,
    subtitle: String? = null,
    countsAttempts: Boolean = true,
    onEntered: (String) -> String?,
    onDismiss: () -> Unit,
) {
    var digits by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockMs by remember { mutableStateOf(if (countsAttempts) PinAttempts.remainingLockMs() else 0L) }
    val firstKey = remember { FocusRequester() }

    LaunchedEffect(lockMs > 0) {
        while (lockMs > 0) {
            delay(1_000)
            lockMs = PinAttempts.remainingLockMs()
        }
    }

    fun type(d: Char) {
        if (lockMs > 0 || digits.length >= Pin.LENGTH) return
        digits += d
        if (digits.length == Pin.LENGTH) {
            val pin = digits
            digits = ""
            error = onEntered(pin)
            if (countsAttempts) {
                if (error != null) PinAttempts.failed() else PinAttempts.succeeded()
                lockMs = PinAttempts.remainingLockMs()
            }
        } else {
            error = null
        }
    }

    fun erase() {
        digits = digits.dropLast(1)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                .padding(24.dp)
                .ignoreHeldConfirmKey()
                // Números e "apagar" do controle remoto também funcionam.
                .onPreviewKeyEvent { event ->
                    val code = event.nativeKeyEvent.keyCode
                    val handled = code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 || code == KeyEvent.KEYCODE_DEL
                    if (handled && event.type == KeyEventType.KeyDown) {
                        if (code == KeyEvent.KEYCODE_DEL) erase() else type('0' + (code - KeyEvent.KEYCODE_0))
                    }
                    handled
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(Pin.LENGTH) { i ->
                    val filled = i < digits.length
                    Box(
                        Modifier
                            .size(18.dp)
                            .background(if (filled) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val message = when {
                lockMs > 0 -> stringResource(R.string.settings_pin_too_many_attempts, (lockMs + 999) / 1000)
                else -> error
            }
            Text(
                message ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFFF8A80),
            )
            Spacer(Modifier.height(8.dp))
            val keys = listOf("123", "456", "789", "0⌫")
            keys.forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    row.forEachIndexed { colIndex, key ->
                        val modifier = Modifier.width(80.dp).let {
                            if (rowIndex == 0 && colIndex == 0) it.focusRequester(firstKey) else it
                        }
                        Button(onClick = { if (key == '⌫') erase() else type(key) }, modifier = modifier) {
                            Text(key.toString(), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { firstKey.requestFocus() }
    }
}
