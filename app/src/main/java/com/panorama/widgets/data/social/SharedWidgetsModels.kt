package com.panorama.widgets.data.social

import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.DailyQuestionAnswer
import com.panorama.widgets.data.DailyQuestionBank
import com.panorama.widgets.data.DailyQuestionDay
import com.panorama.widgets.data.GroupGoalConfig
import com.panorama.widgets.data.GroupListConfig
import com.panorama.widgets.data.GroupListItemData
import com.panorama.widgets.data.GroupListMode
import com.panorama.widgets.data.GroupMoodConfig
import com.panorama.widgets.data.GroupMoodMemberEntry
import com.panorama.widgets.data.GroupNoteConfig
import com.panorama.widgets.data.GroupNoteHistoryItem
import com.panorama.widgets.data.GroupPingConfig
import com.panorama.widgets.data.GroupPingEvent
import com.panorama.widgets.data.GroupQuestionConfig
import com.panorama.widgets.data.MemoryGalleryConfig
import com.panorama.widgets.data.MemoryPhotoItem
import com.panorama.widgets.data.PingEffectType
import com.panorama.widgets.data.SleepConfig
import com.panorama.widgets.data.SleepRecord
import com.panorama.widgets.data.SleepWakeGap
import com.panorama.widgets.data.WidgetType
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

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
        WidgetType.GROUP_MOOD -> state.groupMood.title.ifBlank { type.title }
        WidgetType.GROUP_NOTE -> state.groupNote.title.ifBlank { type.title }
        WidgetType.GROUP_LIST -> state.groupList.title.ifBlank { type.title }
        WidgetType.GROUP_GOAL -> state.groupGoal.title.ifBlank { type.title }
        WidgetType.SLEEP -> state.sleep.title.ifBlank { type.title }
        WidgetType.MEMORY_GALLERY -> state.memoryGallery.title.ifBlank { type.title }
        WidgetType.GROUP_PING -> state.groupPing.title.ifBlank { type.title }
        WidgetType.GROUP_QUESTION -> state.groupQuestion.title.ifBlank { type.title }
        else -> type.title
    }

    fun encodeFromState(
        type: WidgetType,
        state: AllWidgetsState,
        actorUid: String = "",
        actorName: String = ""
    ): String {
        val obj = JSONObject()
        when (type) {
            WidgetType.GROUP_MOOD -> {
                val gm = state.groupMood
                obj.put("title", gm.title.ifBlank { "Ánimo del grupo" })
                val merged = gm.entries.associateBy { it.uid }.toMutableMap()
                if (actorUid.isNotBlank()) {
                    val prev = merged[actorUid]
                    val normalizedMood = CuteMoodCatalog.normalizeId(gm.myMoodId)
                    val changed = prev == null ||
                        prev.moodId != normalizedMood ||
                        prev.statusText != gm.myStatusText.trim()
                    merged[actorUid] = GroupMoodMemberEntry(
                        uid = actorUid,
                        name = actorName.ifBlank { prev?.name ?: "Tú" },
                        moodId = normalizedMood,
                        statusText = gm.myStatusText.trim(),
                        updatedAtMs = if (changed) System.currentTimeMillis() else prev!!.updatedAtMs
                    )
                }
                val arr = JSONArray()
                merged.values.sortedByDescending { it.updatedAtMs }.forEach { entry ->
                    arr.put(
                        JSONObject().apply {
                            put("uid", entry.uid)
                            put("name", entry.name)
                            put("moodId", CuteMoodCatalog.normalizeId(entry.moodId))
                            put("statusText", entry.statusText)
                            put("updatedAtMs", entry.updatedAtMs)
                        }
                    )
                }
                obj.put("entries", arr)
            }

            WidgetType.GROUP_NOTE -> {
                val gn = state.groupNote
                obj.put("title", gn.title.ifBlank { "Pizarrón" })
                obj.put("currentText", gn.currentText)
                obj.put("authorUid", gn.authorUid.ifBlank { actorUid })
                obj.put("authorName", gn.authorName.ifBlank { actorName.ifBlank { "Tú" } })
                obj.put("updatedAtMs", gn.updatedAtMs)
                val arr = JSONArray()
                gn.history.sortedByDescending { it.createdAtMs }.take(45).forEach { h ->
                    arr.put(
                        JSONObject().apply {
                            put("id", h.id)
                            put("authorUid", h.authorUid)
                            put("authorName", h.authorName)
                            put("text", h.text)
                            put("createdAtMs", h.createdAtMs)
                        }
                    )
                }
                obj.put("history", arr)
            }

            WidgetType.GROUP_LIST -> {
                val gl = state.groupList
                obj.put("title", gl.title.ifBlank { "Lista compartida" })
                obj.put("mode", gl.mode.id)
                val arr = JSONArray()
                gl.items.take(80).forEach { item ->
                    arr.put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("text", item.text)
                            put("done", item.done)
                            put("addedByName", item.addedByName)
                        }
                    )
                }
                obj.put("items", arr)
            }

            WidgetType.GROUP_GOAL -> {
                val gg = state.groupGoal
                obj.put("title", gg.title.ifBlank { "Meta del equipo" })
                obj.put("emoji", gg.emoji.ifBlank { "🎯" })
                obj.put("unit", gg.unit.ifBlank { "pts" })
                obj.put("targetValue", gg.targetValue.coerceAtLeast(1))
                obj.put("stepAmount", gg.stepAmount.coerceAtLeast(1))
                val contrib = gg.contributions.toMutableMap()
                val names = gg.contributorNames.toMutableMap()
                if (actorUid.isNotBlank() && contrib.containsKey("local")) {
                    val localVal = contrib.remove("local") ?: 0
                    names.remove("local")
                    contrib[actorUid] = (contrib[actorUid] ?: 0) + localVal
                    names[actorUid] = actorName.ifBlank { "Tú" }
                }
                val cObj = JSONObject()
                contrib.forEach { (k, v) -> cObj.put(k, v.coerceAtLeast(0)) }
                val nObj = JSONObject()
                names.forEach { (k, v) -> nObj.put(k, v) }
                obj.put("contributions", cObj)
                obj.put("contributorNames", nObj)
            }

            WidgetType.SLEEP -> {
                val sl = state.sleep
                obj.put("title", sl.title.ifBlank { "Control de sueño" })
                obj.put("goalHours", sl.goalHours.toDouble())
                val arr = JSONArray()
                sl.records.sortedByDescending { it.epochDay }.take(90).forEach { rec ->
                    val effectiveUid = if (rec.uid == "local" && actorUid.isNotBlank()) actorUid else rec.uid
                    val effectiveName = if (rec.uid == "local" && actorName.isNotBlank()) actorName else rec.name
                    val pArr = JSONArray()
                    rec.pauses.forEach { g ->
                        pArr.put(JSONObject().apply { put("startMs", g.startMs); put("endMs", g.endMs) })
                    }
                    arr.put(
                        JSONObject().apply {
                            put("epochDay", rec.epochDay)
                            put("bedTimeMs", rec.bedTimeMs)
                            put("wakeTimeMs", rec.wakeTimeMs)
                            put("pauses", pArr)
                            put("autoDetected", rec.autoDetected)
                            put("uid", effectiveUid)
                            put("name", effectiveName)
                        }
                    )
                }
                obj.put("records", arr)
            }

            WidgetType.MEMORY_GALLERY -> {
                val mg = state.memoryGallery
                obj.put("title", mg.title.ifBlank { "Recuerdos" })
                val arr = JSONArray()
                mg.photos.sortedByDescending { it.createdAtMs }.take(10).forEach { p ->
                    arr.put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("caption", p.caption)
                            put("dateLabel", p.dateLabel)
                            put("createdAtMs", p.createdAtMs)
                            put("imageBase64", p.imageBase64)
                            put("authorName", p.authorName)
                        }
                    )
                }
                obj.put("photos", arr)
            }

            WidgetType.GROUP_PING -> {
                val gp = state.groupPing
                obj.put("title", gp.title.ifBlank { "Toque rápido" })
                val arr = JSONArray()
                gp.events.sortedByDescending { it.timestampMs }.take(60).forEach { e ->
                    arr.put(
                        JSONObject().apply {
                            put("id", e.id)
                            put("fromUid", e.fromUid)
                            put("fromName", e.fromName)
                            put("toUid", e.toUid)
                            put("toName", e.toName)
                            put("effectId", e.effectId)
                            put("timestampMs", e.timestampMs)
                        }
                    )
                }
                obj.put("events", arr)
            }

            WidgetType.GROUP_QUESTION -> {
                val gq = state.groupQuestion
                obj.put("title", gq.title.ifBlank { "Pregunta del día" })
                val arr = JSONArray()
                gq.days.sortedByDescending { it.epochDay }.take(45).forEach { d ->
                    val aArr = JSONArray()
                    d.answers.forEach { ans ->
                        aArr.put(
                            JSONObject().apply {
                                put("uid", ans.uid)
                                put("name", ans.name)
                                put("answer", ans.answer)
                                put("updatedAtMs", ans.updatedAtMs)
                            }
                        )
                    }
                    arr.put(
                        JSONObject().apply {
                            put("epochDay", d.epochDay)
                            put("question", d.question)
                            put("answers", aArr)
                        }
                    )
                }
                obj.put("days", arr)
            }

            else -> Unit
        }
        return obj.toString()
    }

    fun mergeForConcurrentPush(
        type: WidgetType,
        existingPayloadJson: String,
        incomingState: AllWidgetsState,
        actorUid: String,
        actorName: String
    ): String {
        val existingBase = applyPayloadToState(
            type = type,
            payloadJson = existingPayloadJson,
            sharedId = "",
            localBase = AllWidgetsState(),
            currentUid = actorUid
        )
        return when (type) {
            WidgetType.GROUP_MOOD -> {
                val mergedEntries = existingBase.groupMood.entries.associateBy { it.uid }.toMutableMap()
                val normalizedMood = CuteMoodCatalog.normalizeId(incomingState.groupMood.myMoodId)
                mergedEntries[actorUid] = GroupMoodMemberEntry(
                    uid = actorUid,
                    name = actorName.ifBlank { "Tú" },
                    moodId = normalizedMood,
                    statusText = incomingState.groupMood.myStatusText.trim(),
                    updatedAtMs = System.currentTimeMillis()
                )
                val mergedState = incomingState.copy(
                    groupMood = incomingState.groupMood.copy(
                        entries = mergedEntries.values.sortedByDescending { it.updatedAtMs }
                    )
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.GROUP_NOTE -> {
                val unionHistory = (existingBase.groupNote.history + incomingState.groupNote.history)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAtMs }
                    .take(45)
                val mergedState = incomingState.copy(
                    groupNote = incomingState.groupNote.copy(history = unionHistory)
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.GROUP_GOAL -> {
                val existingContrib = existingBase.groupGoal.contributions.toMutableMap()
                val existingNames = existingBase.groupGoal.contributorNames.toMutableMap()
                val incomingMyVal = incomingState.groupGoal.contributions[actorUid]
                    ?: incomingState.groupGoal.contributions["local"]
                if (incomingMyVal != null) {
                    existingContrib[actorUid] = incomingMyVal.coerceAtLeast(0)
                    existingNames[actorUid] = actorName.ifBlank { "Tú" }
                }
                existingContrib.remove("local")
                existingNames.remove("local")
                val mergedState = incomingState.copy(
                    groupGoal = incomingState.groupGoal.copy(
                        contributions = existingContrib,
                        contributorNames = existingNames
                    )
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.SLEEP -> {
                val byKey = existingBase.sleep.records.associateBy { "${it.uid}_${it.epochDay}" }.toMutableMap()
                incomingState.sleep.records.forEach { rec ->
                    val effectiveUid = if (rec.uid == "local") actorUid else rec.uid
                    val effectiveName = if (rec.uid == "local") actorName else rec.name
                    if (effectiveUid == actorUid) {
                        byKey["${effectiveUid}_${rec.epochDay}"] = rec.copy(uid = effectiveUid, name = effectiveName)
                    }
                }
                val mergedState = incomingState.copy(
                    sleep = incomingState.sleep.copy(records = byKey.values.sortedByDescending { it.epochDay }.take(90))
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.MEMORY_GALLERY -> {
                val unionPhotos = (incomingState.memoryGallery.photos + existingBase.memoryGallery.photos)
                    .filter { it.imageBase64.isNotBlank() }
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAtMs }
                    .take(10)
                val mergedState = incomingState.copy(
                    memoryGallery = incomingState.memoryGallery.copy(photos = unionPhotos)
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.GROUP_PING -> {
                val unionEvents = (incomingState.groupPing.events + existingBase.groupPing.events)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestampMs }
                    .take(60)
                val mergedState = incomingState.copy(
                    groupPing = incomingState.groupPing.copy(events = unionEvents)
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            WidgetType.GROUP_QUESTION -> {
                val dayMap = existingBase.groupQuestion.days.associateBy { it.epochDay }.toMutableMap()
                incomingState.groupQuestion.days.forEach { incDay ->
                    val prevDay = dayMap[incDay.epochDay]
                    if (prevDay == null) {
                        dayMap[incDay.epochDay] = incDay
                    } else {
                        val mergedAns = prevDay.answers.associateBy { it.uid }.toMutableMap()
                        incDay.answers.forEach { ans ->
                            val uidKey = if (ans.uid == "local") actorUid else ans.uid
                            val nameVal = if (ans.uid == "local") actorName else ans.name
                            if (uidKey == actorUid) {
                                mergedAns[uidKey] = ans.copy(uid = uidKey, name = nameVal)
                            }
                        }
                        dayMap[incDay.epochDay] = prevDay.copy(
                            question = prevDay.question.ifBlank { incDay.question },
                            answers = mergedAns.values.sortedByDescending { it.updatedAtMs }
                        )
                    }
                }
                val mergedState = incomingState.copy(
                    groupQuestion = incomingState.groupQuestion.copy(
                        days = dayMap.values.sortedByDescending { it.epochDay }.take(45)
                    )
                )
                encodeFromState(type, mergedState, actorUid, actorName)
            }

            else -> encodeFromState(type, incomingState, actorUid, actorName)
        }
    }

    fun applyPayloadToState(
        type: WidgetType,
        payloadJson: String,
        sharedId: String,
        localBase: AllWidgetsState,
        currentUid: String = "",
        memberNames: Map<String, String> = emptyMap()
    ): AllWidgetsState {
        return try {
            val obj = JSONObject(payloadJson)
            when (type) {
                WidgetType.GROUP_MOOD -> {
                    val arr = obj.optJSONArray("entries")
                    val entries = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            GroupMoodMemberEntry(
                                uid = o.optString("uid", ""),
                                name = o.optString("name", "Amigo"),
                                moodId = CuteMoodCatalog.normalizeId(o.optString("moodId", "cute_01")),
                                statusText = o.optString("statusText", ""),
                                updatedAtMs = o.optLong("updatedAtMs", 0L)
                            )
                        }.filter { it.uid.isNotBlank() }
                    } else localBase.groupMood.entries
                    val myEntry = if (currentUid.isNotBlank()) entries.find { it.uid == currentUid } else null
                    localBase.copy(
                        groupMood = localBase.groupMood.copy(
                            title = obj.optString("title", localBase.groupMood.title),
                            myMoodId = myEntry?.moodId ?: localBase.groupMood.myMoodId,
                            myStatusText = myEntry?.statusText ?: localBase.groupMood.myStatusText,
                            entries = entries,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.GROUP_NOTE -> {
                    val hArr = obj.optJSONArray("history")
                    val history = if (hArr != null) {
                        List(hArr.length()) { i ->
                            val o = hArr.getJSONObject(i)
                            GroupNoteHistoryItem(
                                id = o.optString("id", i.toString()),
                                authorUid = o.optString("authorUid", ""),
                                authorName = o.optString("authorName", "Amigo"),
                                text = o.optString("text", ""),
                                createdAtMs = o.optLong("createdAtMs", 0L)
                            )
                        }.filter { it.text.isNotBlank() }
                    } else localBase.groupNote.history
                    localBase.copy(
                        groupNote = localBase.groupNote.copy(
                            title = obj.optString("title", localBase.groupNote.title),
                            currentText = obj.optString("currentText", localBase.groupNote.currentText),
                            authorUid = obj.optString("authorUid", localBase.groupNote.authorUid),
                            authorName = obj.optString("authorName", localBase.groupNote.authorName),
                            updatedAtMs = obj.optLong("updatedAtMs", localBase.groupNote.updatedAtMs),
                            history = history,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.GROUP_LIST -> {
                    val arr = obj.optJSONArray("items")
                    val items = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            GroupListItemData(
                                id = o.optString("id", i.toString()),
                                text = o.optString("text", "Ítem"),
                                done = o.optBoolean("done", false),
                                addedByName = o.optString("addedByName", "")
                            )
                        }
                    } else localBase.groupList.items
                    localBase.copy(
                        groupList = localBase.groupList.copy(
                            title = obj.optString("title", localBase.groupList.title),
                            mode = GroupListMode.fromId(obj.optString("mode", localBase.groupList.mode.id)),
                            items = items,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.GROUP_GOAL -> {
                    val cObj = obj.optJSONObject("contributions")
                    val contributions = if (cObj != null) {
                        buildMap {
                            val keys = cObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, cObj.optInt(k, 0).coerceAtLeast(0))
                            }
                        }
                    } else localBase.groupGoal.contributions

                    val nObj = obj.optJSONObject("contributorNames")
                    val names = if (nObj != null) {
                        buildMap {
                            val keys = nObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, nObj.optString(k, "Amigo"))
                            }
                        }
                    } else localBase.groupGoal.contributorNames

                    localBase.copy(
                        groupGoal = localBase.groupGoal.copy(
                            title = obj.optString("title", localBase.groupGoal.title),
                            emoji = obj.optString("emoji", localBase.groupGoal.emoji),
                            unit = obj.optString("unit", localBase.groupGoal.unit),
                            targetValue = obj.optInt("targetValue", localBase.groupGoal.targetValue).coerceAtLeast(1),
                            stepAmount = obj.optInt("stepAmount", localBase.groupGoal.stepAmount).coerceAtLeast(1),
                            contributions = contributions,
                            contributorNames = names,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.SLEEP -> {
                    val arr = obj.optJSONArray("records")
                    val cloudRecs = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            val pArr = o.optJSONArray("pauses")
                            val pauses = if (pArr != null) {
                                List(pArr.length()) { j ->
                                    val po = pArr.getJSONObject(j)
                                    SleepWakeGap(po.optLong("startMs", 0L), po.optLong("endMs", 0L))
                                }
                            } else emptyList()
                            SleepRecord(
                                epochDay = o.optLong("epochDay", 0L),
                                bedTimeMs = o.optLong("bedTimeMs", 0L),
                                wakeTimeMs = o.optLong("wakeTimeMs", 0L),
                                pauses = pauses,
                                autoDetected = o.optBoolean("autoDetected", false),
                                uid = o.optString("uid", "local"),
                                name = o.optString("name", "Amigo")
                            )
                        }.filter { it.epochDay > 0L && it.wakeTimeMs > it.bedTimeMs }
                    } else emptyList()
                    val byKey = localBase.sleep.records.associateBy { "${it.uid}_${it.epochDay}" }.toMutableMap()
                    cloudRecs.forEach { byKey["${it.uid}_${it.epochDay}"] = it }
                    localBase.copy(
                        sleep = localBase.sleep.copy(
                            title = obj.optString("title", localBase.sleep.title),
                            goalHours = obj.optDouble("goalHours", localBase.sleep.goalHours.toDouble()).toFloat(),
                            records = byKey.values.sortedByDescending { it.epochDay }.take(90),
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.MEMORY_GALLERY -> {
                    val existingLocalById = localBase.memoryGallery.photos.associateBy { it.id }
                    val arr = obj.optJSONArray("photos")
                    val photos = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            val id = o.optString("id", i.toString())
                            MemoryPhotoItem(
                                id = id,
                                caption = o.optString("caption", ""),
                                dateLabel = o.optString("dateLabel", ""),
                                createdAtMs = o.optLong("createdAtMs", 0L),
                                localImagePath = existingLocalById[id]?.localImagePath.orEmpty(),
                                imageBase64 = o.optString("imageBase64", ""),
                                authorName = o.optString("authorName", "Amigo")
                            )
                        }
                    } else localBase.memoryGallery.photos
                    localBase.copy(
                        memoryGallery = localBase.memoryGallery.copy(
                            title = obj.optString("title", localBase.memoryGallery.title),
                            photos = photos,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.GROUP_PING -> {
                    val arr = obj.optJSONArray("events")
                    val events = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            GroupPingEvent(
                                id = o.optString("id", i.toString()),
                                fromUid = o.optString("fromUid", ""),
                                fromName = o.optString("fromName", "Amigo"),
                                toUid = o.optString("toUid", ""),
                                toName = o.optString("toName", "Amigo"),
                                effectId = PingEffectType.fromId(o.optString("effectId", "sakura")).id,
                                timestampMs = o.optLong("timestampMs", 0L)
                            )
                        }
                    } else localBase.groupPing.events
                    localBase.copy(
                        groupPing = localBase.groupPing.copy(
                            title = obj.optString("title", localBase.groupPing.title),
                            memberNames = if (memberNames.isNotEmpty()) memberNames else localBase.groupPing.memberNames,
                            events = events,
                            sharedId = sharedId
                        )
                    )
                }

                WidgetType.GROUP_QUESTION -> {
                    val arr = obj.optJSONArray("days")
                    val days = if (arr != null) {
                        List(arr.length()) { i ->
                            val o = arr.getJSONObject(i)
                            val aArr = o.optJSONArray("answers")
                            val answers = if (aArr != null) {
                                List(aArr.length()) { j ->
                                    val ao = aArr.getJSONObject(j)
                                    DailyQuestionAnswer(
                                        uid = ao.optString("uid", ""),
                                        name = ao.optString("name", "Amigo"),
                                        answer = ao.optString("answer", ""),
                                        updatedAtMs = ao.optLong("updatedAtMs", 0L)
                                    )
                                }.filter { it.answer.isNotBlank() }
                            } else emptyList()
                            val ep = o.optLong("epochDay", LocalDate.now().toEpochDay())
                            DailyQuestionDay(
                                epochDay = ep,
                                question = o.optString("question", DailyQuestionBank.questionFor(ep, sharedId)),
                                answers = answers
                            )
                        }
                    } else localBase.groupQuestion.days
                    localBase.copy(
                        groupQuestion = localBase.groupQuestion.copy(
                            title = obj.optString("title", localBase.groupQuestion.title),
                            days = days,
                            sharedId = sharedId
                        )
                    )
                }

                else -> localBase
            }
        } catch (_: Exception) {
            localBase
        }
    }

    fun decodeGroupMood(doc: SharedWidgetDoc, currentUid: String = ""): GroupMoodConfig =
        applyPayloadToState(
            type = WidgetType.GROUP_MOOD,
            payloadJson = doc.payloadJson,
            sharedId = doc.sharedId,
            localBase = AllWidgetsState(),
            currentUid = currentUid,
            memberNames = doc.memberNames
        ).groupMood

    fun decodeGroupNote(doc: SharedWidgetDoc): GroupNoteConfig =
        applyPayloadToState(
            type = WidgetType.GROUP_NOTE,
            payloadJson = doc.payloadJson,
            sharedId = doc.sharedId,
            localBase = AllWidgetsState(),
            memberNames = doc.memberNames
        ).groupNote
}
