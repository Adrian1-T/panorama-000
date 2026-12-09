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
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.GroupMoodConfig
import com.panorama.widgets.data.GroupMoodMemberEntry
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class GroupMoodWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(220.dp, 120.dp), DpSize(240.dp, 200.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_MOOD, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupMoodGlanceContent(state.groupMood, clickAction)
        }
    }
}

class GroupMoodWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupMoodWidget()
}

@Composable
private fun GroupMoodGlanceContent(config: GroupMoodConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()

    val shownEntries = if (config.entries.isNotEmpty()) {
        config.entries.take(4)
    } else {
        listOf(
            GroupMoodMemberEntry(
                uid = "local",
                name = "Tú",
                moodId = config.myMoodId,
                statusText = config.myStatusText
            )
        )
    }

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
                    text = config.title.ifBlank { "Ánimo del grupo" },
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${shownEntries.size} amigos",
                        style = TextStyle(color = ColorProvider(accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            shownEntries.forEach { entry ->
                val moodItem = CuteMoodCatalog.resolve(entry.moodId)
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .cornerRadius(10.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(moodItem.drawableRes),
                        contentDescription = moodItem.label,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.size(26.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = entry.name.substringBefore(" "),
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = entry.statusText.ifBlank { moodItem.label },
                            maxLines = 1,
                            style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.sp)
                        )
                    }
                }
            }
        }
    }
}
