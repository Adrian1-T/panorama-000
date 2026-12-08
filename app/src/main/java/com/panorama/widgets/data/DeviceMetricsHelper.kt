package com.panorama.widgets.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs

data class DeviceMetrics(
    val batteryPercent: Int,
    val freeStorageGb: Int
)

object DeviceMetricsHelper {
    fun read(context: Context): DeviceMetrics {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 84

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeBytes = stat.availableBytes
        val freeGb = (freeBytes / (1024L * 1024L * 1024L)).toInt().coerceAtLeast(0)

        return DeviceMetrics(
            batteryPercent = pct.coerceIn(0, 100),
            freeStorageGb = freeGb
        )
    }
}
