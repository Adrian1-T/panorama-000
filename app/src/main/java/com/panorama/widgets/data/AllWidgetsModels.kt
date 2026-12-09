package com.panorama.widgets.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class WidgetType(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultSize: WidgetSizePreset,
    val isShareable: Boolean = false,
    val requiresGroup: Boolean = false
) {
    // Widgets personales (únicos del usuario)
    COUNTDOWN("countdown", "Contador de días", "Días para tu próximo evento", WidgetSizePreset.COMPACT_2X2, false, false),
    HABIT("habit", "Hábito diario", "Racha y seguimiento de días", WidgetSizePreset.COMPACT_2X2, false, false),
    WATER("water", "Control de agua", "Vasos y meta diaria en ml", WidgetSizePreset.COMPACT_2X2, false, false),
    POMODORO("pomodoro", "Pomodoro rápido", "Temporizador de enfoque", WidgetSizePreset.COMPACT_2X2, false, false),
    TODO("todo", "Lista de tareas", "Pendientes interactivos", WidgetSizePreset.LARGE_4X2, false, false),
    DAY_SUMMARY("day_summary", "Mi Día", "Clima personal y próxima cita", WidgetSizePreset.LARGE_4X2, false, false),
    DEVICE_STATUS("device_status", "Estado del equipo", "Batería y espacio libre", WidgetSizePreset.WIDE_4X1, false, false),
    MOOD_QUOTE("mood_quote", "Frase & Ánimo", "Frase del día y mood rápido", WidgetSizePreset.WIDE_4X1, false, false),

    // Widgets personales o compartidos
    SLEEP("sleep", "Control de sueño", "Horas dormidas, pausas y desvelos", WidgetSizePreset.COMPACT_2X2, true, false),
    MEMORY_GALLERY("memory_gallery", "Galería de recuerdos", "Polaroid con fecha y nota", WidgetSizePreset.COMPACT_2X2, true, false),

    // Widgets en grupo (solo compartidos)
    GROUP_MOOD("group_mood", "Ánimo en grupo", "Estados kawaii de tus amigos", WidgetSizePreset.LARGE_4X2, true, true),
    GROUP_NOTE("group_note", "Nota / Pizarrón", "Recados e historial por amigo", WidgetSizePreset.COMPACT_2X2, true, true),
    GROUP_LIST("group_list", "Lista compartida", "Tareas o compras en grupo", WidgetSizePreset.LARGE_4X2, true, true),
    GROUP_GOAL("group_goal", "Reto / Meta en grupo", "Progreso y aportes del equipo", WidgetSizePreset.COMPACT_2X2, true, true),
    GROUP_PING("group_ping", "Ping / Toque rápido", "Envía vibración o efecto a un amigo", WidgetSizePreset.WIDE_4X1, true, true),
    GROUP_QUESTION("group_question", "Pregunta del día", "Responde y lee a tus amigos", WidgetSizePreset.LARGE_4X2, true, true)
}

data class CountdownConfig(
    val title: String = "Viaje especial",
    val emoji: String = "🌸",
    val targetDateEpochDay: Long = LocalDate.now().plusDays(42).toEpochDay(),
    val startDateEpochDay: Long = LocalDate.now().minusDays(18).toEpochDay(),
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    fun daysRemaining(today: LocalDate = LocalDate.now()): Long =
        targetDateEpochDay - today.toEpochDay()

    fun formattedDays(today: LocalDate = LocalDate.now()): String {
        val diff = daysRemaining(today)
        return when {
            diff > 0 -> "${diff}d"
            diff == 0L -> "¡Hoy!"
            else -> "+${-diff}d"
        }
    }

    fun formattedDate(): String {
        val date = LocalDate.ofEpochDay(targetDateEpochDay)
        val formatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "MX"))
        return date.format(formatter)
    }

    fun progressFraction(today: LocalDate = LocalDate.now()): Float {
        val total = (targetDateEpochDay - startDateEpochDay).coerceAtLeast(1L)
        val elapsed = (today.toEpochDay() - startDateEpochDay).coerceIn(0L, total)
        return (elapsed.toFloat() / total.toFloat()).coerceIn(0.08f, 1f)
    }
}

data class HabitConfig(
    val title: String = "Leer 20 min",
    val emoji: String = "📖",
    val historyBits: String = "00000000000000",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    val isTodayDone: Boolean
        get() = historyBits.lastOrNull() == '1'

    val currentStreak: Int
        get() {
            val bits = historyBooleans()
            var streak = 0
            val startIdx = if (bits.lastOrNull() == true) bits.lastIndex else bits.lastIndex - 1
            for (i in startIdx downTo 0) {
                if (bits[i]) streak++ else break
            }
            return streak
        }

    fun historyBooleans(): List<Boolean> =
        historyBits.padStart(14, '0').takeLast(14).map { it == '1' }

    fun toggleDay(index: Int): HabitConfig {
        val list = historyBooleans().toMutableList()
        if (index in list.indices) {
            list[index] = !list[index]
        }
        return copy(historyBits = list.joinToString("") { if (it) "1" else "0" })
    }

    fun toggleToday(): HabitConfig = toggleDay(13)
}

enum class WaterDisplayUnit(val id: String, val label: String) {
    ML("ml", "Mililitros (ml)"),
    GLASSES("glasses", "Vasos");

    companion object {
        fun fromId(id: String?): WaterDisplayUnit = entries.find { it.id == id } ?: ML
    }
}

data class WaterConfig(
    val currentMl: Int = 0,
    val goalMl: Int = 2000,
    val stepMl: Int = 250,
    val displayUnit: WaterDisplayUnit = WaterDisplayUnit.ML,
    val lastWaterEpochDay: Long = LocalDate.now().toEpochDay(),
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    val progressFraction: Float
        get() = (currentMl.toFloat() / goalMl.coerceAtLeast(250).toFloat()).coerceIn(0f, 1f)

    val percent: Int
        get() = (progressFraction * 100).toInt()

    fun currentGlasses(): Int = (currentMl / stepMl.coerceAtLeast(50))
    fun goalGlasses(): Int = (goalMl / stepMl.coerceAtLeast(50)).coerceAtLeast(1)

    fun formattedValue(): String = when (displayUnit) {
        WaterDisplayUnit.ML -> "$currentMl ml"
        WaterDisplayUnit.GLASSES -> {
            val g = currentGlasses()
            if (g == 1) "1 vaso" else "$g vasos"
        }
    }

    fun formattedGoal(): String = when (displayUnit) {
        WaterDisplayUnit.ML -> "Meta: $goalMl ml"
        WaterDisplayUnit.GLASSES -> "Meta: ${goalGlasses()} vasos (${stepMl}ml)"
    }

    fun minusLabel(): String = when (displayUnit) {
        WaterDisplayUnit.ML -> "-$stepMl"
        WaterDisplayUnit.GLASSES -> "-1 vaso"
    }

    fun plusLabel(): String = when (displayUnit) {
        WaterDisplayUnit.ML -> "+$stepMl"
        WaterDisplayUnit.GLASSES -> "+1 vaso"
    }
}

data class PomodoroConfig(
    val focusMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val completedSessions: Int = 1,
    val targetSessions: Int = 4,
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    fun effectiveRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        if (!isRunning || lastUpdatedEpochMs <= 0L) return remainingSeconds.coerceAtLeast(0)
        val elapsedSec = ((nowMs - lastUpdatedEpochMs) / 1000L).toInt().coerceAtLeast(0)
        return (remainingSeconds - elapsedSec).coerceAtLeast(0)
    }

    fun formattedTime(nowMs: Long = System.currentTimeMillis()): String {
        val sec = effectiveRemainingSeconds(nowMs)
        val m = sec / 60
        val s = sec % 60
        return "%02d:%02d".format(m, s)
    }
}

data class TodoItemData(
    val id: String,
    val text: String,
    val done: Boolean
)

data class TodoConfig(
    val title: String = "Tareas de hoy",
    val items: List<TodoItemData> = listOf(
        TodoItemData("1", "Elegir fondo con foto", true),
        TodoItemData("2", "Probar widget en inicio", false),
        TodoItemData("3", "Tomar 2L de agua", false)
    ),
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
) {
    val doneCount: Int get() = items.count { it.done }
}

data class DayEventItem(
    val id: String,
    val title: String,
    val place: String,
    val done: Boolean = false
)

data class DaySummaryConfig(
    val weatherEmoji: String = "☀️",
    val temperature: String = "22°C",
    val weatherDesc: String = "Despejado · Máx 25°",
    val locationName: String = "",
    val useLiveWeather: Boolean = true,
    val lastWeatherSyncMs: Long = 0L,
    val events: List<DayEventItem> = listOf(
        DayEventItem("1", "16:00 · Revisión de diseño", "Sala Virtual", false)
    ),
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
) {
    fun displayDescription(): String =
        if (locationName.isNotBlank()) "$locationName · $weatherDesc" else weatherDesc
}

data class DeviceStatusConfig(
    val showStorage: Boolean = true,
    val showBluetooth: Boolean = true,
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.WIDE_4X1)
)

data class MoodQuoteConfig(
    val quotes: List<String> = listOf(
        "Hecho es mejor que perfecto: lanza primero, pule después.",
        "Un pequeño paso hoy vale más que mil planes mañana.",
        "Respira hondo, vas por buen camino."
    ),
    val currentQuoteIndex: Int = 0,
    val moods: List<String> = CuteMoodCatalog.defaultSelectedIds,
    val selectedMood: String = "cute_01",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.WIDE_4X1)
) {
    val activeQuote: String
        get() = if (quotes.isEmpty()) "Un paso a la vez."
        else quotes[currentQuoteIndex.mod(quotes.size)]

    fun nextQuote(): MoodQuoteConfig =
        if (quotes.size <= 1) this
        else copy(currentQuoteIndex = (currentQuoteIndex + 1) % quotes.size)
}

// ==========================================
// Nuevos Widgets en Grupo
// ==========================================

data class GroupMoodMemberEntry(
    val uid: String,
    val name: String,
    val moodId: String = "cute_01",
    val statusText: String = "",
    val updatedAtMs: Long = 0L
)

data class GroupMoodConfig(
    val title: String = "Ánimo del grupo",
    val myMoodId: String = "cute_01",
    val myStatusText: String = "¡Con toda la energía!",
    val entries: List<GroupMoodMemberEntry> = emptyList(),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
)

data class GroupNoteHistoryItem(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val text: String,
    val createdAtMs: Long = 0L
)

data class GroupNoteConfig(
    val title: String = "Pizarrón",
    val currentText: String = "¡Dejen un recado o nota linda aquí!",
    val authorUid: String = "",
    val authorName: String = "Tú",
    val updatedAtMs: Long = 0L,
    val history: List<GroupNoteHistoryItem> = emptyList(),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetSizePreset.COMPACT_2X2.let {
        WidgetStyleConfig(sizePreset = it)
    }
)

enum class GroupListMode(val id: String, val label: String) {
    TASKS("tasks", "Tareas"),
    SHOPPING("shopping", "Súper / Compras");

    companion object {
        fun fromId(id: String?): GroupListMode = entries.find { it.id == id } ?: SHOPPING
    }
}

data class GroupListItemData(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val addedByName: String = ""
)

data class GroupListConfig(
    val title: String = "Lista del súper",
    val mode: GroupListMode = GroupListMode.SHOPPING,
    val items: List<GroupListItemData> = listOf(
        GroupListItemData("1", "Leche y café", false, "Tú"),
        GroupListItemData("2", "Pan dulce", true, "Tú"),
        GroupListItemData("3", "Fruta fresca", false, "Tú")
    ),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
) {
    val doneCount: Int get() = items.count { it.done }
}

data class GroupGoalConfig(
    val title: String = "Meta del equipo",
    val emoji: String = "🎯",
    val unit: String = "pts",
    val targetValue: Int = 100,
    val stepAmount: Int = 10,
    val contributions: Map<String, Int> = mapOf("local" to 20),
    val contributorNames: Map<String, String> = mapOf("local" to "Tú"),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    val totalProgress: Int get() = contributions.values.sum().coerceAtLeast(0)
    val progressFraction: Float
        get() = (totalProgress.toFloat() / targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val percent: Int get() = (progressFraction * 100).toInt()
}

// ==========================================
// Control de sueño y Galería Polaroid (Personal o Compartido)
// ==========================================

data class SleepWakeGap(
    val startMs: Long,
    val endMs: Long
) {
    val durationMinutes: Int
        get() = ((endMs - startMs).coerceAtLeast(0L) / 60_000L).toInt()
}

data class SleepRecord(
    val epochDay: Long,
    val bedTimeMs: Long,
    val wakeTimeMs: Long,
    val pauses: List<SleepWakeGap> = emptyList(),
    val autoDetected: Boolean = false,
    val uid: String = "local",
    val name: String = "Tú"
) {
    val pausedMinutes: Int
        get() = pauses.sumOf { it.durationMinutes }.coerceAtLeast(0)

    val netSleepMinutes: Int
        get() {
            val totalMin = ((wakeTimeMs - bedTimeMs).coerceAtLeast(0L) / 60_000L).toInt()
            return (totalMin - pausedMinutes).coerceAtLeast(0)
        }

    val isLateNight: Boolean
        get() {
            if (bedTimeMs <= 0L) return false
            val z = java.time.Instant.ofEpochMilli(bedTimeMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
            return (z.hour == 0 && z.minute >= 15) || z.hour in 1..5
        }

    fun formattedDuration(): String {
        val h = netSleepMinutes / 60
        val m = netSleepMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun formattedWindow(): String {
        val fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm", Locale("es", "MX"))
        val bed = java.time.Instant.ofEpochMilli(bedTimeMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(fmt)
        val wake = java.time.Instant.ofEpochMilli(wakeTimeMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(fmt)
        return "$bed → $wake"
    }
}

data class SleepConfig(
    val title: String = "Control de sueño",
    val goalHours: Float = 8f,
    val autoDetectEnabled: Boolean = true,
    val isSleepingNow: Boolean = false,
    val currentBedTimeMs: Long = 0L,
    val records: List<SleepRecord> = emptyList(),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    fun latestFor(uid: String): SleepRecord? {
        val own = records.filter { it.uid == uid }.maxByOrNull { it.epochDay }
        return own ?: records.maxByOrNull { it.epochDay }
    }
}

data class MemoryPhotoItem(
    val id: String,
    val caption: String = "",
    val dateLabel: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val localImagePath: String = "",
    val imageBase64: String = "",
    val authorName: String = "Tú"
)

data class MemoryGalleryConfig(
    val title: String = "Recuerdos",
    val photos: List<MemoryPhotoItem> = emptyList(),
    val activeIndex: Int = 0,
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    val activePhoto: MemoryPhotoItem?
        get() = if (photos.isEmpty()) null else photos[activeIndex.mod(photos.size)]

    fun nextPhoto(): MemoryGalleryConfig =
        if (photos.size <= 1) this else copy(activeIndex = (activeIndex + 1) % photos.size)
}

// ==========================================
// Nuevos solo compartidos: Ping y Pregunta del día
// ==========================================

enum class PingEffectType(val id: String, val emoji: String, val label: String) {
    HEART("heart", "❤️", "Corazón"),
    SAKURA("sakura", "🌸", "Cerezo"),
    COFFEE("coffee", "☕", "Café"),
    BUZZ("buzz", "⚡", "Zumbido");

    companion object {
        fun fromId(id: String?): PingEffectType = entries.find { it.id == id } ?: SAKURA
    }
}

data class GroupPingEvent(
    val id: String,
    val fromUid: String,
    val fromName: String,
    val toUid: String,
    val toName: String,
    val effectId: String,
    val timestampMs: Long
)

data class GroupPingConfig(
    val title: String = "Toque rápido",
    val selectedEffectId: String = PingEffectType.SAKURA.id,
    val memberNames: Map<String, String> = emptyMap(),
    val events: List<GroupPingEvent> = emptyList(),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.WIDE_4X1)
)

data class DailyQuestionAnswer(
    val uid: String,
    val name: String,
    val answer: String,
    val updatedAtMs: Long = 0L
)

data class DailyQuestionDay(
    val epochDay: Long,
    val question: String,
    val answers: List<DailyQuestionAnswer> = emptyList()
)

object DailyQuestionBank {
    val questions = listOf(
        "¿Qué canción traes pegada hoy?",
        "¿Qué desayunaste hoy?",
        "¿Cuál ha sido el mejor momento de tu día?",
        "¿Café, té o agua para sobrevivir hoy?",
        "¿Qué serie, video o peli traes en mente?",
        "¿Con qué emoji describes tu energía de hoy?",
        "¿Qué antojo tienes ahorita?",
        "¿A qué hora te dormiste ayer?",
        "¿Qué pendiente te urge terminar hoy?",
        "¿Qué cosa pequeña te sacó una sonrisa hoy?",
        "Si pudieras teletransportarte ahora, ¿a dónde irías?",
        "¿Qué fue lo último que compraste o quieres comprar?",
        "¿Qué plan te gustaría armar este fin de semana?",
        "¿Playa, bosque o sillón con cobija hoy?",
        "¿Qué comida no te cansarías de comer nunca?",
        "¿Qué estás aprendiendo o practicando últimamente?",
        "¿Cuál es tu mood del 1 al 10 hoy y por qué?",
        "¿Qué foto o meme define tu semana?",
        "¿Dulce o salado para el snack de hoy?",
        "¿Qué lugar de tu ciudad te da más paz?"
    )

    fun questionFor(epochDay: Long, seed: String = ""): String {
        val offset = kotlin.math.abs(seed.hashCode()) % questions.size
        val idx = ((epochDay % questions.size).toInt() + offset).mod(questions.size)
        return questions[idx]
    }
}

data class GroupQuestionConfig(
    val title: String = "Pregunta del día",
    val days: List<DailyQuestionDay> = emptyList(),
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
) {
    fun todayQuestion(today: LocalDate = LocalDate.now()): DailyQuestionDay {
        val epoch = today.toEpochDay()
        return days.find { it.epochDay == epoch }
            ?: DailyQuestionDay(
                epochDay = epoch,
                question = DailyQuestionBank.questionFor(epoch, sharedId)
            )
    }
}

data class AllWidgetsState(
    val countdown: CountdownConfig = CountdownConfig(),
    val habit: HabitConfig = HabitConfig(),
    val water: WaterConfig = WaterConfig(),
    val pomodoro: PomodoroConfig = PomodoroConfig(),
    val todo: TodoConfig = TodoConfig(),
    val daySummary: DaySummaryConfig = DaySummaryConfig(),
    val deviceStatus: DeviceStatusConfig = DeviceStatusConfig(),
    val moodQuote: MoodQuoteConfig = MoodQuoteConfig(),
    val sleep: SleepConfig = SleepConfig(),
    val memoryGallery: MemoryGalleryConfig = MemoryGalleryConfig(),
    val groupMood: GroupMoodConfig = GroupMoodConfig(),
    val groupNote: GroupNoteConfig = GroupNoteConfig(),
    val groupList: GroupListConfig = GroupListConfig(),
    val groupGoal: GroupGoalConfig = GroupGoalConfig(),
    val groupPing: GroupPingConfig = GroupPingConfig(),
    val groupQuestion: GroupQuestionConfig = GroupQuestionConfig()
)
