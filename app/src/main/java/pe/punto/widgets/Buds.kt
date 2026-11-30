package pe.punto.widgets

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * Batería de auriculares. Android no ofrece una API pública para esto: se usan métodos ocultos del
 * sistema por reflexión, así que lo que se ve depende de cada teléfono y modelo de auricular.
 */
object Buds {
    const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"

    class Reading(
        val name: String? = null, val level: Int? = null, val left: Int? = null,
        val right: Int? = null, val case: Int? = null, val message: String = "",
    )

    fun allowed(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    fun read(ctx: Context): Reading {
        if (!allowed(ctx)) return Reading(message = "Falta permiso")
        return try {
            val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
            val device = adapter?.bondedDevices?.firstOrNull {
                it.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO && connected(it)
            } ?: return Reading(message = "Sin conexión")
            val level = hidden(device, "getBatteryLevel") as? Int
            val saved = Prefs.of(ctx).getInt("battery_" + device.address, -1)
            Reading(
                name = device.alias ?: device.name ?: "Bluetooth",
                level = level?.takeIf { it in 0..100 } ?: saved.takeIf { it in 0..100 },
                left = metadata(device, 10),
                right = metadata(device, 11),
                case = metadata(device, 12),
                message = "Sin dato de batería",
            )
        } catch (e: SecurityException) {
            Reading(message = "Falta permiso")
        }
    }

    private fun hidden(device: BluetoothDevice, method: String): Any? = try {
        BluetoothDevice::class.java.getMethod(method).invoke(device)
    } catch (e: Exception) {
        null
    }

    private fun connected(device: BluetoothDevice) = hidden(device, "isConnected") == true

    /** batería izquierda / derecha / estuche; muchos teléfonos la reservan al sistema */
    private fun metadata(device: BluetoothDevice, key: Int): Int? = try {
        val bytes = BluetoothDevice::class.java
            .getMethod("getMetadata", Int::class.javaPrimitiveType!!)
            .invoke(device, key) as? ByteArray
        bytes?.let { String(it).toIntOrNull() }?.takeIf { it in 0..100 }
    } catch (e: Exception) {
        null
    }

    fun remember(ctx: Context, intent: Intent) {
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        val level = intent.getIntExtra(EXTRA_BATTERY, -1)
        Prefs.of(ctx).edit().putInt("battery_" + device.address, level).apply()
    }
}

/** conexión y desconexión llegan aunque la app esté cerrada */
class BudsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Buds.ACTION_BATTERY) Buds.remember(context, intent)
        BudsWidget.update(context)
    }
}
