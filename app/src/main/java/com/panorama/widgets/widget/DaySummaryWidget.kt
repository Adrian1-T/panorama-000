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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.DaySummaryConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

private val EVENT_ID_KEY = ActionParameters.Key<String>("day_event_id")

class DaySummaryWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 140.dp), DpSize(240.dp, 240.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.DAY_SUMMARY, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            DaySummaryGlanceContent(state.daySummary, clickAction)
        }
    }
}

class DaySummaryWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DaySummaryWidget()
}

class ToggleDayEventAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val targetId = parameters[EVENT_ID_KEY] ?: return
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).daySummary
        val updated = current.copy(
            events = current.events.map { if (it.id == targetId) it.copy(done = !it.done) else it }
        )
        repo.saveDaySummary(updated, widgetId = appWidgetId, refresh = false)
        DaySummaryWidget().update(context, glanceId)
    }
}

class RefreshWeatherAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        repo.syncWeatherFromLocation(widgetId = appWidgetId, forceEvenIfDisabled = true, refreshWidgetAfter = false)
        DaySummaryWidget().update(context, glanceId)
    }
}

@Composable
private fun DaySummaryGlanceContent(config: DaySummaryConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(clickAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = config.weatherEmoji, style = TextStyle(fontSize = 24.sp))
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = config.temperature,
                            style = TextStyle(color = ColorProvider(textColor), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = config.displayDescription(),
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                        )
                    }
                }
                if (config.useLiveWeather) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "↻",
                        modifier = GlanceModifier
                            .cornerRadius(999.dp)
                            .background(ColorProvider(style.palette.surfaceVariantColor))
                            .clickable(actionRunCallback<RefreshWeatherAction>())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = TextStyle(
                            color = ColorProvider(style.palette.onSurfaceColor),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(
                    items = config.events,
                    itemId = { it.id.hashCode().toLong() }
                ) { ev ->
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(12.dp)
                                .background(ColorProvider(style.palette.surfaceVariantColor))
                                .clickable(actionRunCallback<ToggleDayEventAction>(actionParametersOf(EVENT_ID_KEY to ev.id)))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = (if (ev.done) "✓ " else "") + ev.title,
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(style.palette.onSurfaceColor),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (ev.done) TextDecoration.LineThrough else TextDecoration.None
                                )
                            )
                            if (ev.place.isNotBlank()) {
                                Text(
                                    text = ev.place,
                                    maxLines = 1,
                                    style = TextStyle(color = ColorProvider(style.palette.mutedColor), fontSize = 10.5.sp)
                                )
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }
    }
}
