package com.panorama.widgets.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.panorama.widgets.data.history.DailyHistoryEntity
import com.panorama.widgets.data.history.DaySummaryDayLog
import com.panorama.widgets.data.history.DeviceStatusLogEntry
import com.panorama.widgets.data.history.GroupGoalLogEntry
import com.panorama.widgets.data.history.GroupListLogEntry
import com.panorama.widgets.data.history.GroupMoodLogEntry
import com.panorama.widgets.data.history.PanoramaDatabase
import com.panorama.widgets.data.history.PomodoroLogEntry
import com.panorama.widgets.data.history.TodoDayLog
import com.panorama.widgets.data.history.WidgetHistoryLogs
import java.util.UUID
import com.panorama.widgets.data.sleep.SleepDetectorHelper
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.PingNotificationHelper
import com.panorama.widgets.data.social.SharedPayloadCodec
import com.panorama.widgets.data.social.SharedWidgetDoc
import com.panorama.widgets.data.weather.WeatherFetchResult
import com.panorama.widgets.data.weather.WeatherLocationService
import com.panorama.widgets.widget.CountdownWidget
import com.panorama.widgets.widget.DaySummaryWidget
import com.panorama.widgets.widget.DaySummaryWidgetReceiver
import com.panorama.widgets.widget.DeviceStatusWidget
import com.panorama.widgets.widget.GroupGoalWidget
import com.panorama.widgets.widget.GroupGoalWidgetReceiver
import com.panorama.widgets.widget.GroupListWidget
import com.panorama.widgets.widget.GroupListWidgetReceiver
import com.panorama.widgets.widget.GroupMoodWidget
import com.panorama.widgets.widget.GroupMoodWidgetReceiver
import com.panorama.widgets.widget.GroupNoteWidget
import com.panorama.widgets.widget.GroupNoteWidgetReceiver
import com.panorama.widgets.widget.GroupPingWidget
import com.panorama.widgets.widget.GroupPingWidgetReceiver
import com.panorama.widgets.widget.GroupQuestionWidget
import com.panorama.widgets.widget.GroupQuestionWidgetReceiver
import com.panorama.widgets.widget.HabitWidget
import com.panorama.widgets.widget.MemoryGalleryWidget
import com.panorama.widgets.widget.MemoryGalleryWidgetReceiver
import com.panorama.widgets.widget.MoodQuoteWidget
import com.panorama.widgets.widget.PomodoroWidget
import com.panorama.widgets.widget.SleepWidget
import com.panorama.widgets.widget.SleepWidgetReceiver
import com.panorama.widgets.widget.TodoWidget
import com.panorama.widgets.widget.WaterWidget
import com.panorama.widgets.widget.WidgetBitmapHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val Context.panoramaStore: DataStore<Preferences> by preferencesDataStore(name = "panorama_prefs")

class WidgetsRepository(private val context: Context) {

    private val historyDao by lazy { PanoramaDatabase.getInstance(context).dailyHistoryDao() }

    fun getFirstInstallEpochDay(): Long {
        val sp = context.getSharedPreferences("panorama_theme_sync", Context.MODE_PRIVATE)
        val existing = sp.getLong("first_install_epoch_day", -1L)
        if (existing > 0L) return existing
        val today = LocalDate.now().toEpochDay()
        sp.edit().putLong("first_install_epoch_day", today).apply()
        return today
    }

    val historyFlow: Flow<List<DailyHistoryEntity>>
        get() = historyDao.observeAll()

    private val historyLogsKey = stringPreferencesKey("widget_history_logs_json")

    val widgetHistoryLogsFlow: Flow<WidgetHistoryLogs> = context.panoramaStore.data.map { prefs ->
        WidgetHistoryLogs.fromJson(prefs[historyLogsKey])
    }

    private suspend fun updateWidgetLogs(transform: (WidgetHistoryLogs) -> WidgetHistoryLogs) {
        context.panoramaStore.edit { prefs ->
            val current = WidgetHistoryLogs.fromJson(prefs[historyLogsKey])
            prefs[historyLogsKey] = transform(current).toJson()
        }
    }

    suspend fun recordDeviceStatusSnapshot(metrics: DeviceMetrics, force: Boolean = false) {
        val now = System.currentTimeMillis()
        updateWidgetLogs { logs ->
            val last = logs.deviceLogs.firstOrNull()
            val shouldAdd = force || last == null ||
                (now - last.timestampMs) >= 30 * 60 * 1000L ||
                kotlin.math.abs(last.batteryPercent - metrics.batteryPercent) >= 3 ||
                last.isCharging != metrics.isCharging
            if (!shouldAdd) return@updateWidgetLogs logs
            val entry = DeviceStatusLogEntry(
                timestampMs = now,
                batteryPercent = metrics.batteryPercent,
                freeStorageGb = metrics.freeStorageGb,
                totalStorageGb = metrics.totalStorageGb,
                isCharging = metrics.isCharging
            )
            logs.copy(deviceLogs = (listOf(entry) + logs.deviceLogs).take(60))
        }
    }

    suspend fun recordPomodoroSession(durationMinutes: Int, label: String) {
        val entry = PomodoroLogEntry(
            id = UUID.randomUUID().toString(),
            timestampMs = System.currentTimeMillis(),
            durationMinutes = durationMinutes.coerceIn(1, 120),
            label = label
        )
        updateWidgetLogs { logs ->
            logs.copy(pomodoroLogs = (listOf(entry) + logs.pomodoroLogs).take(80))
        }
    }

    suspend fun updateHistoryForDay(
        epochDay: Long,
        habitCompleted: Boolean? = null,
        waterMl: Int? = null,
        moodEmoji: String? = null
    ) {
        val current = historyDao.getByDate(epochDay) ?: DailyHistoryEntity(dateEpochDay = epochDay)
        historyDao.upsert(
            current.copy(
                habitCompleted = habitCompleted ?: current.habitCompleted,
                waterMl = waterMl ?: current.waterMl,
                moodEmoji = moodEmoji ?: current.moodEmoji
            )
        )
    }

    private fun instPrefix(widgetId: Int): String = when {
        widgetId > 0 -> "w_${widgetId}_"
        widgetId == PENDING_PIN_WIDGET_ID -> "pending_"
        else -> ""
    }

    private fun readStr(prefs: Preferences, widgetId: Int, key: String): String? =
        (if (widgetId != 0) prefs[stringPreferencesKey("${instPrefix(widgetId)}$key")] else null)
            ?: prefs[stringPreferencesKey(key)]

    private fun readInt(prefs: Preferences, widgetId: Int, key: String): Int? =
        (if (widgetId != 0) prefs[intPreferencesKey("${instPrefix(widgetId)}$key")] else null)
            ?: prefs[intPreferencesKey(key)]

    private fun readLong(prefs: Preferences, widgetId: Int, key: String): Long? =
        (if (widgetId != 0) prefs[longPreferencesKey("${instPrefix(widgetId)}$key")] else null)
            ?: prefs[longPreferencesKey(key)]

    private fun readBool(prefs: Preferences, widgetId: Int, key: String): Boolean? =
        (if (widgetId != 0) prefs[booleanPreferencesKey("${instPrefix(widgetId)}$key")] else null)
            ?: prefs[booleanPreferencesKey(key)]

    companion object {
        const val PENDING_PIN_WIDGET_ID = -1
    }

    private fun readStyle(prefs: Preferences, prefix: String, defaultSize: WidgetSizePreset, widgetId: Int = 0): WidgetStyleConfig {
        return WidgetStyleConfig(
            palette = WidgetPalette.fromId(readStr(prefs, widgetId, "${prefix}_palette")),
            shape = WidgetShape.fromId(readStr(prefs, widgetId, "${prefix}_shape")),
            sizePreset = WidgetSizePreset.fromId(readStr(prefs, widgetId, "${prefix}_size") ?: defaultSize.id),
            backgroundImagePath = readStr(prefs, widgetId, "${prefix}_bg_path")?.takeIf { it.isNotBlank() },
            useFadeOverlay = readBool(prefs, widgetId, "${prefix}_fade_on") ?: true,
            fadeColorOption = FadeColorOption.fromId(readStr(prefs, widgetId, "${prefix}_fade_color")),
            customFadeColorArgb = readLong(prefs, widgetId, "${prefix}_custom_fade") ?: 0xFFE7B6F7L,
            autoContrastText = readBool(prefs, widgetId, "${prefix}_auto_text") ?: true,
            customTextColorArgb = readLong(prefs, widgetId, "${prefix}_custom_text") ?: 0xFF281748L
        )
    }

    private fun writeStyle(prefs: MutablePreferences, prefix: String, style: WidgetStyleConfig, widgetId: Int = 0) {
        val p = instPrefix(widgetId)
        prefs[stringPreferencesKey("${p}${prefix}_palette")] = style.palette.id
        prefs[stringPreferencesKey("${p}${prefix}_shape")] = style.shape.id
        prefs[stringPreferencesKey("${p}${prefix}_size")] = style.sizePreset.id
        prefs[stringPreferencesKey("${p}${prefix}_bg_path")] = style.backgroundImagePath ?: ""
        prefs[booleanPreferencesKey("${p}${prefix}_fade_on")] = style.useFadeOverlay
        prefs[stringPreferencesKey("${p}${prefix}_fade_color")] = style.fadeColorOption.id
        prefs[longPreferencesKey("${p}${prefix}_custom_fade")] = style.customFadeColorArgb
        prefs[booleanPreferencesKey("${p}${prefix}_auto_text")] = style.autoContrastText
        prefs[longPreferencesKey("${p}${prefix}_custom_text")] = style.customTextColorArgb
    }

    fun getAppSettingsSync(): AppSettings {
        val sp = context.getSharedPreferences("panorama_theme_sync", Context.MODE_PRIVATE)
        return AppSettings(
            themeMode = AppThemeMode.fromId(sp.getString("theme_mode", null)),
            accentPreset = AppAccentPreset.fromId(sp.getString("accent", null)),
            showSplashCherry = sp.getBoolean("splash_cherry", true),
            dailyReminderEnabled = sp.getBoolean("daily_reminder_enabled", false),
            reminderHour = sp.getInt("daily_reminder_hour", 20).coerceIn(7, 23),
            syncLauncherIconWithTheme = sp.getBoolean("sync_launcher_icon", false)
        )
    }

    val appSettingsFlow: Flow<AppSettings> = context.panoramaStore.data.map { prefs ->
        val legacyDark = prefs[booleanPreferencesKey("app_dark_theme")]
        val defaultMode = when (legacyDark) {
            true -> AppThemeMode.DARK_PLUM
            else -> AppThemeMode.SYSTEM
        }
        AppSettings(
            themeMode = AppThemeMode.fromId(prefs[stringPreferencesKey("app_theme_mode")] ?: defaultMode.id),
            accentPreset = AppAccentPreset.fromId(prefs[stringPreferencesKey("app_accent")]),
            showSplashCherry = prefs[booleanPreferencesKey("app_splash_cherry")] ?: true,
            dailyReminderEnabled = prefs[booleanPreferencesKey("app_daily_reminder")] ?: false,
            reminderHour = (prefs[intPreferencesKey("app_daily_reminder_hour")] ?: 20).coerceIn(7, 23),
            syncLauncherIconWithTheme = prefs[booleanPreferencesKey("app_sync_launcher_icon")] ?: false
        )
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        val safeHour = settings.reminderHour.coerceIn(7, 23)
        context.getSharedPreferences("panorama_theme_sync", Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", settings.themeMode.id)
            .putString("accent", settings.accentPreset.id)
            .putBoolean("splash_cherry", settings.showSplashCherry)
            .putBoolean("daily_reminder_enabled", settings.dailyReminderEnabled)
            .putInt("daily_reminder_hour", safeHour)
            .putBoolean("sync_launcher_icon", settings.syncLauncherIconWithTheme)
            .apply()

        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("app_theme_mode")] = settings.themeMode.id
            prefs[booleanPreferencesKey("app_dark_theme")] = settings.themeMode.isDark
            prefs[stringPreferencesKey("app_accent")] = settings.accentPreset.id
            prefs[booleanPreferencesKey("app_splash_cherry")] = settings.showSplashCherry
            prefs[booleanPreferencesKey("app_daily_reminder")] = settings.dailyReminderEnabled
            prefs[intPreferencesKey("app_daily_reminder_hour")] = safeHour
            prefs[booleanPreferencesKey("app_sync_launcher_icon")] = settings.syncLauncherIconWithTheme
        }
    }

    private fun parseTodos(raw: String?): List<TodoItemData> {
        if (raw.isNullOrBlank()) return TodoConfig().items
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                TodoItemData(
                    id = obj.optString("id", i.toString()),
                    text = obj.optString("text", "Tarea"),
                    done = obj.optBoolean("done", false)
                )
            }
        } catch (_: Exception) {
            TodoConfig().items
        }
    }

    private fun encodeTodos(items: List<TodoItemData>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("done", item.done)
                }
            )
        }
        return arr.toString()
    }

    private fun parseDayEvents(raw: String?): List<DayEventItem> {
        if (raw.isNullOrBlank()) return DaySummaryConfig().events
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                DayEventItem(
                    id = obj.optString("id", i.toString()),
                    title = obj.optString("title", "Evento"),
                    place = obj.optString("place", ""),
                    done = obj.optBoolean("done", false)
                )
            }
        } catch (_: Exception) {
            DaySummaryConfig().events
        }
    }

    private fun encodeDayEvents(events: List<DayEventItem>): String {
        val arr = JSONArray()
        events.forEach { ev ->
            arr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("title", ev.title)
                    put("place", ev.place)
                    put("done", ev.done)
                }
            )
        }
        return arr.toString()
    }

    private fun parseQuotes(raw: String?, legacySingle: String?): List<String> {
        if (raw.isNullOrBlank()) {
            return if (!legacySingle.isNullOrBlank()) listOf(legacySingle) else MoodQuoteConfig().quotes
        }
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            MoodQuoteConfig().quotes
        }
    }

    private fun encodeQuotes(quotes: List<String>): String {
        val arr = JSONArray()
        quotes.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseMoodEmojis(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return CuteMoodCatalog.defaultSelectedIds
        return try {
            val arr = JSONArray(raw)
            val list = List(arr.length()) { i -> CuteMoodCatalog.normalizeId(arr.getString(i)) }
                .distinct()
            list.ifEmpty { CuteMoodCatalog.defaultSelectedIds }
        } catch (_: Exception) {
            CuteMoodCatalog.defaultSelectedIds
        }
    }

    private fun parseGroupMoodEntries(raw: String?): List<GroupMoodMemberEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GroupMoodMemberEntry(
                    uid = obj.optString("uid", ""),
                    name = obj.optString("name", "Amigo"),
                    moodId = CuteMoodCatalog.normalizeId(obj.optString("moodId", "cute_01")),
                    statusText = obj.optString("statusText", ""),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                )
            }.filter { it.uid.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeGroupMoodEntries(entries: List<GroupMoodMemberEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("uid", entry.uid)
                    put("name", entry.name)
                    put("moodId", entry.moodId)
                    put("statusText", entry.statusText)
                    put("updatedAtMs", entry.updatedAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseGroupNoteHistory(raw: String?): List<GroupNoteHistoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GroupNoteHistoryItem(
                    id = obj.optString("id", i.toString()),
                    authorUid = obj.optString("authorUid", ""),
                    authorName = obj.optString("authorName", "Amigo"),
                    text = obj.optString("text", ""),
                    createdAtMs = obj.optLong("createdAtMs", 0L)
                )
            }.filter { it.text.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeGroupNoteHistory(items: List<GroupNoteHistoryItem>): String {
        val arr = JSONArray()
        items.take(45).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("authorUid", item.authorUid)
                    put("authorName", item.authorName)
                    put("text", item.text)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseGroupListItems(raw: String?): List<GroupListItemData> {
        if (raw.isNullOrBlank()) return GroupListConfig().items
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GroupListItemData(
                    id = obj.optString("id", i.toString()),
                    text = obj.optString("text", "Ítem"),
                    done = obj.optBoolean("done", false),
                    addedByName = obj.optString("addedByName", "")
                )
            }
        } catch (_: Exception) {
            GroupListConfig().items
        }
    }

    private fun encodeGroupListItems(items: List<GroupListItemData>): String {
        val arr = JSONArray()
        items.take(80).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("done", item.done)
                    put("addedByName", item.addedByName)
                }
            )
        }
        return arr.toString()
    }

    private fun parseSleepRecords(raw: String?): List<SleepRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val pArr = obj.optJSONArray("pauses")
                val pauses = if (pArr != null) {
                    List(pArr.length()) { j ->
                        val po = pArr.getJSONObject(j)
                        SleepWakeGap(po.optLong("startMs", 0L), po.optLong("endMs", 0L))
                    }
                } else emptyList()
                SleepRecord(
                    epochDay = obj.optLong("epochDay", 0L),
                    bedTimeMs = obj.optLong("bedTimeMs", 0L),
                    wakeTimeMs = obj.optLong("wakeTimeMs", 0L),
                    pauses = pauses,
                    autoDetected = obj.optBoolean("autoDetected", false),
                    uid = obj.optString("uid", "local"),
                    name = obj.optString("name", "Tú")
                )
            }.filter { it.epochDay > 0L && it.wakeTimeMs > it.bedTimeMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeSleepRecords(records: List<SleepRecord>): String {
        val arr = JSONArray()
        records.take(90).forEach { rec ->
            val pArr = JSONArray().apply {
                rec.pauses.forEach { g -> put(JSONObject().apply { put("startMs", g.startMs); put("endMs", g.endMs) }) }
            }
            arr.put(
                JSONObject().apply {
                    put("epochDay", rec.epochDay)
                    put("bedTimeMs", rec.bedTimeMs)
                    put("wakeTimeMs", rec.wakeTimeMs)
                    put("pauses", pArr)
                    put("autoDetected", rec.autoDetected)
                    put("uid", rec.uid)
                    put("name", rec.name)
                }
            )
        }
        return arr.toString()
    }

    private fun parseMemoryPhotos(raw: String?): List<MemoryPhotoItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                MemoryPhotoItem(
                    id = o.optString("id", i.toString()),
                    caption = o.optString("caption", ""),
                    dateLabel = o.optString("dateLabel", ""),
                    createdAtMs = o.optLong("createdAtMs", 0L),
                    localImagePath = o.optString("localImagePath", ""),
                    imageBase64 = o.optString("imageBase64", ""),
                    authorName = o.optString("authorName", "Tú")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeMemoryPhotos(photos: List<MemoryPhotoItem>): String {
        val arr = JSONArray()
        photos.take(30).forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("caption", p.caption)
                    put("dateLabel", p.dateLabel)
                    put("createdAtMs", p.createdAtMs)
                    put("localImagePath", p.localImagePath)
                    put("imageBase64", p.imageBase64)
                    put("authorName", p.authorName)
                }
            )
        }
        return arr.toString()
    }

    private fun parsePingEvents(raw: String?): List<GroupPingEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodePingEvents(events: List<GroupPingEvent>): String {
        val arr = JSONArray()
        events.take(60).forEach { e ->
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
        return arr.toString()
    }

    private fun parseQuestionDays(raw: String?, sharedId: String): List<DailyQuestionDay> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeQuestionDays(days: List<DailyQuestionDay>): String {
        val arr = JSONArray()
        days.take(45).forEach { d ->
            val aArr = JSONArray().apply {
                d.answers.forEach { ans ->
                    put(
                        JSONObject().apply {
                            put("uid", ans.uid)
                            put("name", ans.name)
                            put("answer", ans.answer)
                            put("updatedAtMs", ans.updatedAtMs)
                        }
                    )
                }
            }
            arr.put(
                JSONObject().apply {
                    put("epochDay", d.epochDay)
                    put("question", d.question)
                    put("answers", aArr)
                }
            )
        }
        return arr.toString()
    }

    private fun parseIntMap(raw: String?, fallback: Map<String, Int>): Map<String, Int> {
        if (raw.isNullOrBlank()) return fallback
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optInt(k, 0))
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun encodeIntMap(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseStringMap(raw: String?, fallback: Map<String, String>): Map<String, String> {
        if (raw.isNullOrBlank()) return fallback
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optString(k, "Amigo"))
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun readStateForWidget(prefs: Preferences, widgetId: Int): AllWidgetsState {
        val cdDefault = CountdownConfig()
        val countdown = CountdownConfig(
            title = readStr(prefs, widgetId, "countdown_title") ?: cdDefault.title,
            emoji = readStr(prefs, widgetId, "countdown_emoji") ?: cdDefault.emoji,
            targetDateEpochDay = readLong(prefs, widgetId, "countdown_target_epoch_day") ?: cdDefault.targetDateEpochDay,
            startDateEpochDay = readLong(prefs, widgetId, "countdown_start_epoch_day") ?: cdDefault.startDateEpochDay,
            style = readStyle(prefs, "countdown", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val habitDefault = HabitConfig()
        val habit = HabitConfig(
            title = readStr(prefs, widgetId, "habit_title") ?: habitDefault.title,
            emoji = readStr(prefs, widgetId, "habit_emoji") ?: habitDefault.emoji,
            historyBits = readStr(prefs, widgetId, "habit_bits") ?: habitDefault.historyBits,
            style = readStyle(prefs, "habit", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val waterDefault = WaterConfig()
        val todayEpoch = LocalDate.now().toEpochDay()
        val savedWaterDay = readLong(prefs, widgetId, "water_last_day") ?: todayEpoch
        val water = WaterConfig(
            currentMl = if (savedWaterDay == todayEpoch) (readInt(prefs, widgetId, "water_current") ?: waterDefault.currentMl) else 0,
            goalMl = readInt(prefs, widgetId, "water_goal") ?: waterDefault.goalMl,
            stepMl = readInt(prefs, widgetId, "water_step") ?: waterDefault.stepMl,
            displayUnit = WaterDisplayUnit.fromId(readStr(prefs, widgetId, "water_unit")),
            lastWaterEpochDay = todayEpoch,
            style = readStyle(prefs, "water", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val pomoDefault = PomodoroConfig()
        val pomodoro = PomodoroConfig(
            focusMinutes = readInt(prefs, widgetId, "pomo_minutes") ?: pomoDefault.focusMinutes,
            remainingSeconds = readInt(prefs, widgetId, "pomo_remaining") ?: pomoDefault.remainingSeconds,
            isRunning = readBool(prefs, widgetId, "pomo_running") ?: pomoDefault.isRunning,
            lastUpdatedEpochMs = readLong(prefs, widgetId, "pomo_last_ms") ?: pomoDefault.lastUpdatedEpochMs,
            completedSessions = readInt(prefs, widgetId, "pomo_sessions") ?: pomoDefault.completedSessions,
            targetSessions = readInt(prefs, widgetId, "pomo_target_sessions") ?: pomoDefault.targetSessions,
            style = readStyle(prefs, "pomodoro", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val todoDefault = TodoConfig()
        val todo = TodoConfig(
            title = readStr(prefs, widgetId, "todo_title") ?: todoDefault.title,
            items = parseTodos(readStr(prefs, widgetId, "todo_items")),
            style = readStyle(prefs, "todo", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        val dayDefault = DaySummaryConfig()
        val daySummary = DaySummaryConfig(
            weatherEmoji = readStr(prefs, widgetId, "day_weather_emoji") ?: dayDefault.weatherEmoji,
            temperature = readStr(prefs, widgetId, "day_temp") ?: dayDefault.temperature,
            weatherDesc = readStr(prefs, widgetId, "day_weather_desc") ?: dayDefault.weatherDesc,
            locationName = readStr(prefs, widgetId, "day_location_name") ?: dayDefault.locationName,
            useLiveWeather = readBool(prefs, widgetId, "day_use_live_weather") ?: dayDefault.useLiveWeather,
            lastWeatherSyncMs = readLong(prefs, widgetId, "day_last_weather_ms") ?: dayDefault.lastWeatherSyncMs,
            events = parseDayEvents(readStr(prefs, widgetId, "day_events")),
            style = readStyle(prefs, "day", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        val deviceDefault = DeviceStatusConfig()
        val deviceStatus = DeviceStatusConfig(
            showStorage = readBool(prefs, widgetId, "device_show_storage") ?: deviceDefault.showStorage,
            showBluetooth = readBool(prefs, widgetId, "device_show_bluetooth") ?: deviceDefault.showBluetooth,
            style = readStyle(prefs, "device", WidgetSizePreset.WIDE_4X1, widgetId)
        )

        val moodDefault = MoodQuoteConfig()
        val moodQuote = MoodQuoteConfig(
            quotes = parseQuotes(readStr(prefs, widgetId, "mood_quotes"), readStr(prefs, widgetId, "mood_quote")),
            currentQuoteIndex = readInt(prefs, widgetId, "mood_quote_idx") ?: 0,
            moods = parseMoodEmojis(readStr(prefs, widgetId, "mood_emojis_list")),
            selectedMood = CuteMoodCatalog.normalizeId(readStr(prefs, widgetId, "mood_selected") ?: moodDefault.selectedMood),
            style = readStyle(prefs, "mood", WidgetSizePreset.WIDE_4X1, widgetId)
        )

        val gMoodDefault = GroupMoodConfig()
        val groupMood = GroupMoodConfig(
            title = readStr(prefs, widgetId, "g_mood_title") ?: gMoodDefault.title,
            myMoodId = CuteMoodCatalog.normalizeId(readStr(prefs, widgetId, "g_mood_my_id") ?: gMoodDefault.myMoodId),
            myStatusText = readStr(prefs, widgetId, "g_mood_my_status") ?: gMoodDefault.myStatusText,
            entries = parseGroupMoodEntries(readStr(prefs, widgetId, "g_mood_entries")),
            sharedId = readStr(prefs, widgetId, "g_mood_shared_id") ?: "",
            style = readStyle(prefs, "g_mood", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        val gNoteDefault = GroupNoteConfig()
        val groupNote = GroupNoteConfig(
            title = readStr(prefs, widgetId, "g_note_title") ?: gNoteDefault.title,
            currentText = readStr(prefs, widgetId, "g_note_text") ?: gNoteDefault.currentText,
            authorUid = readStr(prefs, widgetId, "g_note_author_uid") ?: gNoteDefault.authorUid,
            authorName = readStr(prefs, widgetId, "g_note_author_name") ?: gNoteDefault.authorName,
            updatedAtMs = readLong(prefs, widgetId, "g_note_updated_ms") ?: gNoteDefault.updatedAtMs,
            history = parseGroupNoteHistory(readStr(prefs, widgetId, "g_note_history")),
            sharedId = readStr(prefs, widgetId, "g_note_shared_id") ?: "",
            style = readStyle(prefs, "g_note", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val gListDefault = GroupListConfig()
        val groupList = GroupListConfig(
            title = readStr(prefs, widgetId, "g_list_title") ?: gListDefault.title,
            mode = GroupListMode.fromId(readStr(prefs, widgetId, "g_list_mode")),
            items = parseGroupListItems(readStr(prefs, widgetId, "g_list_items")),
            sharedId = readStr(prefs, widgetId, "g_list_shared_id") ?: "",
            style = readStyle(prefs, "g_list", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        val gGoalDefault = GroupGoalConfig()
        val groupGoal = GroupGoalConfig(
            title = readStr(prefs, widgetId, "g_goal_title") ?: gGoalDefault.title,
            emoji = readStr(prefs, widgetId, "g_goal_emoji") ?: gGoalDefault.emoji,
            unit = readStr(prefs, widgetId, "g_goal_unit") ?: gGoalDefault.unit,
            targetValue = (readInt(prefs, widgetId, "g_goal_target") ?: gGoalDefault.targetValue).coerceAtLeast(1),
            stepAmount = (readInt(prefs, widgetId, "g_goal_step") ?: gGoalDefault.stepAmount).coerceAtLeast(1),
            contributions = parseIntMap(readStr(prefs, widgetId, "g_goal_contrib"), gGoalDefault.contributions),
            contributorNames = parseStringMap(readStr(prefs, widgetId, "g_goal_names"), gGoalDefault.contributorNames),
            sharedId = readStr(prefs, widgetId, "g_goal_shared_id") ?: "",
            style = readStyle(prefs, "g_goal", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val sleepDefault = SleepConfig()
        val sleep = SleepConfig(
            title = readStr(prefs, widgetId, "sleep_title") ?: sleepDefault.title,
            goalHours = (readInt(prefs, widgetId, "sleep_goal_tenths") ?: 80) / 10f,
            autoDetectEnabled = readBool(prefs, widgetId, "sleep_auto") ?: sleepDefault.autoDetectEnabled,
            isSleepingNow = readBool(prefs, widgetId, "sleep_now") ?: false,
            currentBedTimeMs = readLong(prefs, widgetId, "sleep_cur_bed") ?: 0L,
            records = parseSleepRecords(readStr(prefs, widgetId, "sleep_records")),
            sharedId = readStr(prefs, widgetId, "sleep_shared_id") ?: "",
            style = readStyle(prefs, "sleep", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val memDefault = MemoryGalleryConfig()
        val memoryGallery = MemoryGalleryConfig(
            title = readStr(prefs, widgetId, "mem_title") ?: memDefault.title,
            photos = parseMemoryPhotos(readStr(prefs, widgetId, "mem_photos")),
            activeIndex = readInt(prefs, widgetId, "mem_idx") ?: 0,
            sharedId = readStr(prefs, widgetId, "mem_shared_id") ?: "",
            style = readStyle(prefs, "mem", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val pingDefault = GroupPingConfig()
        val groupPing = GroupPingConfig(
            title = readStr(prefs, widgetId, "g_ping_title") ?: pingDefault.title,
            selectedEffectId = PingEffectType.fromId(readStr(prefs, widgetId, "g_ping_effect")).id,
            memberNames = parseStringMap(readStr(prefs, widgetId, "g_ping_names"), emptyMap()),
            events = parsePingEvents(readStr(prefs, widgetId, "g_ping_events")),
            sharedId = readStr(prefs, widgetId, "g_ping_shared_id") ?: "",
            style = readStyle(prefs, "g_ping", WidgetSizePreset.WIDE_4X1, widgetId)
        )

        val qDefault = GroupQuestionConfig()
        val qSharedId = readStr(prefs, widgetId, "g_q_shared_id") ?: ""
        val groupQuestion = GroupQuestionConfig(
            title = readStr(prefs, widgetId, "g_q_title") ?: qDefault.title,
            days = parseQuestionDays(readStr(prefs, widgetId, "g_q_days"), qSharedId),
            sharedId = qSharedId,
            style = readStyle(prefs, "g_q", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        return AllWidgetsState(
            countdown = countdown,
            habit = habit,
            water = water,
            pomodoro = pomodoro,
            todo = todo,
            daySummary = daySummary,
            deviceStatus = deviceStatus,
            moodQuote = moodQuote,
            sleep = sleep,
            memoryGallery = memoryGallery,
            groupMood = groupMood,
            groupNote = groupNote,
            groupList = groupList,
            groupGoal = groupGoal,
            groupPing = groupPing,
            groupQuestion = groupQuestion
        )
    }

    val allWidgetsFlow: Flow<AllWidgetsState> = context.panoramaStore.data.map { prefs ->
        readStateForWidget(prefs, 0)
    }

    fun stateFlowForWidget(widgetId: Int): Flow<AllWidgetsState> = context.panoramaStore.data.map { prefs ->
        readStateForWidget(prefs, widgetId)
    }

    fun allPlacedStatesFlow(widgetIds: List<Int>): Flow<Map<Int, AllWidgetsState>> =
        context.panoramaStore.data.map { prefs ->
            widgetIds.associateWith { id -> readStateForWidget(prefs, id) }
        }

    suspend fun getSnapshot(widgetId: Int = 0): AllWidgetsState = stateFlowForWidget(widgetId).first()

    private suspend fun refreshWidget(widget: GlanceAppWidget, widgetId: Int = 0) {
        if (widgetId < 0) return
        if (widgetId > 0) {
            val glanceId = runCatching {
                GlanceAppWidgetManager(context).getGlanceIdBy(widgetId)
            }.getOrNull()
            if (glanceId != null) {
                widget.update(context, glanceId)
                return
            }
        }
        widget.updateAll(context)
    }

    suspend fun saveCountdown(
        config: CountdownConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}countdown_title")] = config.title.ifBlank { "Mi evento" }
            prefs[stringPreferencesKey("${p}countdown_emoji")] = config.emoji.ifBlank { "🌸" }
            prefs[longPreferencesKey("${p}countdown_target_epoch_day")] = config.targetDateEpochDay
            prefs[longPreferencesKey("${p}countdown_start_epoch_day")] = minOf(config.startDateEpochDay, todayEpoch)
            writeStyle(prefs, "countdown", config.style, widgetId)
        }
        if (refresh) refreshWidget(CountdownWidget(), widgetId)
    }

    suspend fun saveHabit(
        config: HabitConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}habit_title")] = config.title.ifBlank { "Mi hábito" }
            prefs[stringPreferencesKey("${p}habit_emoji")] = config.emoji.ifBlank { "📖" }
            prefs[stringPreferencesKey("${p}habit_bits")] = config.historyBits
            writeStyle(prefs, "habit", config.style, widgetId)
        }
        val firstDay = getFirstInstallEpochDay()
        val today = LocalDate.now().toEpochDay()
        val bits = config.historyBooleans()
        for (i in bits.indices) {
            val day = today - (13 - i)
            if (day >= firstDay) {
                updateHistoryForDay(epochDay = day, habitCompleted = bits[i])
            }
        }
        if (refresh) refreshWidget(HabitWidget(), widgetId)
    }

    suspend fun saveWater(
        config: WaterConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val today = LocalDate.now().toEpochDay()
        val safeMl = config.currentMl.coerceIn(0, 6000)
        val safeGoal = config.goalMl.coerceIn(500, 6000)
        val safeStep = config.stepMl.coerceIn(50, 1000)
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[intPreferencesKey("${p}water_current")] = safeMl
            prefs[intPreferencesKey("${p}water_goal")] = safeGoal
            prefs[intPreferencesKey("${p}water_step")] = safeStep
            prefs[stringPreferencesKey("${p}water_unit")] = config.displayUnit.id
            prefs[longPreferencesKey("${p}water_last_day")] = today
            writeStyle(prefs, "water", config.style, widgetId)
            if (widgetId > 0) {
                prefs[intPreferencesKey("water_goal")] = safeGoal
                prefs[intPreferencesKey("water_step")] = safeStep
                prefs[stringPreferencesKey("water_unit")] = config.displayUnit.id
            }
        }
        updateHistoryForDay(epochDay = today, waterMl = safeMl)
        if (refresh && widgetId >= 0) refreshWidget(WaterWidget(), widgetId)
    }

    suspend fun savePomodoro(config: PomodoroConfig, widgetId: Int = 0, refresh: Boolean = true) {
        val prev = getSnapshot(widgetId).pomodoro
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[intPreferencesKey("${p}pomo_minutes")] = config.focusMinutes.coerceIn(1, 120)
            prefs[intPreferencesKey("${p}pomo_remaining")] = config.remainingSeconds.coerceAtLeast(0)
            prefs[booleanPreferencesKey("${p}pomo_running")] = config.isRunning
            prefs[longPreferencesKey("${p}pomo_last_ms")] = config.lastUpdatedEpochMs
            prefs[intPreferencesKey("${p}pomo_sessions")] = config.completedSessions.coerceAtLeast(0)
            prefs[intPreferencesKey("${p}pomo_target_sessions")] = config.targetSessions.coerceIn(1, 12)
            writeStyle(prefs, "pomodoro", config.style, widgetId)
        }
        val justStarted = !prev.isRunning && config.isRunning
        val sessionAdded = config.completedSessions > prev.completedSessions
        if (justStarted) {
            recordPomodoroSession(config.focusMinutes, "Inicio de enfoque (${config.focusMinutes} min)")
        } else if (sessionAdded) {
            recordPomodoroSession(config.focusMinutes, "Sesión completada (${config.focusMinutes} min)")
        }
        if (refresh) refreshWidget(PomodoroWidget(), widgetId)
    }

    suspend fun saveTodo(
        config: TodoConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val prev = if (widgetId >= 0) getSnapshot(widgetId).todo else TodoConfig(items = emptyList())
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}todo_title")] = config.title.ifBlank { "Tareas" }
            prefs[stringPreferencesKey("${p}todo_items")] = encodeTodos(config.items)
            writeStyle(prefs, "todo", config.style, widgetId)
        }
        if (widgetId >= 0) {
            val prevById = prev.items.associateBy { it.id }
            val newlyAdded = config.items.filter { it.id !in prevById }.map { it.text }
            val newlyCompleted = config.items.filter { it.done && prevById[it.id]?.done != true }.map { it.text }
            if (newlyAdded.isNotEmpty() || newlyCompleted.isNotEmpty()) {
                val today = LocalDate.now().toEpochDay()
                updateWidgetLogs { logs ->
                    val map = logs.todoDayLogs.associateBy { it.epochDay }.toMutableMap()
                    val existing = map[today] ?: TodoDayLog(epochDay = today)
                    map[today] = existing.copy(
                        addedTexts = (newlyAdded + existing.addedTexts).distinct().take(40),
                        completedTexts = (newlyCompleted + existing.completedTexts).distinct().take(40)
                    )
                    logs.copy(todoDayLogs = map.values.sortedByDescending { it.epochDay }.take(60))
                }
            }
        }
        if (refresh) refreshWidget(TodoWidget(), widgetId)
    }

    suspend fun saveDaySummary(
        config: DaySummaryConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val prev = if (widgetId >= 0) getSnapshot(widgetId).daySummary else DaySummaryConfig(events = emptyList())
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}day_weather_emoji")] = config.weatherEmoji.ifBlank { "☀️" }
            prefs[stringPreferencesKey("${p}day_temp")] = config.temperature.ifBlank { "22°C" }
            prefs[stringPreferencesKey("${p}day_weather_desc")] = config.weatherDesc.ifBlank { "Despejado" }
            prefs[stringPreferencesKey("${p}day_location_name")] = config.locationName.trim()
            prefs[booleanPreferencesKey("${p}day_use_live_weather")] = config.useLiveWeather
            prefs[longPreferencesKey("${p}day_last_weather_ms")] = config.lastWeatherSyncMs
            prefs[stringPreferencesKey("${p}day_events")] = encodeDayEvents(config.events)
            writeStyle(prefs, "day", config.style, widgetId)
        }
        if (widgetId >= 0) {
            val prevById = prev.events.associateBy { it.id }
            val newlyAdded = config.events.filter { it.id !in prevById }.map { it.title }
            val newlyCompleted = config.events.filter { it.done && prevById[it.id]?.done != true }.map { it.title }
            val today = LocalDate.now().toEpochDay()
            updateWidgetLogs { logs ->
                val map = logs.daySummaryLogs.associateBy { it.epochDay }.toMutableMap()
                val existing = map[today] ?: DaySummaryDayLog(epochDay = today)
                map[today] = existing.copy(
                    weatherEmoji = config.weatherEmoji,
                    temperature = config.temperature,
                    locationName = config.locationName,
                    addedEvents = (newlyAdded + existing.addedEvents).distinct().take(30),
                    completedEvents = (newlyCompleted + existing.completedEvents).distinct().take(30)
                )
                logs.copy(daySummaryLogs = map.values.sortedByDescending { it.epochDay }.take(60))
            }
        }
        if (refresh) refreshWidget(DaySummaryWidget(), widgetId)
    }

    suspend fun syncWeatherFromLocation(
        widgetId: Int = 0,
        forceEvenIfDisabled: Boolean = false,
        refreshWidgetAfter: Boolean = true
    ): WeatherFetchResult {
        val current = getSnapshot(widgetId).daySummary
        if (!forceEvenIfDisabled && !current.useLiveWeather) {
            return WeatherFetchResult.LocationDisabledOrUnavailable
        }
        val result = WeatherLocationService.fetchCurrentWeather(context)
        if (result is WeatherFetchResult.Success) {
            if (widgetId > 0) {
                val latest = getSnapshot(widgetId).daySummary
                saveDaySummary(
                    latest.copy(
                        weatherEmoji = result.weatherEmoji,
                        temperature = result.temperature,
                        weatherDesc = result.weatherDesc,
                        locationName = result.locationName,
                        lastWeatherSyncMs = result.fetchedAtMs
                    ),
                    widgetId = widgetId,
                    refresh = refreshWidgetAfter
                )
            } else {
                val latestTemplate = getSnapshot(0).daySummary
                saveDaySummary(
                    latestTemplate.copy(
                        weatherEmoji = result.weatherEmoji,
                        temperature = result.temperature,
                        weatherDesc = result.weatherDesc,
                        locationName = result.locationName,
                        lastWeatherSyncMs = result.fetchedAtMs
                    ),
                    widgetId = 0,
                    refresh = false
                )
                val placedIds = AppWidgetManager.getInstance(context)
                    .getAppWidgetIds(ComponentName(context, DaySummaryWidgetReceiver::class.java))
                placedIds.forEach { placedId ->
                    val inst = getSnapshot(placedId).daySummary
                    if (inst.useLiveWeather) {
                        saveDaySummary(
                            inst.copy(
                                weatherEmoji = result.weatherEmoji,
                                temperature = result.temperature,
                                weatherDesc = result.weatherDesc,
                                locationName = result.locationName,
                                lastWeatherSyncMs = result.fetchedAtMs
                            ),
                            widgetId = placedId,
                            refresh = false
                        )
                    }
                }
                if (refreshWidgetAfter) {
                    DaySummaryWidget().updateAll(context)
                }
            }
        }
        return result
    }

    suspend fun saveDeviceStatus(config: DeviceStatusConfig, widgetId: Int = 0, refresh: Boolean = true) {
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[booleanPreferencesKey("${p}device_show_storage")] = config.showStorage
            prefs[booleanPreferencesKey("${p}device_show_bluetooth")] = config.showBluetooth
            writeStyle(prefs, "device", config.style, widgetId)
        }
        if (refresh) refreshWidget(DeviceStatusWidget(), widgetId)
    }

    suspend fun saveMoodQuote(
        config: MoodQuoteConfig,
        widgetId: Int = 0,
        refresh: Boolean = true
    ) {
        val cleanQuotes = config.quotes.filter { it.isNotBlank() }.ifEmpty { listOf("Un paso a la vez.") }
        val cleanMoods = config.moods
            .map { CuteMoodCatalog.normalizeId(it) }
            .distinct()
            .ifEmpty { CuteMoodCatalog.defaultSelectedIds }
        val selectedNormalized = CuteMoodCatalog.normalizeId(config.selectedMood)
            .let { if (it in cleanMoods) it else cleanMoods.first() }
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}mood_quotes")] = encodeQuotes(cleanQuotes)
            prefs[intPreferencesKey("${p}mood_quote_idx")] = config.currentQuoteIndex.mod(cleanQuotes.size)
            prefs[stringPreferencesKey("${p}mood_emojis_list")] = encodeQuotes(cleanMoods)
            prefs[stringPreferencesKey("${p}mood_selected")] = selectedNormalized
            writeStyle(prefs, "mood", config.style, widgetId)
        }
        updateHistoryForDay(epochDay = LocalDate.now().toEpochDay(), moodEmoji = selectedNormalized)
        if (refresh) refreshWidget(MoodQuoteWidget(), widgetId)
    }

    suspend fun rotateMoodQuote(widgetId: Int = 0, refresh: Boolean = true) {
        val current = getSnapshot(widgetId).moodQuote
        if (current.quotes.size > 1) {
            saveMoodQuote(current.nextQuote(), widgetId = widgetId, refresh = refresh)
        }
    }

    suspend fun saveGroupMood(
        config: GroupMoodConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val myUid = FirebaseSocialManager.currentUid().orEmpty()
        val myName = FirebaseSocialManager.currentDisplayName()
        val normalizedMood = CuteMoodCatalog.normalizeId(config.myMoodId)
        val mergedEntries = config.entries.associateBy { it.uid }.toMutableMap()
        if (myUid.isNotBlank()) {
            val prev = mergedEntries[myUid]
            val changed = prev == null || prev.moodId != normalizedMood || prev.statusText != config.myStatusText.trim()
            mergedEntries[myUid] = GroupMoodMemberEntry(
                uid = myUid,
                name = myName,
                moodId = normalizedMood,
                statusText = config.myStatusText.trim(),
                updatedAtMs = if (changed) System.currentTimeMillis() else prev!!.updatedAtMs
            )
        }
        val finalized = config.copy(
            title = config.title.ifBlank { "Ánimo del grupo" },
            myMoodId = normalizedMood,
            entries = mergedEntries.values.sortedByDescending { it.updatedAtMs }
        )
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_mood_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_mood_my_id")] = finalized.myMoodId
            prefs[stringPreferencesKey("${p}g_mood_my_status")] = finalized.myStatusText
            prefs[stringPreferencesKey("${p}g_mood_entries")] = encodeGroupMoodEntries(finalized.entries)
            prefs[stringPreferencesKey("${p}g_mood_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_mood", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(GroupMoodWidget(), widgetId)
        if (widgetId >= 0 && finalized.entries.isNotEmpty()) {
            val today = LocalDate.now().toEpochDay()
            val now = System.currentTimeMillis()
            updateWidgetLogs { logs ->
                val newItems = finalized.entries.mapNotNull { entry ->
                    val alreadyLogged = logs.groupMoodLogs.any {
                        it.sharedId == finalized.sharedId &&
                            it.uid == entry.uid &&
                            it.epochDay == today &&
                            it.moodId == entry.moodId &&
                            it.statusText == entry.statusText
                    }
                    if (alreadyLogged) null
                    else GroupMoodLogEntry(
                        id = "${finalized.sharedId}_${entry.uid}_${now}",
                        sharedId = finalized.sharedId,
                        timestampMs = entry.updatedAtMs.takeIf { it > 0L } ?: now,
                        epochDay = today,
                        uid = entry.uid,
                        name = entry.name,
                        moodId = entry.moodId,
                        statusText = entry.statusText
                    )
                }
                if (newItems.isEmpty()) logs
                else logs.copy(groupMoodLogs = (newItems + logs.groupMoodLogs).take(100))
            }
        }
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_MOOD,
                AllWidgetsState(groupMood = finalized)
            )
        }
    }

    suspend fun saveGroupNote(
        config: GroupNoteConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Pizarrón" },
            history = config.history.sortedByDescending { it.createdAtMs }.take(45)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_note_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_note_text")] = finalized.currentText
            prefs[stringPreferencesKey("${p}g_note_author_uid")] = finalized.authorUid
            prefs[stringPreferencesKey("${p}g_note_author_name")] = finalized.authorName
            prefs[longPreferencesKey("${p}g_note_updated_ms")] = finalized.updatedAtMs
            prefs[stringPreferencesKey("${p}g_note_history")] = encodeGroupNoteHistory(finalized.history)
            prefs[stringPreferencesKey("${p}g_note_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_note", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(GroupNoteWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_NOTE,
                AllWidgetsState(groupNote = finalized)
            )
        }
    }

    suspend fun saveGroupList(
        config: GroupListConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val prev = if (widgetId >= 0) getSnapshot(widgetId).groupList else GroupListConfig(items = emptyList())
        val p = instPrefix(widgetId)
        val finalized = config.copy(title = config.title.ifBlank { "Lista compartida" })
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_list_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_list_mode")] = finalized.mode.id
            prefs[stringPreferencesKey("${p}g_list_items")] = encodeGroupListItems(finalized.items)
            prefs[stringPreferencesKey("${p}g_list_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_list", finalized.style, widgetId)
        }
        if (widgetId >= 0) {
            val prevById = prev.items.associateBy { it.id }
            val today = LocalDate.now().toEpochDay()
            val now = System.currentTimeMillis()
            val actorFallback = FirebaseSocialManager.currentDisplayName()
            val newLogs = buildList {
                finalized.items.forEach { item ->
                    val old = prevById[item.id]
                    if (old == null) {
                        add(
                            GroupListLogEntry(
                                id = UUID.randomUUID().toString(),
                                sharedId = finalized.sharedId,
                                timestampMs = now,
                                epochDay = today,
                                actorName = item.addedByName.ifBlank { actorFallback },
                                actionLabel = "agregó",
                                itemText = item.text
                            )
                        )
                    } else if (!old.done && item.done) {
                        add(
                            GroupListLogEntry(
                                id = UUID.randomUUID().toString(),
                                sharedId = finalized.sharedId,
                                timestampMs = now,
                                epochDay = today,
                                actorName = actorFallback,
                                actionLabel = "completó",
                                itemText = item.text
                            )
                        )
                    }
                }
            }
            if (newLogs.isNotEmpty()) {
                updateWidgetLogs { logs ->
                    logs.copy(groupListLogs = (newLogs + logs.groupListLogs).take(100))
                }
            }
        }
        if (refresh) refreshWidget(GroupListWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_LIST,
                AllWidgetsState(groupList = finalized)
            )
        }
    }

    suspend fun saveGroupGoal(
        config: GroupGoalConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val prev = if (widgetId >= 0) getSnapshot(widgetId).groupGoal else GroupGoalConfig(contributions = emptyMap())
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Meta del equipo" },
            emoji = config.emoji.ifBlank { "🎯" },
            unit = config.unit.ifBlank { "pts" },
            targetValue = config.targetValue.coerceAtLeast(1),
            stepAmount = config.stepAmount.coerceAtLeast(1)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_goal_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_goal_emoji")] = finalized.emoji
            prefs[stringPreferencesKey("${p}g_goal_unit")] = finalized.unit
            prefs[intPreferencesKey("${p}g_goal_target")] = finalized.targetValue
            prefs[intPreferencesKey("${p}g_goal_step")] = finalized.stepAmount
            prefs[stringPreferencesKey("${p}g_goal_contrib")] = encodeIntMap(finalized.contributions)
            prefs[stringPreferencesKey("${p}g_goal_names")] = encodeStringMap(finalized.contributorNames)
            prefs[stringPreferencesKey("${p}g_goal_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_goal", finalized.style, widgetId)
        }
        if (widgetId >= 0) {
            val today = LocalDate.now().toEpochDay()
            val now = System.currentTimeMillis()
            val newLogs = finalized.contributions.mapNotNull { (uid, amt) ->
                val oldAmt = prev.contributions[uid] ?: 0
                val delta = amt - oldAmt
                if (delta == 0) null
                else GroupGoalLogEntry(
                    id = UUID.randomUUID().toString(),
                    sharedId = finalized.sharedId,
                    timestampMs = now,
                    epochDay = today,
                    actorName = finalized.contributorNames[uid] ?: "Amigo",
                    delta = delta,
                    newTotal = finalized.totalProgress,
                    unit = finalized.unit
                )
            }
            if (newLogs.isNotEmpty()) {
                updateWidgetLogs { logs ->
                    logs.copy(groupGoalLogs = (newLogs + logs.groupGoalLogs).take(100))
                }
            }
        }
        if (refresh) refreshWidget(GroupGoalWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_GOAL,
                AllWidgetsState(groupGoal = finalized)
            )
        }
    }

    suspend fun saveSleep(
        config: SleepConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Control de sueño" },
            goalHours = config.goalHours.coerceIn(4f, 12f),
            records = config.records.sortedByDescending { it.epochDay }.take(90)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}sleep_title")] = finalized.title
            prefs[intPreferencesKey("${p}sleep_goal_tenths")] = (finalized.goalHours * 10f).toInt()
            prefs[booleanPreferencesKey("${p}sleep_auto")] = finalized.autoDetectEnabled
            prefs[booleanPreferencesKey("${p}sleep_now")] = finalized.isSleepingNow
            prefs[longPreferencesKey("${p}sleep_cur_bed")] = finalized.currentBedTimeMs
            prefs[stringPreferencesKey("${p}sleep_records")] = encodeSleepRecords(finalized.records)
            prefs[stringPreferencesKey("${p}sleep_shared_id")] = finalized.sharedId
            writeStyle(prefs, "sleep", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(SleepWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.SLEEP,
                AllWidgetsState(sleep = finalized)
            )
        }
    }

    suspend fun syncAutoSleepIfEnabled(widgetId: Int = 0): Boolean {
        val current = getSnapshot(widgetId).sleep
        if (!current.autoDetectEnabled) return false
        val uid = FirebaseSocialManager.currentUid() ?: "local"
        val name = FirebaseSocialManager.currentDisplayName()
        val detected = SleepDetectorHelper.detectLastNightSleep(
            context = context,
            targetWakeDate = LocalDate.now(),
            uid = uid,
            name = name
        ) ?: return false
        val existingToday = current.records.find { it.epochDay == detected.epochDay && (it.uid == uid || it.uid == "local") }
        if (existingToday != null && !existingToday.autoDetected) return false
        if (existingToday == detected) return false

        val nextRecords = (listOf(detected) + current.records.filterNot {
            it.epochDay == detected.epochDay && (it.uid == uid || it.uid == "local")
        }).sortedByDescending { it.epochDay }.take(90)
        saveSleep(current.copy(records = nextRecords), widgetId = widgetId, refresh = true, syncToCloud = true)
        return true
    }

    suspend fun saveMemoryGallery(
        config: MemoryGalleryConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Recuerdos" },
            photos = config.photos.sortedByDescending { it.createdAtMs }.take(30)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}mem_title")] = finalized.title
            prefs[stringPreferencesKey("${p}mem_photos")] = encodeMemoryPhotos(finalized.photos)
            prefs[intPreferencesKey("${p}mem_idx")] = if (finalized.photos.isEmpty()) 0 else finalized.activeIndex.mod(finalized.photos.size)
            prefs[stringPreferencesKey("${p}mem_shared_id")] = finalized.sharedId
            writeStyle(prefs, "mem", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(MemoryGalleryWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.MEMORY_GALLERY,
                AllWidgetsState(memoryGallery = finalized)
            )
        }
    }

    suspend fun saveGroupPing(
        config: GroupPingConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Toque rápido" },
            events = config.events.sortedByDescending { it.timestampMs }.take(60)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_ping_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_ping_effect")] = finalized.selectedEffectId
            prefs[stringPreferencesKey("${p}g_ping_names")] = encodeStringMap(finalized.memberNames)
            prefs[stringPreferencesKey("${p}g_ping_events")] = encodePingEvents(finalized.events)
            prefs[stringPreferencesKey("${p}g_ping_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_ping", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(GroupPingWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_PING,
                AllWidgetsState(groupPing = finalized)
            )
        }
    }

    suspend fun sendGroupPing(
        widgetId: Int,
        toUid: String,
        toName: String,
        effectId: String? = null
    ) {
        val myUid = FirebaseSocialManager.currentUid() ?: return
        val myName = FirebaseSocialManager.currentDisplayName()
        val current = getSnapshot(widgetId).groupPing
        val chosenEffect = PingEffectType.fromId(effectId ?: current.selectedEffectId).id
        val ev = GroupPingEvent(
            id = UUID.randomUUID().toString(),
            fromUid = myUid,
            fromName = myName,
            toUid = toUid,
            toName = toName,
            effectId = chosenEffect,
            timestampMs = System.currentTimeMillis()
        )
        saveGroupPing(
            current.copy(events = (listOf(ev) + current.events).take(60)),
            widgetId = widgetId,
            refresh = true,
            syncToCloud = true
        )
    }

    suspend fun saveGroupQuestion(
        config: GroupQuestionConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        val finalized = config.copy(
            title = config.title.ifBlank { "Pregunta del día" },
            days = config.days.sortedByDescending { it.epochDay }.take(45)
        )
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}g_q_title")] = finalized.title
            prefs[stringPreferencesKey("${p}g_q_days")] = encodeQuestionDays(finalized.days)
            prefs[stringPreferencesKey("${p}g_q_shared_id")] = finalized.sharedId
            writeStyle(prefs, "g_q", finalized.style, widgetId)
        }
        if (refresh) refreshWidget(GroupQuestionWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && finalized.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                finalized.sharedId,
                WidgetType.GROUP_QUESTION,
                AllWidgetsState(groupQuestion = finalized)
            )
        }
    }

    suspend fun stagePendingSharedWidget(doc: SharedWidgetDoc) {
        val type = WidgetType.entries.find { it.id == doc.widgetType } ?: return
        val myUid = FirebaseSocialManager.currentUid().orEmpty()
        val staged = SharedPayloadCodec.applyPayloadToState(
            type = type,
            payloadJson = doc.payloadJson,
            sharedId = doc.sharedId,
            localBase = AllWidgetsState(),
            currentUid = myUid,
            memberNames = doc.memberNames
        )
        when (type) {
            WidgetType.GROUP_MOOD -> saveGroupMood(staged.groupMood, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.GROUP_NOTE -> saveGroupNote(staged.groupNote, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.GROUP_LIST -> saveGroupList(staged.groupList, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.GROUP_GOAL -> saveGroupGoal(staged.groupGoal, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.SLEEP -> saveSleep(staged.sleep, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.MEMORY_GALLERY -> saveMemoryGallery(staged.memoryGallery, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.GROUP_PING -> saveGroupPing(staged.groupPing, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.GROUP_QUESTION -> saveGroupQuestion(staged.groupQuestion, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            else -> Unit
        }
    }

    suspend fun applySharedDocsFromCloud(docs: List<SharedWidgetDoc>) {
        if (docs.isEmpty()) return
        val docsById = docs.associateBy { it.sharedId }
        val manager = AppWidgetManager.getInstance(context)
        val prefs = context.panoramaStore.data.first()
        val myUid = FirebaseSocialManager.currentUid().orEmpty()
        val myName = FirebaseSocialManager.currentDisplayName()

        // Detectar pings nuevos dirigidos al usuario para vibrar y notificar aunque no haya tocado el widget
        if (myUid.isNotBlank()) {
            val pingDocs = docs.filter { it.widgetType == WidgetType.GROUP_PING.id }
            if (pingDocs.isNotEmpty()) {
                val lastSeenIdKey = stringPreferencesKey("last_seen_ping_id")
                val lastSeenId = prefs[lastSeenIdKey].orEmpty()
                val latestIncoming = pingDocs
                    .flatMap { doc ->
                        SharedPayloadCodec.applyPayloadToState(
                            type = WidgetType.GROUP_PING,
                            payloadJson = doc.payloadJson,
                            sharedId = doc.sharedId,
                            localBase = AllWidgetsState(),
                            currentUid = myUid,
                            memberNames = doc.memberNames
                        ).groupPing.events
                    }
                    .filter { it.toUid == myUid && it.fromUid != myUid }
                    .maxByOrNull { it.timestampMs }

                if (latestIncoming != null && latestIncoming.id != lastSeenId &&
                    (System.currentTimeMillis() - latestIncoming.timestampMs) < 10 * 60 * 1000L
                ) {
                    context.panoramaStore.edit { p -> p[lastSeenIdKey] = latestIncoming.id }
                    PingNotificationHelper.triggerPingFeedback(context, latestIncoming)
                }
            }
        }

        val receiverPairs = listOf(
            WidgetType.GROUP_MOOD to GroupMoodWidgetReceiver::class.java,
            WidgetType.GROUP_NOTE to GroupNoteWidgetReceiver::class.java,
            WidgetType.GROUP_LIST to GroupListWidgetReceiver::class.java,
            WidgetType.GROUP_GOAL to GroupGoalWidgetReceiver::class.java,
            WidgetType.SLEEP to SleepWidgetReceiver::class.java,
            WidgetType.MEMORY_GALLERY to MemoryGalleryWidgetReceiver::class.java,
            WidgetType.GROUP_PING to GroupPingWidgetReceiver::class.java,
            WidgetType.GROUP_QUESTION to GroupQuestionWidgetReceiver::class.java
        )

        receiverPairs.forEach { (type, receiverCls) ->
            val ids = manager.getAppWidgetIds(ComponentName(context, receiverCls))
            ids.forEach { widgetId ->
                val local = readStateForWidget(prefs, widgetId)
                val linkedSharedId = when (type) {
                    WidgetType.GROUP_MOOD -> local.groupMood.sharedId
                    WidgetType.GROUP_NOTE -> local.groupNote.sharedId
                    WidgetType.GROUP_LIST -> local.groupList.sharedId
                    WidgetType.GROUP_GOAL -> local.groupGoal.sharedId
                    WidgetType.SLEEP -> local.sleep.sharedId
                    WidgetType.MEMORY_GALLERY -> local.memoryGallery.sharedId
                    WidgetType.GROUP_PING -> local.groupPing.sharedId
                    WidgetType.GROUP_QUESTION -> local.groupQuestion.sharedId
                    else -> ""
                }
                val doc = docsById[linkedSharedId] ?: return@forEach
                val localPayload = SharedPayloadCodec.encodeFromState(type, local, myUid, myName)
                if (localPayload == doc.payloadJson && doc.memberNames == local.groupPing.memberNames) return@forEach

                val merged = SharedPayloadCodec.applyPayloadToState(
                    type = type,
                    payloadJson = doc.payloadJson,
                    sharedId = doc.sharedId,
                    localBase = local,
                    currentUid = myUid,
                    memberNames = doc.memberNames
                )
                when (type) {
                    WidgetType.GROUP_MOOD -> saveGroupMood(merged.groupMood, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.GROUP_NOTE -> saveGroupNote(merged.groupNote, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.GROUP_LIST -> saveGroupList(merged.groupList, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.GROUP_GOAL -> saveGroupGoal(merged.groupGoal, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.SLEEP -> saveSleep(merged.sleep, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.MEMORY_GALLERY -> saveMemoryGallery(merged.memoryGallery, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.GROUP_PING -> saveGroupPing(merged.groupPing, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.GROUP_QUESTION -> saveGroupQuestion(merged.groupQuestion, widgetId, refresh = true, syncToCloud = false)
                    else -> Unit
                }
            }
        }
    }

    suspend fun cloneWidgetToInstance(type: WidgetType, sourceWidgetId: Int, newWidgetId: Int) {
        if (newWidgetId <= 0) return
        val tpl = getSnapshot(sourceWidgetId)
        when (type) {
            WidgetType.COUNTDOWN -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.countdown.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveCountdown(tpl.countdown.copy(style = tpl.countdown.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.HABIT -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.habit.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveHabit(tpl.habit.copy(style = tpl.habit.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.WATER -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.water.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveWater(tpl.water.copy(style = tpl.water.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.POMODORO -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.pomodoro.style.backgroundImagePath, "${type.id}_$newWidgetId")
                savePomodoro(tpl.pomodoro.copy(style = tpl.pomodoro.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.TODO -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.todo.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveTodo(tpl.todo.copy(style = tpl.todo.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.DAY_SUMMARY -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.daySummary.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveDaySummary(tpl.daySummary.copy(style = tpl.daySummary.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.DEVICE_STATUS -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.deviceStatus.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveDeviceStatus(tpl.deviceStatus.copy(style = tpl.deviceStatus.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.MOOD_QUOTE -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.moodQuote.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveMoodQuote(tpl.moodQuote.copy(style = tpl.moodQuote.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.GROUP_MOOD -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupMood.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupMood(tpl.groupMood.copy(style = tpl.groupMood.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.GROUP_NOTE -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupNote.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupNote(tpl.groupNote.copy(style = tpl.groupNote.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.GROUP_LIST -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupList.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupList(tpl.groupList.copy(style = tpl.groupList.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.GROUP_GOAL -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupGoal.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupGoal(tpl.groupGoal.copy(style = tpl.groupGoal.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.SLEEP -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.sleep.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveSleep(tpl.sleep.copy(style = tpl.sleep.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.MEMORY_GALLERY -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.memoryGallery.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveMemoryGallery(tpl.memoryGallery.copy(style = tpl.memoryGallery.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.GROUP_PING -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupPing.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupPing(tpl.groupPing.copy(style = tpl.groupPing.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.GROUP_QUESTION -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.groupQuestion.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveGroupQuestion(tpl.groupQuestion.copy(style = tpl.groupQuestion.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
        }
    }

    suspend fun deleteWidgetInstance(widgetId: Int) {
        if (widgetId <= 0) return
        val prefix = "w_${widgetId}_"
        context.panoramaStore.edit { prefs ->
            val keysToRemove = prefs.asMap().keys.filter { it.name.startsWith(prefix) }
            keysToRemove.forEach { prefs.remove(it) }
        }
        WidgetBitmapHelper.deleteInstanceImages(context, widgetId)
    }
}
