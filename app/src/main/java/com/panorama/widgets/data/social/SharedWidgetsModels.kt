package com.panorama.widgets.data.social

import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.DayEventItem
import com.panorama.widgets.data.TodoItemData
import com.panorama.widgets.data.WaterDisplayUnit
import com.panorama.widgets.data.WidgetType
import org.json.JSONArray
import org.json.JSONObject

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val friendCode: String = "",
    val photoUrl: String = ""
)

data class FriendRequestDoc(
    val id: String = "",
    val pairIds: List<String> = emptyList(),
    val fromUid: String = "",
    val fromName: String = "",
    val fromCode: String = "",
    val toUid: String = "",
    val toName: String = "",
    val toCode: String = "",
    val status: String = "pending"
) {
    fun otherUid(myUid: String): String = if (fromUid == myUid) toUid else fromUid
    fun otherName(myUid: String): String = if (fromUid == myUid) toName else fromName
    fun otherCode(myUid: String): String = if (fromUid == myUid) toCode else fromCode
}

data class FriendSummary(
    val uid: String,
    val displayName: String,
    val friendCode: String
)

data class SharedWidgetInviteDoc(
    val id: String = "",
    val sharedId: String = "",
    val widgetType: String = "",
    val widgetTitle: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val status: String = "pending"
)

data class SharedWidgetDoc(
    val sharedId: String = "",
    val ownerUid: String = "",
    val widgetType: String = "",
    val title: String = "",
    val memberUids: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val payloadJson: String = "{}",
    val updatedByUid: String = "",
    val updatedByName: String = ""
)

data class SocialUiState(
    val isSignedIn: Boolean = false,
    val profile: UserProfile? = null,
    val friends: List<FriendSummary> = emptyList(),
    val incomingFriendRequests: List<FriendRequestDoc> = emptyList(),
    val outgoingFriendRequests: List<FriendRequestDoc> = emptyList(),
    val pendingWidgetInvites: List<SharedWidgetInviteDoc> = emptyList(),
    val sharedWidgets: List<SharedWidgetDoc> = emptyList()
)

object SharedPayloadCodec {

    fun displayTitle(type: WidgetType, state: AllWidgetsState): String = when (type) {
        WidgetType.COUNTDOWN -> state.countdown.title.ifBlank { type.title }
        WidgetType.HABIT -> state.habit.title.ifBlank { type.title }
        WidgetType.WATER -> type.title
        WidgetType.TODO -> state.todo.title.ifBlank { type.title }
        WidgetType.DAY_SUMMARY -> state.daySummary.events.firstOrNull()?.title?.ifBlank { type.title } ?: type.title
        WidgetType.MOOD_QUOTE -> state.moodQuote.activeQuote.take(28).ifBlank { type.title }
        WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> type.title
    }

    fun encodeFromState(type: WidgetType, state: AllWidgetsState): String {
        val obj = JSONObject()
        when (type) {
            WidgetType.COUNTDOWN -> {
                val c = state.countdown
                obj.put("title", c.title)
                obj.put("emoji", c.emoji)
                obj.put("targetDateEpochDay", c.targetDateEpochDay)
                obj.put("startDateEpochDay", c.startDateEpochDay)
            }
            WidgetType.HABIT -> {
                val h = state.habit
                obj.put("title", h.title)
                obj.put("emoji", h.emoji)
                obj.put("historyBits", h.historyBits)
            }
            WidgetType.WATER -> {
                val w = state.water
                obj.put("currentMl", w.currentMl)
                obj.put("goalMl", w.goalMl)
                obj.put("stepMl", w.stepMl)
                obj.put("displayUnit", w.displayUnit.id)
                obj.put("lastWaterEpochDay", w.lastWaterEpochDay)
            }
            WidgetType.TODO -> {
                val t = state.todo
                obj.put("title", t.title)
                val arr = JSONArray()
                t.items.forEach { item ->
                    arr.put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("text", item.text)
                            put("done", item.done)
                        }
                    )
                }
                obj.put("items", arr)
            }
            WidgetType.DAY_SUMMARY -> {
                val d = state.daySummary
                val arr = JSONArray()
                d.events.forEach { ev ->
                    arr.put(
                        JSONObject().apply {
                            put("id", ev.id)
                            put("title", ev.title)
                            put("place", ev.place)
                            put("done", ev.done)
                        }
                    )
                }
                obj.put("events", arr)
            }
            WidgetType.MOOD_QUOTE -> {
                val m = state.moodQuote
                val qArr = JSONArray().apply { m.quotes.forEach { put(it) } }
                val mArr = JSONArray().apply { m.moods.forEach { put(it) } }
                obj.put("quotes", qArr)
                obj.put("currentQuoteIndex", m.currentQuoteIndex)
                obj.put("moods", mArr)
                obj.put("selectedMood", m.selectedMood)
            }
            WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> Unit
        }
        return obj.toString()
    }

    fun applyPayloadToState(
        type: WidgetType,
        payloadJson: String,
        sharedId: String,
        localBase: AllWidgetsState
    ): AllWidgetsState {
        return try {
            val obj = JSONObject(payloadJson)
            when (type) {
                WidgetType.COUNTDOWN -> localBase.copy(
                    countdown = localBase.countdown.copy(
                        title = obj.optString("title", localBase.countdown.title),
                        emoji = obj.optString("emoji", localBase.countdown.emoji),
                        targetDateEpochDay = obj.optLong("targetDateEpochDay", localBase.countdown.targetDateEpochDay),
                        startDateEpochDay = obj.optLong("startDateEpochDay", localBase.countdown.startDateEpochDay),
                        sharedId = sharedId
                    )
                )
                WidgetType.HABIT -> localBase.copy(
                    habit = localBase.habit.copy(
                        title = obj.optString("title", localBase.habit.title),
                        emoji = obj.optString("emoji", localBase.habit.emoji),
                        historyBits = obj.optString("historyBits", localBase.habit.historyBits),
                        sharedId = sharedId
                    )
                )
                WidgetType.WATER -> localBase.copy(
                    water = localBase.water.copy(
                        currentMl = obj.optInt("currentMl", localBase.water.currentMl),
                        goalMl = obj.optInt("goalMl", localBase.water.goalMl),
                        stepMl = obj.optInt("stepMl", localBase.water.stepMl),
                        displayUnit = WaterDisplayUnit.fromId(obj.optString("displayUnit", localBase.water.displayUnit.id)),
                        lastWaterEpochDay = obj.optLong("lastWaterEpochDay", localBase.water.lastWaterEpochDay),
                        sharedId = sharedId
                    )
                )
                WidgetType.TODO -> {
                    val arr = obj.optJSONArray("items")
                    val items = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            TodoItemData(
                                id = o.optString("id", i.toString()),
                                text = o.optString("text", "Tarea"),
                                done = o.optBoolean("done", false)
                            )
                        }
                    } else localBase.todo.items
                    localBase.copy(
                        todo = localBase.todo.copy(
                            title = obj.optString("title", localBase.todo.title),
                            items = items,
                            sharedId = sharedId
                        )
                    )
                }
                WidgetType.DAY_SUMMARY -> {
                    val arr = obj.optJSONArray("events")
                    val events = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            DayEventItem(
                                id = o.optString("id", i.toString()),
                                title = o.optString("title", "Evento"),
                                place = o.optString("place", ""),
                                done = o.optBoolean("done", false)
                            )
                        }
                    } else localBase.daySummary.events
                    localBase.copy(
                        daySummary = localBase.daySummary.copy(
                            events = events,
                            sharedId = sharedId
                        )
                    )
                }
                WidgetType.MOOD_QUOTE -> {
                    val qArr = obj.optJSONArray("quotes")
                    val quotes = if (qArr != null && qArr.length() > 0) {
                        List(qArr.length()) { i -> qArr.getString(i) }.filter { it.isNotBlank() }
                    } else localBase.moodQuote.quotes
                    val mArr = obj.optJSONArray("moods")
                    val moods = if (mArr != null && mArr.length() > 0) {
                        List(mArr.length()) { i -> mArr.getString(i) }.filter { it.isNotBlank() }
                    } else localBase.moodQuote.moods
                    localBase.copy(
                        moodQuote = localBase.moodQuote.copy(
                            quotes = quotes.ifEmpty { localBase.moodQuote.quotes },
                            currentQuoteIndex = obj.optInt("currentQuoteIndex", localBase.moodQuote.currentQuoteIndex),
                            moods = moods.ifEmpty { localBase.moodQuote.moods },
                            selectedMood = obj.optString("selectedMood", localBase.moodQuote.selectedMood),
                            sharedId = sharedId
                        )
                    )
                }
                WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> localBase
            }
        } catch (_: Exception) {
            localBase
        }
    }
}
