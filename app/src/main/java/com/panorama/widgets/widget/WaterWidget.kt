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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.WaterConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

private val DELTA_KEY = ActionParameters.Key<Int>("water_delta")

class WaterWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.WATER, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            WaterGlanceContent(state.water, clickAction)
        }
    }
}

class WaterWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterWidget()
}

class AdjustWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[DELTA_KEY] ?: 0
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).water
        repo.saveWater(
            current.copy(currentMl = (current.currentMl + delta).coerceIn(0, 6000)),
            widgetId = appWidgetId,
            refresh = false
        )
        WaterWidget().update(context, glanceId)
    }
}

@Composable
private fun WaterGlanceContent(config: WaterConfig, clickAction: Action) {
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
                        text = "Agua",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${config.percent}%",
                        style = TextStyle(color = ColorProvider(style.palette.accentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = config.formattedValue(),
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = config.formattedGoal(),
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                LinearProgressIndicator(
                    progress = config.progressFraction,
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp).cornerRadius(999.dp),
                    color = ColorProvider(style.palette.accentColor),
                    backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                )

                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .clickable(actionRunCallback<AdjustWaterAction>(actionParametersOf(DELTA_KEY to -config.stepMl)))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = config.minusLabel(),
                        style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.accentColor))
                        .clickable(actionRunCallback<AdjustWaterAction>(actionParametersOf(DELTA_KEY to config.stepMl)))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = config.plusLabel(),
                        style = TextStyle(color = ColorProvider(style.palette.onAccentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
