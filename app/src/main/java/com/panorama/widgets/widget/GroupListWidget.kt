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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.GroupListConfig
import com.panorama.widgets.data.GroupListMode
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

private val GROUP_LIST_ITEM_ID_KEY = ActionParameters.Key<String>("group_list_item_id")

class GroupListWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 140.dp), DpSize(240.dp, 240.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_LIST, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupListGlanceContent(state.groupList, clickAction)
        }
    }
}

class GroupListWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupListWidget()
}

class ToggleGroupListItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val targetId = parameters[GROUP_LIST_ITEM_ID_KEY] ?: return
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).groupList
        val updated = current.copy(
            items = current.items.map { if (it.id == targetId) it.copy(done = !it.done) else it }
        )
        repo.saveGroupList(updated, widgetId = appWidgetId, refresh = false, syncToCloud = true)
        GroupListWidget().update(context, glanceId)
    }
}

@Composable
private fun GroupListGlanceContent(config: GroupListConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val modeIcon = if (config.mode == GroupListMode.SHOPPING) "🛒 " else "👥 "

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(clickAction)
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$modeIcon${config.title}",
                    modifier = GlanceModifier.defaultWeight(),
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${config.doneCount}/${config.items.size}",
                    style = TextStyle(color = ColorProvider(accentColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
            }

            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(
                    items = config.items,
                    itemId = { it.id.hashCode().toLong() }
                ) { item ->
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(10.dp)
                                .background(ColorProvider(style.palette.surfaceVariantColor))
                                .clickable(
                                    actionRunCallback<ToggleGroupListItemAction>(
                                        actionParametersOf(GROUP_LIST_ITEM_ID_KEY to item.id)
                                    )
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .width(18.dp)
                                    .height(18.dp)
                                    .cornerRadius(5.dp)
                                    .background(
                                        ColorProvider(
                                            if (item.done) accentColor
                                            else style.palette.surfaceColor
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.done) {
                                    Text(
                                        text = "✓",
                                        style = TextStyle(
                                            color = ColorProvider(style.palette.onAccentColor),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = item.text,
                                    maxLines = 2,
                                    style = TextStyle(
                                        color = ColorProvider(style.palette.onSurfaceColor),
                                        fontSize = 12.sp,
                                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                if (item.addedByName.isNotBlank()) {
                                    Text(
                                        text = item.addedByName.substringBefore(" "),
                                        maxLines = 1,
                                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 9.5.sp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }
    }
}
