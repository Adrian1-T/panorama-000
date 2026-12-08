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
import com.panorama.widgets.data.history.PanoramaDatabase
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.SharedPayloadCodec
import com.panorama.widgets.data.social.SharedWidgetDoc
import com.panorama.widgets.data.weather.WeatherFetchResult
import com.panorama.widgets.data.weather.WeatherLocationService
import com.panorama.widgets.widget.CountdownWidget
import com.panorama.widgets.widget.CountdownWidgetReceiver
import com.panorama.widgets.widget.DaySummaryWidget
import com.panorama.widgets.widget.DaySummaryWidgetReceiver
import com.panorama.widgets.widget.DeviceStatusWidget
import com.panorama.widgets.widget.HabitWidget
import com.panorama.widgets.widget.HabitWidgetReceiver
import com.panorama.widgets.widget.MoodQuoteWidget
import com.panorama.widgets.widget.MoodQuoteWidgetReceiver
import com.panorama.widgets.widget.PomodoroWidget
import com.panorama.widgets.widget.TodoWidget
import com.panorama.widgets.widget.TodoWidgetReceiver
import com.panorama.widgets.widget.WaterWidget
import com.panorama.widgets.widget.WaterWidgetReceiver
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
            reminderHour = sp.getInt("daily_reminder_hour", 20).coerceIn(7, 23)
        )
    }

    val appSettingsFlow: Flow<AppSettings> = context.panoramaStore.data.map { prefs ->
        val legacyDark = prefs[booleanPreferencesKey("app_dark_theme")] ?: false
        val defaultMode = if (legacyDark) AppThemeMode.DARK_PLUM else AppThemeMode.LAVENDER_LIGHT
        AppSettings(
            themeMode = AppThemeMode.fromId(prefs[stringPreferencesKey("app_theme_mode")] ?: defaultMode.id),
            accentPreset = AppAccentPreset.fromId(prefs[stringPreferencesKey("app_accent")]),
            showSplashCherry = prefs[booleanPreferencesKey("app_splash_cherry")] ?: true,
            dailyReminderEnabled = prefs[booleanPreferencesKey("app_daily_reminder")] ?: false,
            reminderHour = (prefs[intPreferencesKey("app_daily_reminder_hour")] ?: 20).coerceIn(7, 23)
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
            .apply()

        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("app_theme_mode")] = settings.themeMode.id
            prefs[booleanPreferencesKey("app_dark_theme")] = settings.themeMode.isDark
            prefs[stringPreferencesKey("app_accent")] = settings.accentPreset.id
            prefs[booleanPreferencesKey("app_splash_cherry")] = settings.showSplashCherry
            prefs[booleanPreferencesKey("app_daily_reminder")] = settings.dailyReminderEnabled
            prefs[intPreferencesKey("app_daily_reminder_hour")] = safeHour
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

    private fun readStateForWidget(prefs: Preferences, widgetId: Int): AllWidgetsState {
        val cdDefault = CountdownConfig()
        val countdown = CountdownConfig(
            title = readStr(prefs, widgetId, "countdown_title") ?: cdDefault.title,
            emoji = readStr(prefs, widgetId, "countdown_emoji") ?: cdDefault.emoji,
            targetDateEpochDay = readLong(prefs, widgetId, "countdown_target_epoch_day") ?: cdDefault.targetDateEpochDay,
            startDateEpochDay = readLong(prefs, widgetId, "countdown_start_epoch_day") ?: cdDefault.startDateEpochDay,
            sharedId = readStr(prefs, widgetId, "countdown_shared_id") ?: "",
            style = readStyle(prefs, "countdown", WidgetSizePreset.COMPACT_2X2, widgetId)
        )

        val habitDefault = HabitConfig()
        val habit = HabitConfig(
            title = readStr(prefs, widgetId, "habit_title") ?: habitDefault.title,
            emoji = readStr(prefs, widgetId, "habit_emoji") ?: habitDefault.emoji,
            historyBits = readStr(prefs, widgetId, "habit_bits") ?: habitDefault.historyBits,
            sharedId = readStr(prefs, widgetId, "habit_shared_id") ?: "",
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
            sharedId = readStr(prefs, widgetId, "water_shared_id") ?: "",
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
            sharedId = readStr(prefs, widgetId, "todo_shared_id") ?: "",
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
            sharedId = readStr(prefs, widgetId, "day_shared_id") ?: "",
            style = readStyle(prefs, "day", WidgetSizePreset.LARGE_4X2, widgetId)
        )

        val deviceDefault = DeviceStatusConfig()
        val deviceStatus = DeviceStatusConfig(
            showStorage = readBool(prefs, widgetId, "device_show_storage") ?: deviceDefault.showStorage,
            style = readStyle(prefs, "device", WidgetSizePreset.WIDE_4X1, widgetId)
        )

        val moodDefault = MoodQuoteConfig()
        val moodQuote = MoodQuoteConfig(
            quotes = parseQuotes(readStr(prefs, widgetId, "mood_quotes"), readStr(prefs, widgetId, "mood_quote")),
            currentQuoteIndex = readInt(prefs, widgetId, "mood_quote_idx") ?: 0,
            moods = parseMoodEmojis(readStr(prefs, widgetId, "mood_emojis_list")),
            selectedMood = CuteMoodCatalog.normalizeId(readStr(prefs, widgetId, "mood_selected") ?: moodDefault.selectedMood),
            sharedId = readStr(prefs, widgetId, "mood_shared_id") ?: "",
            style = readStyle(prefs, "mood", WidgetSizePreset.WIDE_4X1, widgetId)
        )

        return AllWidgetsState(
            countdown = countdown,
            habit = habit,
            water = water,
            pomodoro = pomodoro,
            todo = todo,
            daySummary = daySummary,
            deviceStatus = deviceStatus,
            moodQuote = moodQuote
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
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}countdown_title")] = config.title.ifBlank { "Mi evento" }
            prefs[stringPreferencesKey("${p}countdown_emoji")] = config.emoji.ifBlank { "🌸" }
            prefs[longPreferencesKey("${p}countdown_target_epoch_day")] = config.targetDateEpochDay
            prefs[longPreferencesKey("${p}countdown_start_epoch_day")] = minOf(config.startDateEpochDay, todayEpoch)
            prefs[stringPreferencesKey("${p}countdown_shared_id")] = config.sharedId
            writeStyle(prefs, "countdown", config.style, widgetId)
        }
        if (refresh) refreshWidget(CountdownWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(config.sharedId, WidgetType.COUNTDOWN, AllWidgetsState(countdown = config))
        }
    }

    suspend fun saveHabit(
        config: HabitConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}habit_title")] = config.title.ifBlank { "Mi hábito" }
            prefs[stringPreferencesKey("${p}habit_emoji")] = config.emoji.ifBlank { "📖" }
            prefs[stringPreferencesKey("${p}habit_bits")] = config.historyBits
            prefs[stringPreferencesKey("${p}habit_shared_id")] = config.sharedId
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
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(config.sharedId, WidgetType.HABIT, AllWidgetsState(habit = config))
        }
    }

    suspend fun saveWater(
        config: WaterConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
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
            prefs[stringPreferencesKey("${p}water_shared_id")] = config.sharedId
            writeStyle(prefs, "water", config.style, widgetId)
            if (widgetId > 0) {
                prefs[intPreferencesKey("water_goal")] = safeGoal
                prefs[intPreferencesKey("water_step")] = safeStep
                prefs[stringPreferencesKey("water_unit")] = config.displayUnit.id
            }
        }
        updateHistoryForDay(epochDay = today, waterMl = safeMl)
        if (refresh && widgetId >= 0) refreshWidget(WaterWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(config.sharedId, WidgetType.WATER, AllWidgetsState(water = config.copy(currentMl = safeMl)))
        }
    }

    suspend fun savePomodoro(config: PomodoroConfig, widgetId: Int = 0, refresh: Boolean = true) {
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
        if (refresh) refreshWidget(PomodoroWidget(), widgetId)
    }

    suspend fun saveTodo(
        config: TodoConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}todo_title")] = config.title.ifBlank { "Tareas" }
            prefs[stringPreferencesKey("${p}todo_items")] = encodeTodos(config.items)
            prefs[stringPreferencesKey("${p}todo_shared_id")] = config.sharedId
            writeStyle(prefs, "todo", config.style, widgetId)
        }
        if (refresh) refreshWidget(TodoWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(config.sharedId, WidgetType.TODO, AllWidgetsState(todo = config))
        }
    }

    suspend fun saveDaySummary(
        config: DaySummaryConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
    ) {
        val p = instPrefix(widgetId)
        context.panoramaStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}day_weather_emoji")] = config.weatherEmoji.ifBlank { "☀️" }
            prefs[stringPreferencesKey("${p}day_temp")] = config.temperature.ifBlank { "22°C" }
            prefs[stringPreferencesKey("${p}day_weather_desc")] = config.weatherDesc.ifBlank { "Despejado" }
            prefs[stringPreferencesKey("${p}day_location_name")] = config.locationName.trim()
            prefs[booleanPreferencesKey("${p}day_use_live_weather")] = config.useLiveWeather
            prefs[longPreferencesKey("${p}day_last_weather_ms")] = config.lastWeatherSyncMs
            prefs[stringPreferencesKey("${p}day_events")] = encodeDayEvents(config.events)
            prefs[stringPreferencesKey("${p}day_shared_id")] = config.sharedId
            writeStyle(prefs, "day", config.style, widgetId)
        }
        if (refresh) refreshWidget(DaySummaryWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(config.sharedId, WidgetType.DAY_SUMMARY, AllWidgetsState(daySummary = config))
        }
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
                    refresh = refreshWidgetAfter,
                    syncToCloud = false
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
                    refresh = false,
                    syncToCloud = false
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
                            refresh = false,
                            syncToCloud = false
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
            writeStyle(prefs, "device", config.style, widgetId)
        }
        if (refresh) refreshWidget(DeviceStatusWidget(), widgetId)
    }

    suspend fun saveMoodQuote(
        config: MoodQuoteConfig,
        widgetId: Int = 0,
        refresh: Boolean = true,
        syncToCloud: Boolean = true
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
            prefs[stringPreferencesKey("${p}mood_shared_id")] = config.sharedId
            writeStyle(prefs, "mood", config.style, widgetId)
        }
        updateHistoryForDay(epochDay = LocalDate.now().toEpochDay(), moodEmoji = selectedNormalized)
        if (refresh) refreshWidget(MoodQuoteWidget(), widgetId)
        if (syncToCloud && widgetId >= 0 && config.sharedId.isNotBlank()) {
            FirebaseSocialManager.pushSharedPayload(
                config.sharedId,
                WidgetType.MOOD_QUOTE,
                AllWidgetsState(
                    moodQuote = config.copy(
                        quotes = cleanQuotes,
                        moods = cleanMoods,
                        selectedMood = selectedNormalized
                    )
                )
            )
        }
    }

    suspend fun rotateMoodQuote(widgetId: Int = 0, refresh: Boolean = true) {
        val current = getSnapshot(widgetId).moodQuote
        if (current.quotes.size > 1) {
            saveMoodQuote(current.nextQuote(), widgetId = widgetId, refresh = refresh)
        }
    }

    suspend fun stagePendingSharedWidget(doc: SharedWidgetDoc) {
        val type = WidgetType.entries.find { it.id == doc.widgetType } ?: return
        val staged = SharedPayloadCodec.applyPayloadToState(
            type = type,
            payloadJson = doc.payloadJson,
            sharedId = doc.sharedId,
            localBase = AllWidgetsState()
        )
        when (type) {
            WidgetType.COUNTDOWN -> saveCountdown(staged.countdown, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.HABIT -> saveHabit(staged.habit, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.WATER -> saveWater(staged.water, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.TODO -> saveTodo(staged.todo, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.DAY_SUMMARY -> saveDaySummary(staged.daySummary, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.MOOD_QUOTE -> saveMoodQuote(staged.moodQuote, PENDING_PIN_WIDGET_ID, refresh = false, syncToCloud = false)
            WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> Unit
        }
    }

    suspend fun applySharedDocsFromCloud(docs: List<SharedWidgetDoc>) {
        if (docs.isEmpty()) return
        val docsById = docs.associateBy { it.sharedId }
        val manager = AppWidgetManager.getInstance(context)
        val prefs = context.panoramaStore.data.first()

        val receiverPairs = listOf(
            WidgetType.COUNTDOWN to CountdownWidgetReceiver::class.java,
            WidgetType.HABIT to HabitWidgetReceiver::class.java,
            WidgetType.WATER to WaterWidgetReceiver::class.java,
            WidgetType.TODO to TodoWidgetReceiver::class.java,
            WidgetType.DAY_SUMMARY to DaySummaryWidgetReceiver::class.java,
            WidgetType.MOOD_QUOTE to MoodQuoteWidgetReceiver::class.java
        )

        receiverPairs.forEach { (type, receiverCls) ->
            val ids = manager.getAppWidgetIds(ComponentName(context, receiverCls))
            ids.forEach { widgetId ->
                val local = readStateForWidget(prefs, widgetId)
                val linkedSharedId = when (type) {
                    WidgetType.COUNTDOWN -> local.countdown.sharedId
                    WidgetType.HABIT -> local.habit.sharedId
                    WidgetType.WATER -> local.water.sharedId
                    WidgetType.TODO -> local.todo.sharedId
                    WidgetType.DAY_SUMMARY -> local.daySummary.sharedId
                    WidgetType.MOOD_QUOTE -> local.moodQuote.sharedId
                    else -> ""
                }
                val doc = docsById[linkedSharedId] ?: return@forEach
                val localPayload = SharedPayloadCodec.encodeFromState(type, local)
                if (localPayload == doc.payloadJson) return@forEach

                val merged = SharedPayloadCodec.applyPayloadToState(
                    type = type,
                    payloadJson = doc.payloadJson,
                    sharedId = doc.sharedId,
                    localBase = local
                )
                when (type) {
                    WidgetType.COUNTDOWN -> saveCountdown(merged.countdown, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.HABIT -> saveHabit(merged.habit, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.WATER -> saveWater(merged.water, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.TODO -> saveTodo(merged.todo, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.DAY_SUMMARY -> saveDaySummary(merged.daySummary, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.MOOD_QUOTE -> saveMoodQuote(merged.moodQuote, widgetId, refresh = true, syncToCloud = false)
                    WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> Unit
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
                saveCountdown(tpl.countdown.copy(style = tpl.countdown.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.HABIT -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.habit.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveHabit(tpl.habit.copy(style = tpl.habit.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.WATER -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.water.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveWater(tpl.water.copy(style = tpl.water.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.POMODORO -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.pomodoro.style.backgroundImagePath, "${type.id}_$newWidgetId")
                savePomodoro(tpl.pomodoro.copy(style = tpl.pomodoro.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.TODO -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.todo.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveTodo(tpl.todo.copy(style = tpl.todo.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.DAY_SUMMARY -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.daySummary.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveDaySummary(tpl.daySummary.copy(style = tpl.daySummary.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
            }
            WidgetType.DEVICE_STATUS -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.deviceStatus.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveDeviceStatus(tpl.deviceStatus.copy(style = tpl.deviceStatus.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true)
            }
            WidgetType.MOOD_QUOTE -> {
                val img = WidgetBitmapHelper.copyWidgetImage(context, tpl.moodQuote.style.backgroundImagePath, "${type.id}_$newWidgetId")
                saveMoodQuote(tpl.moodQuote.copy(style = tpl.moodQuote.style.copy(backgroundImagePath = img)), newWidgetId, refresh = true, syncToCloud = false)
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
