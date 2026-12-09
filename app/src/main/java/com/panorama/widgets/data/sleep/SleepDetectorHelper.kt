package com.panorama.widgets.data.sleep

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.panorama.widgets.data.SleepRecord
import com.panorama.widgets.data.SleepWakeGap
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object SleepDetectorHelper {

    fun hasUsageAccessPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * Analiza los eventos SCREEN_NON_INTERACTIVE / SCREEN_INTERACTIVE entre las 19:30 de ayer
     * y hoy a mediodía (o ahora). Detecta el bloque principal de sueño nocturno y también
     * pausas intermedias (ej. despertar a las 3 AM y volver a dormir después).
     */
    fun detectLastNightSleep(
        context: Context,
        targetWakeDate: LocalDate = LocalDate.now(),
        uid: String = "local",
        name: String = "Tú"
    ): SleepRecord? {
        if (!hasUsageAccessPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null

        val zone = ZoneId.systemDefault()
        val startWindowMs = targetWakeDate.minusDays(1)
            .atTime(LocalTime.of(19, 30))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val endCapMs = targetWakeDate
            .atTime(LocalTime.of(13, 0))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
            .coerceAtMost(System.currentTimeMillis())

        if (endCapMs - startWindowMs < 2 * 60 * 60 * 1000L) return null

        val events = runCatching { usm.queryEvents(startWindowMs, endCapMs) }.getOrNull() ?: return null
        val event = UsageEvents.Event()

        data class IdleBlock(val offMs: Long, val onMs: Long) {
            val minutes: Long get() = (onMs - offMs) / 60_000L
        }

        val idleBlocks = mutableListOf<IdleBlock>()
        var lastOffMs: Long? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    if (lastOffMs == null) lastOffMs = event.timeStamp
                }
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    val off = lastOffMs
                    if (off != null && event.timeStamp > off) {
                        val block = IdleBlock(off, event.timeStamp)
                        if (block.minutes >= 25L) {
                            idleBlocks.add(block)
                        }
                    }
                    lastOffMs = null
                }
            }
        }

        val trailingOff = lastOffMs
        if (trailingOff != null && endCapMs - trailingOff >= 60L * 60_000L) {
            idleBlocks.add(IdleBlock(trailingOff, endCapMs))
        }

        if (idleBlocks.isEmpty()) return null

        // Tomar el bloque más largo (mínimo 90 minutos) como ancla y unir bloques adyacentes
        // separados por pausas nocturnas <= 115 minutos (ej. levantarse al baño / merendar)
        val anchorIdx = idleBlocks.indices.maxByOrNull { idleBlocks[it].minutes } ?: return null
        val anchor = idleBlocks[anchorIdx]
        if (anchor.minutes < 90L) return null

        var leftIdx = anchorIdx
        while (leftIdx > 0) {
            val prev = idleBlocks[leftIdx - 1]
            val cur = idleBlocks[leftIdx]
            val awakeGapMin = (cur.offMs - prev.onMs) / 60_000L
            if (awakeGapMin in 1L..115L && prev.minutes >= 35L) {
                leftIdx--
            } else {
                break
            }
        }

        var rightIdx = anchorIdx
        while (rightIdx < idleBlocks.lastIndex) {
            val cur = idleBlocks[rightIdx]
            val next = idleBlocks[rightIdx + 1]
            val awakeGapMin = (next.offMs - cur.onMs) / 60_000L
            if (awakeGapMin in 1L..115L && next.minutes >= 35L) {
                rightIdx++
            } else {
                break
            }
        }

        val bedTimeMs = idleBlocks[leftIdx].offMs
        val wakeTimeMs = idleBlocks[rightIdx].onMs
        val pauses = mutableListOf<SleepWakeGap>()
        for (i in leftIdx until rightIdx) {
            val pauseStart = idleBlocks[i].onMs
            val pauseEnd = idleBlocks[i + 1].offMs
            if (pauseEnd > pauseStart + 60_000L) {
                pauses.add(SleepWakeGap(startMs = pauseStart, endMs = pauseEnd))
            }
        }

        val record = SleepRecord(
            epochDay = targetWakeDate.toEpochDay(),
            bedTimeMs = bedTimeMs,
            wakeTimeMs = wakeTimeMs,
            pauses = pauses,
            autoDetected = true,
            uid = uid,
            name = name
        )
        return if (record.netSleepMinutes >= 120) record else null
    }
}
