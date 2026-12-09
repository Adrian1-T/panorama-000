package com.panorama.widgets.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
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
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.HabitConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class HabitWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.HABIT, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            HabitGlanceContent(state.habit, clickAction)
        }
    }
}

class HabitWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitWidget()
}

class ToggleHabitTodayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).habit
        repo.saveHabit(current.toggleToday(), widgetId = appWidgetId, refresh = false)
        HabitWidget().update(context, glanceId)
    }
}

@Composable
private fun HabitGlanceContent(config: HabitConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val accentColor = style.effectiveAccentColor()
    val bits = config.historyBooleans()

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
                        text = "${config.emoji} ${config.title}",
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = ColorProvider(textColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "${config.currentStreak}d",
                        style = TextStyle(color = ColorProvider(accentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                for (rowIdx in 0..1) {
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        for (colIdx in 0..6) {
                            val done = bits[rowIdx * 7 + colIdx]
                            Box(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .height(13.dp)
                                    .padding(2.dp)
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .fillMaxSize()
                                        .cornerRadius(4.dp)
                                        .background(
                                            ColorProvider(
                                                if (done) accentColor
                                                else style.palette.surfaceVariantColor
                                            )
                                        )
                                ) {}
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            Button(
                text = if (config.isTodayDone) "Completado ✓" else "Marcar hoy",
                onClick = actionRunCallback<ToggleHabitTodayAction>(),
                modifier = GlanceModifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = ColorProvider(
                        if (config.isTodayDone) style.palette.surfaceVariantColor
                        else accentColor
                    ),
                    contentColor = ColorProvider(
                        if (config.isTodayDone) style.palette.onSurfaceColor
                        else style.palette.onAccentColor
                    )
                )
            )
        }
    }
}
