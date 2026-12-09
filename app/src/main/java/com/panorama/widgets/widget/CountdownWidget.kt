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
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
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
import com.panorama.widgets.data.CountdownConfig
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class CountdownWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(250.dp, 85.dp), DpSize(250.dp, 150.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.COUNTDOWN, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            CountdownGlanceContent(state.countdown, clickAction)
        }
    }
}

class CountdownWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

@Composable
private fun CountdownGlanceContent(config: CountdownConfig, clickAction: Action) {
    val size = LocalSize.current
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val isWideRow = (size.width >= 210.dp && size.height < 120.dp) ||
        (style.sizePreset == WidgetSizePreset.WIDE_4X1 && size.height < 130.dp)
    val hasLateralPhoto = style.hasCustomImage && style.useFadeOverlay &&
        (isWideRow || style.sizePreset != WidgetSizePreset.COMPACT_2X2)

    GlanceStyledContainer(style = style, enableRootClick = true, rootClickAction = clickAction) {
        if (hasLateralPhoto) {
            // Todo el texto importante a la izquierda para dejar la foto limpia a la derecha
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = "${config.emoji} ${config.title.ifBlank { "Mi evento" }}",
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(textColor), fontSize = style.sizePreset.titleTextSp.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = config.formattedDays(),
                    style = TextStyle(color = ColorProvider(accentColor), fontSize = style.sizePreset.daysTextSp.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = config.formattedDate(),
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                )
            }
        } else if (isWideRow) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius((style.shape.cornerDp / 2).coerceAtLeast(8).dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = config.emoji, style = TextStyle(fontSize = 20.sp))
                }
                Spacer(modifier = GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = config.title.ifBlank { "Mi evento" },
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(textColor), fontSize = style.sizePreset.titleTextSp.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = config.formattedDate(),
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = config.formattedDays(),
                    style = TextStyle(color = ColorProvider(accentColor), fontSize = style.sizePreset.daysTextSp.sp, fontWeight = FontWeight.Bold)
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                Text(
                    text = "${config.emoji} ${config.title.ifBlank { "Mi evento" }}",
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = style.sizePreset.titleTextSp.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = config.formattedDays(),
                    style = TextStyle(color = ColorProvider(accentColor), fontSize = style.sizePreset.daysTextSp.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = config.formattedDate(),
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                LinearProgressIndicator(
                    progress = config.progressFraction(),
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp).cornerRadius(999.dp),
                    color = ColorProvider(accentColor),
                    backgroundColor = ColorProvider(style.palette.surfaceVariantColor)
                )
            }
        }
    }
}
