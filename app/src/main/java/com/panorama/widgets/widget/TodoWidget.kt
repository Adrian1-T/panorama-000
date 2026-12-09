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
import com.panorama.widgets.data.TodoConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

private val TODO_ID_KEY = ActionParameters.Key<String>("todo_item_id")

class TodoWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 140.dp), DpSize(240.dp, 240.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.TODO, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            TodoGlanceContent(state.todo, clickAction)
        }
    }
}

class TodoWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()
}

class ToggleTodoItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val targetId = parameters[TODO_ID_KEY] ?: return
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).todo
        val updated = current.copy(
            items = current.items.map { if (it.id == targetId) it.copy(done = !it.done) else it }
        )
        repo.saveTodo(updated, widgetId = appWidgetId, refresh = false)
        TodoWidget().update(context, glanceId)
    }
}

@Composable
private fun TodoGlanceContent(config: TodoConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val accentColor = style.effectiveAccentColor()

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
                    text = config.title,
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
                                .clickable(actionRunCallback<ToggleTodoItemAction>(actionParametersOf(TODO_ID_KEY to item.id)))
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
                                        style = TextStyle(color = ColorProvider(style.palette.onAccentColor), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = item.text,
                                maxLines = 2,
                                style = TextStyle(
                                    color = ColorProvider(style.palette.onSurfaceColor),
                                    fontSize = 12.sp,
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                )
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                }
            }
        }
    }
}
