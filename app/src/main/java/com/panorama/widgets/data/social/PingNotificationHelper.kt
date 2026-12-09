package com.panorama.widgets.data.social

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.panorama.widgets.R
import com.panorama.widgets.data.GroupPingEvent
import com.panorama.widgets.data.PingEffectType

object PingNotificationHelper {
    private const val CHANNEL_ID = "panorama_ping_channel"

    fun triggerPingFeedback(context: Context, ping: GroupPingEvent) {
        val effect = PingEffectType.fromId(ping.effectId)
        vibrateForEffect(context, effect)
        showSubtleNotification(context, ping, effect)
    }

    private fun vibrateForEffect(context: Context, effect: PingEffectType) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            val timings = when (effect) {
                PingEffectType.BUZZ -> longArrayOf(0, 140, 90, 180, 80, 140)
                PingEffectType.HEART -> longArrayOf(0, 85, 80, 130)
                PingEffectType.SAKURA, PingEffectType.COFFEE -> longArrayOf(0, 110, 70, 90)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }

    private fun showSubtleNotification(context: Context, ping: GroupPingEvent, effect: PingEffectType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Toques rápidos de amigos",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("${effect.emoji} Toque de ${ping.fromName}")
                .setContentText("Te envió ${effect.label.lowercase()} en PanOrama")
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(ping.id.hashCode(), notif)
        }
    }
}
