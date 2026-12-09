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
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.PomodoroConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class PomodoroWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.POMODORO, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            PomodoroGlanceContent(state.pomodoro, clickAction)
        }
    }
}

class PomodoroWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PomodoroWidget()
}

class TogglePomodoroAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).pomodoro
        val now = System.currentTimeMillis()
        val effectiveSec = current.effectiveRemainingSeconds(now)
        val next = if (current.isRunning) {
            current.copy(isRunning = false, remainingSeconds = effectiveSec, lastUpdatedEpochMs = now)
        } else {
            val startSec = if (effectiveSec <= 0) current.focusMinutes * 60 else effectiveSec
            current.copy(isRunning = true, remainingSeconds = startSec, lastUpdatedEpochMs = now)
        }
        repo.savePomodoro(next, widgetId = appWidgetId, refresh = false)
        PomodoroWidget().update(context, glanceId)
    }
}

class ResetPomodoroAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).pomodoro
        repo.savePomodoro(
            current.copy(
                isRunning = false,
                remainingSeconds = current.focusMinutes * 60,
                lastUpdatedEpochMs = System.currentTimeMillis()
            ),
            widgetId = appWidgetId,
            refresh = false
        )
        PomodoroWidget().update(context, glanceId)
    }
}

@Composable
private fun PomodoroGlanceContent(config: PomodoroConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()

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
                        text = "Enfoque",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${config.completedSessions}/${config.targetSessions}",
                        style = TextStyle(color = ColorProvider(style.palette.accentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = config.formattedTime(),
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 31.sp, fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.accentColor))
                        .clickable(actionRunCallback<TogglePomodoroAction>())
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (config.isRunning) "Pausar" else "Iniciar",
                        style = TextStyle(color = ColorProvider(style.palette.onAccentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .clickable(actionRunCallback<ResetPomodoroAction>())
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "↺",
                        style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
