package com.panorama.widgets.data.history

import org.json.JSONArray
import org.json.JSONObject

data class PomodoroLogEntry(
    val id: String,
    val timestampMs: Long,
    val durationMinutes: Int,
    val label: String
)

data class TodoDayLog(
    val epochDay: Long,
    val addedTexts: List<String> = emptyList(),
    val completedTexts: List<String> = emptyList()
)

data class DaySummaryDayLog(
    val epochDay: Long,
    val weatherEmoji: String = "☀️",
    val temperature: String = "22°C",
    val locationName: String = "",
    val addedEvents: List<String> = emptyList(),
    val completedEvents: List<String> = emptyList()
)

data class DeviceStatusLogEntry(
    val timestampMs: Long,
    val batteryPercent: Int,
    val freeStorageGb: Int,
    val totalStorageGb: Int,
    val isCharging: Boolean
)

data class GroupMoodLogEntry(
    val id: String,
    val sharedId: String,
    val timestampMs: Long,
    val epochDay: Long,
    val uid: String,
    val name: String,
    val moodId: String,
    val statusText: String
)

data class GroupListLogEntry(
    val id: String,
    val sharedId: String,
    val timestampMs: Long,
    val epochDay: Long,
    val actorName: String,
    val actionLabel: String,
    val itemText: String
)

data class GroupGoalLogEntry(
    val id: String,
    val sharedId: String,
    val timestampMs: Long,
    val epochDay: Long,
    val actorName: String,
    val delta: Int,
    val newTotal: Int,
    val unit: String
)

data class WidgetHistoryLogs(
    val pomodoroLogs: List<PomodoroLogEntry> = emptyList(),
    val todoDayLogs: List<TodoDayLog> = emptyList(),
    val daySummaryLogs: List<DaySummaryDayLog> = emptyList(),
    val deviceLogs: List<DeviceStatusLogEntry> = emptyList(),
    val groupMoodLogs: List<GroupMoodLogEntry> = emptyList(),
    val groupListLogs: List<GroupListLogEntry> = emptyList(),
    val groupGoalLogs: List<GroupGoalLogEntry> = emptyList()
) {
    companion object {
        fun fromJson(raw: String?): WidgetHistoryLogs {
            if (raw.isNullOrBlank()) return WidgetHistoryLogs()
            return try {
                val obj = JSONObject(raw)
                val pomoArr = obj.optJSONArray("pomodoroLogs")
                val pomo = if (pomoArr != null) {
                    List(pomoArr.length()) { i ->
                        val o = pomoArr.getJSONObject(i)
                        PomodoroLogEntry(
                            id = o.optString("id", i.toString()),
                            timestampMs = o.optLong("timestampMs", 0L),
                            durationMinutes = o.optInt("durationMinutes", 25),
                            label = o.optString("label", "Sesión")
                        )
                    }
                } else emptyList()

                val todoArr = obj.optJSONArray("todoDayLogs")
                val todo = if (todoArr != null) {
                    List(todoArr.length()) { i ->
                        val o = todoArr.getJSONObject(i)
                        TodoDayLog(
                            epochDay = o.optLong("epochDay", 0L),
                            addedTexts = readStringArray(o.optJSONArray("addedTexts")),
                            completedTexts = readStringArray(o.optJSONArray("completedTexts"))
                        )
                    }
                } else emptyList()

                val dayArr = obj.optJSONArray("daySummaryLogs")
                val day = if (dayArr != null) {
                    List(dayArr.length()) { i ->
                        val o = dayArr.getJSONObject(i)
                        DaySummaryDayLog(
                            epochDay = o.optLong("epochDay", 0L),
                            weatherEmoji = o.optString("weatherEmoji", "☀️"),
                            temperature = o.optString("temperature", "22°C"),
                            locationName = o.optString("locationName", ""),
                            addedEvents = readStringArray(o.optJSONArray("addedEvents")),
                            completedEvents = readStringArray(o.optJSONArray("completedEvents"))
                        )
                    }
                } else emptyList()

                val devArr = obj.optJSONArray("deviceLogs")
                val dev = if (devArr != null) {
                    List(devArr.length()) { i ->
                        val o = devArr.getJSONObject(i)
                        DeviceStatusLogEntry(
                            timestampMs = o.optLong("timestampMs", 0L),
                            batteryPercent = o.optInt("batteryPercent", 0),
                            freeStorageGb = o.optInt("freeStorageGb", 0),
                            totalStorageGb = o.optInt("totalStorageGb", 0),
                            isCharging = o.optBoolean("isCharging", false)
                        )
                    }
                } else emptyList()

                val gmArr = obj.optJSONArray("groupMoodLogs")
                val gm = if (gmArr != null) {
                    List(gmArr.length()) { i ->
                        val o = gmArr.getJSONObject(i)
                        GroupMoodLogEntry(
                            id = o.optString("id", i.toString()),
                            sharedId = o.optString("sharedId", ""),
                            timestampMs = o.optLong("timestampMs", 0L),
                            epochDay = o.optLong("epochDay", 0L),
                            uid = o.optString("uid", ""),
                            name = o.optString("name", "Amigo"),
                            moodId = o.optString("moodId", "cute_01"),
                            statusText = o.optString("statusText", "")
                        )
                    }
                } else emptyList()

                val glArr = obj.optJSONArray("groupListLogs")
                val gl = if (glArr != null) {
                    List(glArr.length()) { i ->
                        val o = glArr.getJSONObject(i)
                        GroupListLogEntry(
                            id = o.optString("id", i.toString()),
                            sharedId = o.optString("sharedId", ""),
                            timestampMs = o.optLong("timestampMs", 0L),
                            epochDay = o.optLong("epochDay", 0L),
                            actorName = o.optString("actorName", "Alguien"),
                            actionLabel = o.optString("actionLabel", "actualizó"),
                            itemText = o.optString("itemText", "")
                        )
                    }
                } else emptyList()

                val ggArr = obj.optJSONArray("groupGoalLogs")
                val gg = if (ggArr != null) {
                    List(ggArr.length()) { i ->
                        val o = ggArr.getJSONObject(i)
                        GroupGoalLogEntry(
                            id = o.optString("id", i.toString()),
                            sharedId = o.optString("sharedId", ""),
                            timestampMs = o.optLong("timestampMs", 0L),
                            epochDay = o.optLong("epochDay", 0L),
                            actorName = o.optString("actorName", "Alguien"),
                            delta = o.optInt("delta", 0),
                            newTotal = o.optInt("newTotal", 0),
                            unit = o.optString("unit", "pts")
                        )
                    }
                } else emptyList()

                WidgetHistoryLogs(
                    pomodoroLogs = pomo,
                    todoDayLogs = todo,
                    daySummaryLogs = day,
                    deviceLogs = dev,
                    groupMoodLogs = gm,
                    groupListLogs = gl,
                    groupGoalLogs = gg
                )
            } catch (_: Exception) {
                WidgetHistoryLogs()
            }
        }

        private fun readStringArray(arr: JSONArray?): List<String> =
            if (arr == null) emptyList() else List(arr.length()) { idx -> arr.optString(idx, "") }.filter { it.isNotBlank() }

        private fun writeStringArray(list: List<String>): JSONArray =
            JSONArray().apply { list.forEach { put(it) } }
    }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put(
            "pomodoroLogs",
            JSONArray().apply {
                pomodoroLogs.take(80).forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("timestampMs", e.timestampMs)
                        put("durationMinutes", e.durationMinutes)
                        put("label", e.label)
                    })
                }
            }
        )
        obj.put(
            "todoDayLogs",
            JSONArray().apply {
                todoDayLogs.take(60).forEach { d ->
                    put(JSONObject().apply {
                        put("epochDay", d.epochDay)
                        put("addedTexts", writeStringArray(d.addedTexts.take(40)))
                        put("completedTexts", writeStringArray(d.completedTexts.take(40)))
                    })
                }
            }
        )
        obj.put(
            "daySummaryLogs",
            JSONArray().apply {
                daySummaryLogs.take(60).forEach { d ->
                    put(JSONObject().apply {
                        put("epochDay", d.epochDay)
                        put("weatherEmoji", d.weatherEmoji)
                        put("temperature", d.temperature)
                        put("locationName", d.locationName)
                        put("addedEvents", writeStringArray(d.addedEvents.take(30)))
                        put("completedEvents", writeStringArray(d.completedEvents.take(30)))
                    })
                }
            }
        )
        obj.put(
            "deviceLogs",
            JSONArray().apply {
                deviceLogs.take(60).forEach { e ->
                    put(JSONObject().apply {
                        put("timestampMs", e.timestampMs)
                        put("batteryPercent", e.batteryPercent)
                        put("freeStorageGb", e.freeStorageGb)
                        put("totalStorageGb", e.totalStorageGb)
                        put("isCharging", e.isCharging)
                    })
                }
            }
        )
        obj.put(
            "groupMoodLogs",
            JSONArray().apply {
                groupMoodLogs.take(100).forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("sharedId", e.sharedId)
                        put("timestampMs", e.timestampMs)
                        put("epochDay", e.epochDay)
                        put("uid", e.uid)
                        put("name", e.name)
                        put("moodId", e.moodId)
                        put("statusText", e.statusText)
                    })
                }
            }
        )
        obj.put(
            "groupListLogs",
            JSONArray().apply {
                groupListLogs.take(100).forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("sharedId", e.sharedId)
                        put("timestampMs", e.timestampMs)
                        put("epochDay", e.epochDay)
                        put("actorName", e.actorName)
                        put("actionLabel", e.actionLabel)
                        put("itemText", e.itemText)
                    })
                }
            }
        )
        obj.put(
            "groupGoalLogs",
            JSONArray().apply {
                groupGoalLogs.take(100).forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("sharedId", e.sharedId)
                        put("timestampMs", e.timestampMs)
                        put("epochDay", e.epochDay)
                        put("actorName", e.actorName)
                        put("delta", e.delta)
                        put("newTotal", e.newTotal)
                        put("unit", e.unit)
                    })
                }
            }
        )
        return obj.toString()
    }
}
