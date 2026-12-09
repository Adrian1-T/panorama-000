package com.panorama.widgets.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun receiverClassForWidgetType(type: WidgetType): Class<*> = when (type) {
    WidgetType.COUNTDOWN -> CountdownWidgetReceiver::class.java
    WidgetType.HABIT -> HabitWidgetReceiver::class.java
    WidgetType.WATER -> WaterWidgetReceiver::class.java
    WidgetType.POMODORO -> PomodoroWidgetReceiver::class.java
    WidgetType.TODO -> TodoWidgetReceiver::class.java
    WidgetType.DAY_SUMMARY -> DaySummaryWidgetReceiver::class.java
    WidgetType.DEVICE_STATUS -> DeviceStatusWidgetReceiver::class.java
    WidgetType.MOOD_QUOTE -> MoodQuoteWidgetReceiver::class.java
    WidgetType.GROUP_MOOD -> GroupMoodWidgetReceiver::class.java
    WidgetType.GROUP_NOTE -> GroupNoteWidgetReceiver::class.java
    WidgetType.GROUP_LIST -> GroupListWidgetReceiver::class.java
    WidgetType.GROUP_GOAL -> GroupGoalWidgetReceiver::class.java
    WidgetType.SLEEP -> SleepWidgetReceiver::class.java
    WidgetType.MEMORY_GALLERY -> MemoryGalleryWidgetReceiver::class.java
    WidgetType.GROUP_PING -> GroupPingWidgetReceiver::class.java
    WidgetType.GROUP_QUESTION -> GroupQuestionWidgetReceiver::class.java
}

abstract class BasePanoramaWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = WidgetsRepository(context.applicationContext)
                appWidgetIds.forEach { id ->
                    if (id > 0) repo.deleteWidgetInstance(id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PinWidgetCallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val typeId = intent.getStringExtra(EXTRA_WIDGET_TYPE)
        val sourceWidgetId = intent.getIntExtra(EXTRA_SOURCE_WIDGET_ID, 0)
        val type = WidgetType.entries.find { it.id == typeId } ?: return
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || appWidgetId <= 0) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetsRepository(context.applicationContext).cloneWidgetToInstance(
                    type = type,
                    sourceWidgetId = sourceWidgetId,
                    newWidgetId = appWidgetId
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_TYPE = "panorama_widget_type"
        const val EXTRA_SOURCE_WIDGET_ID = "panorama_source_widget_id"
    }
}
