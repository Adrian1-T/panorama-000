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
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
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
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.MoodQuoteConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

private val MOOD_KEY = ActionParameters.Key<String>("mood_emoji")

class MoodQuoteWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 80.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.MOOD_QUOTE, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            MoodQuoteGlanceContent(state.moodQuote, clickAction)
        }
    }
}

class MoodQuoteWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoodQuoteWidget()
}

class SelectMoodAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val mood = parameters[MOOD_KEY] ?: return
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).moodQuote
        repo.saveMoodQuote(current.copy(selectedMood = mood), widgetId = appWidgetId, refresh = false)
        MoodQuoteWidget().update(context, glanceId)
    }
}

class NextQuoteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        WidgetsRepository(context).rotateMoodQuote(widgetId = appWidgetId, refresh = false)
        MoodQuoteWidget().update(context, glanceId)
    }
}

@Composable
private fun MoodQuoteGlanceContent(config: MoodQuoteConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val accentColor = style.effectiveAccentColor()

    GlanceStyledContainer(style = style, enableRootClick = true, rootClickAction = clickAction) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "“${config.activeQuote}”",
                maxLines = 2,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionRunCallback<NextQuoteAction>()),
                style = TextStyle(color = ColorProvider(textColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val activeSelectedId = CuteMoodCatalog.normalizeId(config.selectedMood)
                config.moods.take(5).forEach { rawMood ->
                    val moodItem = CuteMoodCatalog.resolve(rawMood)
                    val selected = moodItem.id == activeSelectedId
                    Box(
                        modifier = GlanceModifier
                            .padding(2.dp)
                            .cornerRadius(999.dp)
                            .background(
                                ColorProvider(
                                    if (selected) accentColor
                                    else style.palette.surfaceVariantColor
                                )
                            )
                            .clickable(actionRunCallback<SelectMoodAction>(actionParametersOf(MOOD_KEY to moodItem.id)))
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(moodItem.drawableRes),
                            contentDescription = moodItem.label,
                            contentScale = ContentScale.Fit,
                            modifier = GlanceModifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .clickable(clickAction)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "⋯", style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
