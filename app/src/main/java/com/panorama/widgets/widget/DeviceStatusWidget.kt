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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.DeviceMetrics
import com.panorama.widgets.data.DeviceMetricsHelper
import com.panorama.widgets.data.DeviceStatusConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class DeviceStatusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 80.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val metrics = DeviceMetricsHelper.read(context)
        val clickAction = openWidgetConfigAction(context, WidgetType.DEVICE_STATUS, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            DeviceStatusGlanceContent(state.deviceStatus, metrics, clickAction)
        }
    }
}

class DeviceStatusWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeviceStatusWidget()
}

class RefreshDeviceAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        DeviceStatusWidget().update(context, glanceId)
    }
}

@Composable
private fun DeviceStatusGlanceContent(config: DeviceStatusConfig, metrics: DeviceMetrics, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()

    GlanceStyledContainer(style = style, enableRootClick = true, rootClickAction = clickAction) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionRunCallback<RefreshDeviceAction>())
            ) {
                Text(text = "Batería", style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                Text(text = "${metrics.batteryPercent}%", style = TextStyle(color = ColorProvider(textColor), fontSize = 19.sp, fontWeight = FontWeight.Bold))
                Spacer(modifier = GlanceModifier.height(4.dp))
                LinearProgressIndicator(
                    progress = metrics.batteryPercent / 100f,
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(999.dp),
                    color = ColorProvider(style.palette.accentColor),
                    backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                )
            }

            if (config.showStorage) {
                Spacer(modifier = GlanceModifier.width(14.dp))
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(clickAction)
                ) {
                    Text(text = "Espacio", style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    Text(text = "${metrics.freeStorageGb} GB", style = TextStyle(color = ColorProvider(textColor), fontSize = 19.sp, fontWeight = FontWeight.Bold))
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = 0.65f,
                        modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(999.dp),
                        color = ColorProvider(style.palette.accentColor),
                        backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                    )
                }
            }
        }
    }
}
