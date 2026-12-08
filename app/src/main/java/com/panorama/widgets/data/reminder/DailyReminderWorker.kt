package com.panorama.widgets.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.panorama.widgets.MainActivity
import com.panorama.widgets.R
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.history.PanoramaDatabase
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = WidgetsRepository(applicationContext)
        val settings = repo.getAppSettingsSync()
        if (!settings.dailyReminderEnabled) {
            return Result.success()
        }

        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val todayEpoch = LocalDate.now().toEpochDay()
        val todayHistory = PanoramaDatabase.getInstance(applicationContext)
            .dailyHistoryDao()
            .getByDate(todayEpoch)

        val waterGoal = repo.getSnapshot(0).water.goalMl
        val habitPending = todayHistory?.habitCompleted != true
        val waterPending = (todayHistory?.waterMl ?: 0) < waterGoal

        if (!habitPending && !waterPending) {
            return Result.success()
        }

        val body = when {
            habitPending && waterPending -> "Aún te falta marcar tu hábito y completar tu agua de hoy."
            habitPending -> "Aún estás a tiempo de marcar tu hábito de hoy."
            else -> "Recuerda registrar tu agua de hoy para cumplir tu meta."
        }

        ensureChannel(applicationContext)

        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            901,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("PanOrama")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "panorama_daily_reminder"
        private const val CHANNEL_ID = "panorama_reminders"
        private const val NOTIFICATION_ID = 4101

        fun hasNotificationPermission(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Recordatorios diarios",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Aviso suave para marcar hábito o registrar agua del día"
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun schedule(context: Context, hour: Int, forceReplace: Boolean = false) {
            val safeHour = hour.coerceIn(7, 23)
            val now = LocalDateTime.now()
            var nextRun = now.withHour(safeHour).withMinute(0).withSecond(0).withNano(0)
            if (!nextRun.isAfter(now)) {
                nextRun = nextRun.plusDays(1)
            }
            val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1L)

            val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
                .build()

            val policy = if (forceReplace) {
                ExistingPeriodicWorkPolicy.UPDATE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                policy,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
