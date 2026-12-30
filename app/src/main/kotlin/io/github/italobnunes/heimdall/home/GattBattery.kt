package io.github.italobnunes.heimdall.home

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Lê a carga direto do controle, pelo serviço de bateria padrão do Bluetooth LE. É preciso porque o Android 9
 * não preenche `getBatteryLevel` para aparelhos LE (como o controle do Mi TV Stick).
 * Cada leitura acorda o rádio do controle, então o resultado fica guardado por algumas horas.
 */
internal object GattBattery {
    private val BATTERY_SERVICE = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    private val BATTERY_LEVEL = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    private const val MINUTE = 60_000L
    private const val MAX_AGE = 6 * 60 * MINUTE
    /** Depois de uma reconexão (pode ser troca de pilhas), uma leitura mais velha que isto é refeita. */
    private const val MAX_AGE_RECONNECTED = 30 * MINUTE
    private const val RETRY_AFTER_FAILURE = 10 * MINUTE
    private const val TIMEOUT = 10_000L

    private class Reading(val percent: Int?, val attemptAt: Long, val failed: Boolean)

    private val readings = HashMap<String, Reading>()

    /** Carga de 0 a 100, ou null se o controle não informa. [reconnected]: um controle acabou de conectar. */
    suspend fun percent(context: Context, device: BluetoothDevice, reconnected: Boolean): Int? {
        val last = synchronized(readings) { readings[device.address] }
        val now = SystemClock.elapsedRealtime()
        if (last != null) {
            val maxAge = when {
                last.failed -> RETRY_AFTER_FAILURE
                reconnected -> MAX_AGE_RECONNECTED
                else -> MAX_AGE
            }
            if (now - last.attemptAt < maxAge) return last.percent
        }
        val fresh = read(context, device)
        // Se a leitura falhar, mantém o último valor conhecido até a próxima tentativa.
        val reading = Reading(fresh ?: last?.percent, now, failed = fresh == null)
        synchronized(readings) { readings[device.address] = reading }
        return reading.percent
    }

    @SuppressLint("MissingPermission")
    private suspend fun read(context: Context, device: BluetoothDevice): Int? {
        val result = CompletableDeferred<Int?>()
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    if (!gatt.discoverServices()) result.complete(null)
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    result.complete(null)
                }
            }

            @Suppress("DEPRECATION")
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                val level = gatt.getService(BATTERY_SERVICE)?.getCharacteristic(BATTERY_LEVEL)
                if (level == null || !gatt.readCharacteristic(level)) result.complete(null)
            }

            // Versão antiga do callback: é a única no Android 12 e anteriores, e a nova a chama por padrão.
            @Deprecated("Deprecated in Java")
            @Suppress("DEPRECATION")
            override fun onCharacteristicRead(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int,
            ) {
                val percent = characteristic.value?.firstOrNull()?.toInt()?.and(0xFF)
                result.complete(percent?.takeIf { status == BluetoothGatt.GATT_SUCCESS && it in 0..100 })
            }
        }
        val gatt = runCatching {
            device.connectGatt(context.applicationContext, false, callback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull() ?: return null
        return try {
            withTimeoutOrNull(TIMEOUT) { result.await() }
        } finally {
            // Só fecha a conexão deste app; o controle continua ligado à TV.
            runCatching { gatt.close() }
        }
    }
}
