package com.panorama.widgets.widget

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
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
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DeviceStatusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 80.dp), DpSize(240.dp, 150.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val metrics = DeviceMetricsHelper.read(context)
        repo.recordDeviceStatusSnapshot(metrics)
        val clickAction = openWidgetHistoryAction(context, WidgetType.DEVICE_STATUS, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            DeviceStatusGlanceContent(state.deviceStatus, metrics, clickAction)
        }
    }
}

class DeviceStatusWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeviceStatusWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act == "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" ||
            act == BluetoothDevice.ACTION_ACL_CONNECTED ||
            act == BluetoothDevice.ACTION_ACL_DISCONNECTED
        ) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    DeviceStatusWidget().updateAll(context.applicationContext)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusGlanceContent(config: DeviceStatusConfig, metrics: DeviceMetrics, clickAction: Action) {
    val style = config.style
    val size = LocalSize.current
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val btDevice = if (config.showBluetooth) metrics.bluetoothDevices.firstOrNull() else null
    val isCompactSquare = style.sizePreset == WidgetSizePreset.COMPACT_2X2 && size.width < 200.dp

    GlanceStyledContainer(style = style, enableRootClick = true, rootClickAction = clickAction) {
        if (isCompactSquare) {
            Column(
                modifier = GlanceModifier.fillMaxSize().clickable(clickAction),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(text = "Batería ${if (metrics.isCharging) "⚡" else ""}", style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.5.sp, fontWeight = FontWeight.Bold))
                Text(text = "${metrics.batteryPercent}%", style = TextStyle(color = ColorProvider(textColor), fontSize = 20.sp, fontWeight = FontWeight.Bold))
                LinearProgressIndicator(
                    progress = metrics.batteryPercent / 100f,
                    modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(999.dp),
                    color = ColorProvider(style.palette.accentColor),
                    backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                )
                if (btDevice != null) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    val btLabel = if (btDevice.batteryPercent >= 0) "🎧 ${btDevice.name.take(9)} · ${btDevice.batteryPercent}%" else "🎧 ${btDevice.name.take(12)}"
                    Text(text = btLabel, maxLines = 1, style = TextStyle(color = ColorProvider(style.palette.accentColor), fontSize = 10.5.sp, fontWeight = FontWeight.Bold))
                } else if (config.showStorage) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Text(text = "Espacio: ${metrics.freeStorageGb} GB", maxLines = 1, style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                }
            }
        } else {
            Row(
                modifier = GlanceModifier.fillMaxSize().clickable(clickAction),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (metrics.isCharging) "Batería ⚡" else "Batería",
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${metrics.batteryPercent}%",
                        style = TextStyle(color = ColorProvider(textColor), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = metrics.batteryPercent / 100f,
                        modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(999.dp),
                        color = ColorProvider(style.palette.accentColor),
                        backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                    )
                }

                if (btDevice != null) {
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "🎧 ${btDevice.name}",
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (btDevice.batteryPercent >= 0) "${btDevice.batteryPercent}%" else "Conectado",
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(style.palette.accentColor), fontSize = if (btDevice.batteryPercent >= 0) 18.sp else 13.sp, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = if (btDevice.batteryPercent >= 0) btDevice.batteryPercent / 100f else 1f,
                            modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(999.dp),
                            color = ColorProvider(style.palette.accentColor),
                            backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                        )
                    }
                }

                if (config.showStorage) {
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(text = "Espacio", maxLines = 1, style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.5.sp, fontWeight = FontWeight.Bold))
                        Text(text = "${metrics.freeStorageGb} GB", maxLines = 1, style = TextStyle(color = ColorProvider(textColor), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        val freeFrac = if (metrics.totalStorageGb > 0) (metrics.freeStorageGb.toFloat() / metrics.totalStorageGb.toFloat()).coerceIn(0.05f, 1f) else 0.65f
                        LinearProgressIndicator(
                            progress = freeFrac,
                            modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(999.dp),
                            color = ColorProvider(style.palette.accentColor),
                            backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                        )
                    }
                }
            }
        }
    }
}
