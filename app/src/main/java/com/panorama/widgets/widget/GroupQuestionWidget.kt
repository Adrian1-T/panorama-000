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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.GroupQuestionConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class GroupQuestionWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 140.dp), DpSize(240.dp, 220.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_QUESTION, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupQuestionGlanceContent(state.groupQuestion, clickAction)
        }
    }
}

class GroupQuestionWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupQuestionWidget()
}

@Composable
private fun GroupQuestionGlanceContent(config: GroupQuestionConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val todayDay = config.todayQuestion()

    GlanceStyledContainer(style = style, enableRootClick = true, rootClickAction = clickAction) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(clickAction)
        ) {
            Text(
                text = "💬 ${todayDay.question}",
                maxLines = 2,
                style = TextStyle(color = ColorProvider(textColor), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            )

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (todayDay.answers.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor))
                        .padding(10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Toca para responder la pregunta de hoy...",
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.5.sp)
                    )
                }
            } else {
                todayDay.answers.take(3).forEach { ans ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .cornerRadius(12.dp)
                            .background(ColorProvider(style.palette.surfaceVariantColor))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ans.name.substringBefore(" ")}:",
                            style = TextStyle(color = ColorProvider(accentColor), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = ans.answer,
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 11.5.sp)
                        )
                    }
                }
            }
        }
    }
}
