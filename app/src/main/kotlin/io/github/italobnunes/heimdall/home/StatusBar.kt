package io.github.italobnunes.heimdall.home

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.view.InputDevice
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.MaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Estado: rede e bateria do controle
// ---------------------------------------------------------------------------------------------

/** Conexão atual, para o ícone da barra superior. [level] do Wi-Fi vai de 0 a 3. */
sealed interface NetStatus {
    data class Wifi(val level: Int) : NetStatus
    data object Ethernet : NetStatus
    data object Offline : NetStatus
}

private fun readNetStatus(context: Context): NetStatus {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetStatus.Offline
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetStatus.Offline
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetStatus.Ethernet
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
            var rssi = if (Build.VERSION.SDK_INT >= 29) caps.signalStrength else Int.MIN_VALUE
            if (rssi == Int.MIN_VALUE) {
                @Suppress("DEPRECATION")
                rssi = runCatching { context.getSystemService(WifiManager::class.java)?.connectionInfo?.rssi }
                    .getOrNull() ?: Int.MIN_VALUE
            }
            NetStatus.Wifi(
                when {
                    rssi == Int.MIN_VALUE -> 3 // sem leitura: mostra cheio (está conectado)
                    rssi >= -60 -> 3
                    rssi >= -70 -> 2
                    rssi >= -80 -> 1
                    else -> 0
                },
            )
        }
        else -> NetStatus.Wifi(3)
    }
}

/** Acompanha a conexão ao vivo (troca de rede, cabo, sinal). */
@Composable
fun rememberNetStatus(): NetStatus {
    val context = LocalContext.current
    val status by produceState(readNetStatus(context), context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { value = readNetStatus(context) }
            override fun onLost(network: Network) { value = readNetStatus(context) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                value = readNetStatus(context)
            }
        }
        val registered = runCatching { cm?.registerDefaultNetworkCallback(callback) }.isSuccess
        awaitDispose { if (registered) runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return status
}

/** Bateria de um controle remoto conectado. */
data class RemoteBattery(val name: String, val percent: Int)

/**
 * Procura a bateria do controle remoto. Android 12+: o próprio Android informa a bateria dos dispositivos de
 * entrada externos. Antes disso (e como reserva), consulta os dispositivos Bluetooth de entrada conectados.
 * Se o Android não souber a carga, pergunta ao próprio controle ([GattBattery]).
 * TVs ligadas na tomada não têm bateria própria; por isso a barra mostra a do controle.
 */
@SuppressLint("MissingPermission")
private suspend fun readRemoteBattery(context: Context, reconnected: Boolean): RemoteBattery? {
    val im = context.getSystemService(InputManager::class.java)
    if (Build.VERSION.SDK_INT >= 31) {
        im?.inputDeviceIds?.forEach { id ->
            val device = im.getInputDevice(id) ?: return@forEach
            if (!device.isExternal || !device.isRemoteLike()) return@forEach
            val battery = device.batteryState
            if (battery.isPresent && !battery.capacity.isNaN()) {
                return RemoteBattery(device.name, (battery.capacity * 100).roundToInt().coerceIn(0, 100))
            }
        }
        // Android 12+: o Bluetooth exige a permissão de "dispositivos próximos"; sem ela, para aqui.
        if (context.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != PackageManager.PERMISSION_GRANTED) {
            return null
        }
    }
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null
    val devices = runCatching { adapter.bondedDevices }.getOrNull() ?: return null
    // Controles LE costumam vir "sem categoria" no Bluetooth; por isso também vale o nome igual ao de um
    // dispositivo de entrada da TV.
    val inputNames = im?.inputDeviceIds?.toList().orEmpty()
        .mapNotNull { im?.getInputDevice(it) }
        .filter { it.isRemoteLike() }
        .map { it.name }
    for (device in devices) {
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val isPeripheral = device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.PERIPHERAL
        if (!isPeripheral && (name.isEmpty() || name !in inputNames)) continue
        // isConnected e getBatteryLevel não fazem parte da API pública, mas existem desde o Android 8.1.
        val connected = runCatching {
            BluetoothDevice::class.java.getMethod("isConnected").invoke(device) as Boolean
        }.getOrDefault(false)
        if (!connected) continue
        val level = runCatching {
            BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as Int
        }.getOrDefault(-1)
        if (level in 0..100) return RemoteBattery(name, level)
        if (device.type == BluetoothDevice.DEVICE_TYPE_CLASSIC) continue
        GattBattery.percent(context, device, reconnected)?.let { return RemoteBattery(name, it) }
    }
    return null
}

private fun InputDevice.isRemoteLike(): Boolean =
    supportsSource(InputDevice.SOURCE_DPAD) || supportsSource(InputDevice.SOURCE_KEYBOARD) ||
        supportsSource(InputDevice.SOURCE_GAMEPAD)

/** Bateria do controle, relida a cada minuto e quando um dispositivo de entrada conecta ou desconecta. */
@Composable
fun rememberRemoteBattery(): RemoteBattery? {
    val context = LocalContext.current
    val battery by produceState<RemoteBattery?>(null, context) {
        val im = context.getSystemService(InputManager::class.java)
        var changed = false
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { changed = true }
            override fun onInputDeviceRemoved(deviceId: Int) { changed = true }
            override fun onInputDeviceChanged(deviceId: Int) { changed = true }
        }
        im?.registerInputDeviceListener(listener, null)
        try {
            while (true) {
                val reconnected = changed
                changed = false
                value = withContext(Dispatchers.IO) {
                    runCatching { readRemoteBattery(context, reconnected) }.getOrNull()
                }
                // Espera até 60 s, ou menos se um controle conectar/desconectar.
                repeat(60) { if (!changed) delay(1_000) }
            }
        } finally {
            im?.unregisterInputDeviceListener(listener)
        }
    }
    return battery
}

// ---------------------------------------------------------------------------------------------
// Barra de status: Wi-Fi, ajustes e bateria
// ---------------------------------------------------------------------------------------------

/** Ícones à esquerda do relógio: Wi-Fi (abre as configurações de rede), ajustes e bateria do controle. */
@Composable
fun StatusIcons(
    wifiLabel: String,
    settingsLabel: String,
    remoteLabel: String,
    onOpenWifi: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val net = rememberNetStatus()
    val battery = rememberRemoteBattery()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusButton(wifiLabel, onOpenWifi) { NetworkIcon(net) }
        StatusButton(settingsLabel, onOpenSettings) { GearIcon() }
        if (battery != null) {
            Row(
                modifier = Modifier
                    .semantics { contentDescription = "$remoteLabel ${battery.name}: ${battery.percent}%" }
                    .size(width = 104.dp, height = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BatteryIcon(battery.percent, tint = Color.White)
                Text("${battery.percent}%", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
    }
}

/** Botão redondo só com ícone; com foco, fica branco com o ícone escuro. */
@Composable
private fun StatusButton(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(52.dp).semantics { contentDescription = label },
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Black.copy(alpha = 0.35f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { icon() }
    }
}

// ---------------------------------------------------------------------------------------------
// Ícones desenhados (traço arredondado, no estilo dos ícones do Material Symbols)
// ---------------------------------------------------------------------------------------------

private val ICON_SIZE = 26.dp

@Composable
fun NetworkIcon(status: NetStatus, size: Dp = ICON_SIZE) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(size)) {
        when (status) {
            is NetStatus.Wifi -> drawWifi(color, status.level)
            // Sempre o símbolo de Wi-Fi, mesmo no cabo (cheio, já que o cabo não tem sinal a medir).
            NetStatus.Ethernet -> drawWifi(color, 3)
            NetStatus.Offline -> {
                drawWifi(color.copy(alpha = 0.35f), 3)
                drawLine(color, Offset(this.size.width * 0.12f, this.size.height * 0.12f),
                    Offset(this.size.width * 0.88f, this.size.height * 0.88f), strokeWidth = this.size.width * 0.1f,
                    cap = StrokeCap.Round)
            }
        }
    }
}

/** Wi-Fi em leque: um ponto e três arcos; os arcos acima do nível do sinal ficam apagados. */
private fun DrawScope.drawWifi(color: Color, level: Int) {
    val w = size.width
    val stroke = w * 0.11f
    val center = Offset(w / 2, size.height * 0.84f)
    drawCircle(color, radius = w * 0.08f, center = center)
    listOf(0.30f, 0.52f, 0.74f).forEachIndexed { i, r ->
        val radius = w * r
        drawArc(
            color = if (i < level) color else color.copy(alpha = 0.3f),
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** Engrenagem: anel com oito dentes e um furo no meio. */
@Composable
fun GearIcon(size: Dp = ICON_SIZE) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val w = this.size.width
        val c = Offset(w / 2, w / 2)
        repeat(8) { i ->
            rotate(i * 45f, c) {
                drawRoundRect(
                    color,
                    topLeft = Offset(c.x - w * 0.1f, w * 0.03f),
                    size = Size(w * 0.2f, w * 0.3f),
                    cornerRadius = CornerRadius(w * 0.04f),
                )
            }
        }
        drawCircle(color, radius = w * 0.34f, center = c)
        drawCircle(Color.Black, radius = w * 0.14f, center = c, blendMode = BlendMode.Clear)
    }
}

/** Bateria deitada: contorno, polo e preenchimento proporcional (amarelo até 30 %, vermelho até 15 %). */
@Composable
fun BatteryIcon(percent: Int, tint: Color, size: Dp = ICON_SIZE) {
    val fill = when {
        percent <= 15 -> Color(0xFFFF5449)
        percent <= 30 -> Color(0xFFFFC107)
        else -> tint
    }
    Canvas(Modifier.size(width = size * 1.4f, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = h * 0.09f
        val bodyW = w * 0.88f
        val bodyH = h * 0.6f
        val top = (h - bodyH) / 2
        drawRoundRect(
            tint,
            topLeft = Offset(stroke / 2, top),
            size = Size(bodyW - stroke, bodyH),
            cornerRadius = CornerRadius(h * 0.14f),
            style = Stroke(stroke),
        )
        drawRoundRect(
            tint,
            topLeft = Offset(bodyW + w * 0.015f, h * 0.38f),
            size = Size(w * 0.07f, h * 0.24f),
            cornerRadius = CornerRadius(h * 0.05f),
        )
        val pad = stroke * 1.8f
        val innerW = (bodyW - stroke - pad * 2 + stroke / 2) * (percent.coerceIn(0, 100) / 100f)
        if (innerW > 0f) {
            drawRoundRect(
                fill,
                topLeft = Offset(pad, top + pad - stroke / 2),
                size = Size(innerW, bodyH - pad * 2 + stroke),
                cornerRadius = CornerRadius(h * 0.06f),
            )
        }
    }
}
