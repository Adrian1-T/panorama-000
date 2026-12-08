package com.panorama.widgets.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class WidgetType(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultSize: WidgetSizePreset,
    val isShareable: Boolean = true
) {
    COUNTDOWN("countdown", "Contador de días", "Días para tu próximo evento", WidgetSizePreset.COMPACT_2X2, true),
    HABIT("habit", "Hábito diario", "Racha y seguimiento de días", WidgetSizePreset.COMPACT_2X2, true),
    WATER("water", "Control de agua", "Vasos y meta diaria en ml", WidgetSizePreset.COMPACT_2X2, true),
    POMODORO("pomodoro", "Pomodoro rápido", "Temporizador de enfoque", WidgetSizePreset.COMPACT_2X2, false),
    TODO("todo", "Lista de tareas", "Pendientes interactivos", WidgetSizePreset.LARGE_4X2, true),
    DAY_SUMMARY("day_summary", "Mi Día", "Clima personal y próxima cita", WidgetSizePreset.LARGE_4X2, true),
    DEVICE_STATUS("device_status", "Estado del equipo", "Batería y espacio libre", WidgetSizePreset.WIDE_4X1, false),
    MOOD_QUOTE("mood_quote", "Frase & Ánimo", "Frase del día y mood rápido", WidgetSizePreset.WIDE_4X1, true)
}

data class CountdownConfig(
    val title: String = "Viaje especial",
    val emoji: String = "🌸",
    val targetDateEpochDay: Long = LocalDate.now().plusDays(42).toEpochDay(),
    val startDateEpochDay: Long = LocalDate.now().minusDays(18).toEpochDay(),
    val sharedId: String = "",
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
    val historyBits: String = "00000000000000", // 14 días desde 0, el último es hoy
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.COMPACT_2X2)
) {
    val isTodayDone: Boolean
        get() = historyBits.lastOrNull() == '1'

    val currentStreak: Int
        get() {
            val bits = historyBooleans()
            var streak = 0
            // Contar racha consecutiva desde hoy (o desde ayer si hoy aún no se marca)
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
    val sharedId: String = "",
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
    val sharedId: String = "",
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
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.LARGE_4X2)
) {
    fun displayDescription(): String =
        if (locationName.isNotBlank()) "$locationName · $weatherDesc" else weatherDesc
}

data class DeviceStatusConfig(
    val showStorage: Boolean = true,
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
    val sharedId: String = "",
    val style: WidgetStyleConfig = WidgetStyleConfig(sizePreset = WidgetSizePreset.WIDE_4X1)
) {
    val activeQuote: String
        get() = if (quotes.isEmpty()) "Un paso a la vez."
        else quotes[currentQuoteIndex.mod(quotes.size)]

    fun nextQuote(): MoodQuoteConfig =
        if (quotes.size <= 1) this
        else copy(currentQuoteIndex = (currentQuoteIndex + 1) % quotes.size)
}

data class AllWidgetsState(
    val countdown: CountdownConfig = CountdownConfig(),
    val habit: HabitConfig = HabitConfig(),
    val water: WaterConfig = WaterConfig(),
    val pomodoro: PomodoroConfig = PomodoroConfig(),
    val todo: TodoConfig = TodoConfig(),
    val daySummary: DaySummaryConfig = DaySummaryConfig(),
    val deviceStatus: DeviceStatusConfig = DeviceStatusConfig(),
    val moodQuote: MoodQuoteConfig = MoodQuoteConfig()
)
