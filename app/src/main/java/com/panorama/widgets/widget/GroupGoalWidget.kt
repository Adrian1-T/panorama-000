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
import com.panorama.widgets.data.GroupGoalConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.FirebaseSocialManager

private val GOAL_DELTA_KEY = ActionParameters.Key<Int>("group_goal_delta")

class GroupGoalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(240.dp, 140.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_GOAL, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupGoalGlanceContent(state.groupGoal, clickAction)
        }
    }
}

class GroupGoalWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupGoalWidget()
}

class AdjustGroupGoalAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[GOAL_DELTA_KEY] ?: 0
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).groupGoal
        val uid = FirebaseSocialManager.currentUid() ?: "local"
        val name = FirebaseSocialManager.currentDisplayName()
        val nextContrib = current.contributions.toMutableMap()
        val nextNames = current.contributorNames.toMutableMap()
        if (uid != "local" && nextContrib.containsKey("local")) {
            val localVal = nextContrib.remove("local") ?: 0
            nextNames.remove("local")
            nextContrib[uid] = (nextContrib[uid] ?: 0) + localVal
        }
        val prev = nextContrib[uid] ?: 0
        nextContrib[uid] = (prev + delta).coerceAtLeast(0)
        nextNames[uid] = name
        repo.saveGroupGoal(
            current.copy(contributions = nextContrib, contributorNames = nextNames),
            widgetId = appWidgetId,
            refresh = false,
            syncToCloud = true
        )
        GroupGoalWidget().update(context, glanceId)
    }
}

@Composable
private fun GroupGoalGlanceContent(config: GroupGoalConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()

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
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${config.percent}%",
                        style = TextStyle(color = ColorProvider(accentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                Text(
                    text = "${config.totalProgress} / ${config.targetValue} ${config.unit}",
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                )

                val summary = config.contributions.entries
                    .filter { it.value > 0 }
                    .sortedByDescending { it.value }
                    .take(2)
                    .joinToString(" · ") { (uid, amt) ->
                        val who = (config.contributorNames[uid] ?: "Amigo").substringBefore(" ")
                        "$who: $amt"
                    }
                if (summary.isNotBlank()) {
                    Text(
                        text = summary,
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 10.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                LinearProgressIndicator(
                    progress = config.progressFraction,
                    modifier = GlanceModifier.fillMaxWidth().height(8.dp).cornerRadius(999.dp),
                    color = ColorProvider(accentColor),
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
                        .clickable(actionRunCallback<AdjustGroupGoalAction>(actionParametersOf(GOAL_DELTA_KEY to -config.stepAmount)))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "-${config.stepAmount}",
                        style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(999.dp)
                        .background(ColorProvider(accentColor))
                        .clickable(actionRunCallback<AdjustGroupGoalAction>(actionParametersOf(GOAL_DELTA_KEY to config.stepAmount)))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+${config.stepAmount}",
                        style = TextStyle(color = ColorProvider(style.palette.onAccentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
