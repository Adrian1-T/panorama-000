package com.panorama.widgets.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.SleepConfig
import com.panorama.widgets.data.SleepRecord
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.FirebaseSocialManager
import java.time.LocalDate

class SleepWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.SLEEP, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            SleepGlanceContent(state.sleep, clickAction)
        }
    }
}

class SleepWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SleepWidget()
}

class ToggleSleepStateAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).sleep
        val now = System.currentTimeMillis()
        if (!current.isSleepingNow) {
            repo.saveSleep(
                current.copy(isSleepingNow = true, currentBedTimeMs = now),
                widgetId = appWidgetId,
                refresh = false,
                syncToCloud = false
            )
        } else {
            val bedMs = current.currentBedTimeMs.takeIf { it > 0L && now > it }
                ?: (now - 7 * 60 * 60 * 1000L)
            val uid = FirebaseSocialManager.currentUid() ?: "local"
            val name = FirebaseSocialManager.currentDisplayName()
            val today = LocalDate.now().toEpochDay()
            val rec = SleepRecord(
                epochDay = today,
                bedTimeMs = bedMs,
                wakeTimeMs = now,
                autoDetected = false,
                uid = uid,
                name = name
            )
            val updatedList = (listOf(rec) + current.records.filterNot { it.epochDay == today && it.uid == uid })
                .sortedByDescending { it.epochDay }
            repo.saveSleep(
                current.copy(isSleepingNow = false, currentBedTimeMs = 0L, records = updatedList),
                widgetId = appWidgetId,
                refresh = false,
                syncToCloud = true
            )
        }
        SleepWidget().update(context, glanceId)
    }
}

@Composable
private fun SleepGlanceContent(config: SleepConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val uid = FirebaseSocialManager.currentUid() ?: "local"
    val latest = config.latestFor(uid)

    val goalMin = (config.goalHours * 60f).coerceAtLeast(240f)
    val progress = ((latest?.netSleepMinutes ?: 0) / goalMin).coerceIn(0f, 1f)

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .clickable(clickAction)
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🌙 ${config.title}",
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    )
                    if (latest?.isLateNight == true) {
                        Text(
                            text = "Desvelo",
                            style = TextStyle(color = ColorProvider(accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = when {
                        config.isSleepingNow -> "Durmiendo..."
                        latest != null -> latest.formattedDuration()
                        else -> "--h --m"
                    },
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = when {
                        config.isSleepingNow -> "Toca Despertar al terminar"
                        latest != null -> {
                            val pauseNote = if (latest.pauses.isNotEmpty()) " · ${latest.pauses.size}p" else ""
                            "${latest.formattedWindow()}$pauseNote"
                        }
                        else -> "Meta: ${config.goalHours.toInt()}h"
                    },
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.5.sp)
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier.fillMaxWidth().height(7.dp).cornerRadius(999.dp),
                    color = ColorProvider(accentColor),
                    backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                )

                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(999.dp)
                    .background(ColorProvider(if (config.isSleepingNow) style.palette.surfaceVariantColor else accentColor))
                    .clickable(actionRunCallback<ToggleSleepStateAction>())
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (config.isSleepingNow) "☀️ Despertar" else "🌙 Dormir",
                    style = TextStyle(
                        color = ColorProvider(if (config.isSleepingNow) style.palette.onSurfaceColor else style.palette.onAccentColor),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
