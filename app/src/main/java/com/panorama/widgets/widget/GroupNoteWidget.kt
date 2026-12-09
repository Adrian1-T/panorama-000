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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.GroupNoteConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class GroupNoteWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_NOTE, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupNoteGlanceContent(state.groupNote, clickAction)
        }
    }
}

class GroupNoteWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupNoteWidget()
}

@Composable
private fun GroupNoteGlanceContent(config: GroupNoteConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(clickAction)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.title.ifBlank { "Pizarrón" },
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                )
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = config.authorName.ifBlank { "Tú" }.substringBefore(" "),
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(style.palette.surfaceVariantColor))
                    .padding(10.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = config.currentText.ifBlank { "Toca para escribir una nota..." },
                    maxLines = 4,
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                )
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            val histCount = config.history.size
            Text(
                text = if (histCount > 0) "$histCount notas en historial · Tocar para responder"
                else "Tocar para dejar una nota",
                maxLines = 1,
                style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.sp)
            )
        }
    }
}
