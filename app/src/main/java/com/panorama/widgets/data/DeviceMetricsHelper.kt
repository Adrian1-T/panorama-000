package com.panorama.widgets.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat

data class BluetoothBatteryInfo(
    val name: String,
    val batteryPercent: Int
)

data class DeviceMetrics(
    val batteryPercent: Int,
    val freeStorageGb: Int,
    val totalStorageGb: Int = 128,
    val isCharging: Boolean = false,
    val ramFreeMb: Int = 0,
    val ramTotalMb: Int = 0,
    val hasBluetoothPermission: Boolean = true,
    val bluetoothDevices: List<BluetoothBatteryInfo> = emptyList()
)

object DeviceMetricsHelper {

    fun hasBluetoothPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun read(context: Context): DeviceMetrics {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 84

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeBytes = stat.availableBytes
        val totalBytes = stat.totalBytes
        val freeGb = (freeBytes / (1024L * 1024L * 1024L)).toInt().coerceAtLeast(0)
        val totalGb = (totalBytes / (1024L * 1024L * 1024L)).toInt().coerceAtLeast(freeGb)

        val memInfo = ActivityManager.MemoryInfo()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.getMemoryInfo(memInfo)
        val ramFreeMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
        val ramTotalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(ramFreeMb)

        val btPerm = hasBluetoothPermission(context)
        val btDevices = if (btPerm) readConnectedBluetooth(context) else emptyList()

        return DeviceMetrics(
            batteryPercent = pct.coerceIn(0, 100),
            freeStorageGb = freeGb,
            totalStorageGb = totalGb,
            isCharging = isCharging,
            ramFreeMb = ramFreeMb,
            ramTotalMb = ramTotalMb,
            hasBluetoothPermission = btPerm,
            bluetoothDevices = btDevices
        )
    }

    @SuppressLint("MissingPermission")
    private fun readConnectedBluetooth(context: Context): List<BluetoothBatteryInfo> {
        return runCatching {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: return emptyList()
            val adapter = manager.adapter ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            val bonded = adapter.bondedDevices ?: return emptyList()

            val isConnectedMethod = runCatching { BluetoothDevice::class.java.getMethod("isConnected") }.getOrNull()
            val getBatteryMethod = runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel") }.getOrNull()

            bonded.mapNotNull { dev ->
                val connected = runCatching {
                    (isConnectedMethod?.invoke(dev) as? Boolean) == true
                }.getOrDefault(false)
                if (!connected) return@mapNotNull null

                val rawBattery = runCatching {
                    (getBatteryMethod?.invoke(dev) as? Int) ?: -1
                }.getOrDefault(-1)
                val battery = if (rawBattery in 0..100) rawBattery else -1
                val cleanName = dev.name?.takeIf { it.isNotBlank() } ?: "Bluetooth"
                BluetoothBatteryInfo(name = cleanName, batteryPercent = battery)
            }.sortedByDescending { it.batteryPercent }
        }.getOrDefault(emptyList())
    }
}
