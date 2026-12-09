package com.panorama.widgets.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.CountdownConfig
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.DailyQuestionAnswer
import com.panorama.widgets.data.DailyQuestionBank
import com.panorama.widgets.data.DailyQuestionDay
import com.panorama.widgets.data.DeviceMetricsHelper
import com.panorama.widgets.data.GroupGoalConfig
import com.panorama.widgets.data.GroupListConfig
import com.panorama.widgets.data.GroupMoodConfig
import com.panorama.widgets.data.GroupMoodMemberEntry
import com.panorama.widgets.data.GroupNoteConfig
import com.panorama.widgets.data.GroupNoteHistoryItem
import com.panorama.widgets.data.GroupPingConfig
import com.panorama.widgets.data.GroupQuestionConfig
import com.panorama.widgets.data.MemoryGalleryConfig
import com.panorama.widgets.data.MemoryPhotoItem
import com.panorama.widgets.data.PingEffectType
import com.panorama.widgets.data.SleepConfig
import com.panorama.widgets.data.SleepRecord
import com.panorama.widgets.data.SleepWakeGap
import com.panorama.widgets.data.WaterConfig
import com.panorama.widgets.data.WaterDisplayUnit
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.history.DailyHistoryEntity
import com.panorama.widgets.data.history.DaySummaryDayLog
import com.panorama.widgets.data.history.GroupGoalLogEntry
import com.panorama.widgets.data.history.GroupListLogEntry
import com.panorama.widgets.data.history.GroupMoodLogEntry
import com.panorama.widgets.data.history.TodoDayLog
import com.panorama.widgets.data.history.WidgetHistoryLogs
import com.panorama.widgets.data.sleep.SleepDetectorHelper
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.SharedPayloadCodec
import com.panorama.widgets.data.social.SocialUiState
import com.panorama.widgets.widget.WidgetBitmapHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WidgetHistoryScreen(
    type: WidgetType,
    widgetId: Int,
    allState: AllWidgetsState,
    historyEntries: List<DailyHistoryEntity>,
    firstInstallEpochDay: Long,
    widgetLogs: WidgetHistoryLogs,
    socialState: SocialUiState,
    repository: WidgetsRepository,
    onBack: () -> Unit,
    onOpenConfig: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(type, widgetId) {
        if (type == WidgetType.DEVICE_STATUS) {
            val metrics = DeviceMetricsHelper.read(context)
            repository.recordDeviceStatusSnapshot(metrics, force = false)
        } else if (type == WidgetType.SLEEP) {
            repository.syncAutoSleepIfEnabled(widgetId)
        }
    }

    val widgetTitle = when (type) {
        WidgetType.COUNTDOWN -> allState.countdown.title.ifBlank { type.title }
        WidgetType.HABIT -> allState.habit.title.ifBlank { type.title }
        WidgetType.TODO -> allState.todo.title.ifBlank { type.title }
        WidgetType.SLEEP -> allState.sleep.title.ifBlank { type.title }
        WidgetType.MEMORY_GALLERY -> allState.memoryGallery.title.ifBlank { type.title }
        WidgetType.GROUP_MOOD -> allState.groupMood.title.ifBlank { type.title }
        WidgetType.GROUP_NOTE -> allState.groupNote.title.ifBlank { type.title }
        WidgetType.GROUP_LIST -> allState.groupList.title.ifBlank { type.title }
        WidgetType.GROUP_GOAL -> allState.groupGoal.title.ifBlank { type.title }
        WidgetType.GROUP_PING -> allState.groupPing.title.ifBlank { type.title }
        WidgetType.GROUP_QUESTION -> allState.groupQuestion.title.ifBlank { type.title }
        else -> type.title
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Barra superior
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = colors.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = widgetTitle,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Historial · ${type.title}",
                        fontSize = 11.5.sp,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.primaryContainer,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    IconButton(
                        onClick = onOpenConfig,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configurar widget",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (type) {
                    WidgetType.COUNTDOWN -> CountdownHistoryContent(allState.countdown)
                    WidgetType.HABIT -> DailyCalendarHistoryContent(
                        category = HistoryCategory.HABIT,
                        historyEntries = historyEntries,
                        firstInstallEpochDay = firstInstallEpochDay,
                        waterConfig = allState.water
                    )
                    WidgetType.WATER -> DailyCalendarHistoryContent(
                        category = HistoryCategory.WATER,
                        historyEntries = historyEntries,
                        firstInstallEpochDay = firstInstallEpochDay,
                        waterConfig = allState.water
                    )
                    WidgetType.MOOD_QUOTE -> DailyCalendarHistoryContent(
                        category = HistoryCategory.MOOD,
                        historyEntries = historyEntries,
                        firstInstallEpochDay = firstInstallEpochDay,
                        waterConfig = allState.water
                    )
                    WidgetType.POMODORO -> PomodoroHistoryContent(
                        logs = widgetLogs,
                        focusMinutes = allState.pomodoro.focusMinutes,
                        completedSessions = allState.pomodoro.completedSessions,
                        onLogSession = {
                            scope.launch {
                                repository.recordPomodoroSession(
                                    durationMinutes = allState.pomodoro.focusMinutes,
                                    label = "Sesión manual (${allState.pomodoro.focusMinutes} min)"
                                )
                                snackbarHostState.showSnackbar("Sesión registrada")
                            }
                        }
                    )
                    WidgetType.TODO -> TodoHistoryContent(
                        config = allState.todo,
                        logs = widgetLogs.todoDayLogs
                    )
                    WidgetType.DAY_SUMMARY -> DaySummaryHistoryContent(
                        config = allState.daySummary,
                        logs = widgetLogs.daySummaryLogs
                    )
                    WidgetType.DEVICE_STATUS -> DeviceStatusHistoryContent(
                        logs = widgetLogs
                    )
                    WidgetType.GROUP_MOOD -> GroupMoodHistoryContent(
                        config = allState.groupMood,
                        socialState = socialState,
                        logs = widgetLogs.groupMoodLogs,
                        onQuickUpdate = { moodId, status ->
                            scope.launch {
                                val doc = socialState.sharedWidgets.find { it.sharedId == allState.groupMood.sharedId }
                                if (doc != null) {
                                    FirebaseSocialManager.updateMyMoodInGroupDoc(doc, moodId, status)
                                }
                                repository.saveGroupMood(
                                    allState.groupMood.copy(myMoodId = moodId, myStatusText = status),
                                    widgetId = widgetId,
                                    refresh = widgetId > 0,
                                    syncToCloud = true
                                )
                                snackbarHostState.showSnackbar("Ánimo actualizado")
                            }
                        }
                    )
                    WidgetType.GROUP_NOTE -> GroupNoteHistoryContent(
                        config = allState.groupNote,
                        socialState = socialState
                    )
                    WidgetType.GROUP_LIST -> GroupListHistoryContent(
                        config = allState.groupList,
                        logs = widgetLogs.groupListLogs
                    )
                    WidgetType.GROUP_GOAL -> GroupGoalHistoryContent(
                        config = allState.groupGoal,
                        logs = widgetLogs.groupGoalLogs
                    )
                    WidgetType.SLEEP -> SleepHistoryContent(
                        config = allState.sleep,
                        widgetId = widgetId,
                        socialState = socialState,
                        repository = repository,
                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                    WidgetType.MEMORY_GALLERY -> MemoryGalleryHistoryContent(
                        config = allState.memoryGallery,
                        widgetId = widgetId,
                        repository = repository,
                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                    WidgetType.GROUP_PING -> GroupPingHistoryContent(
                        config = allState.groupPing,
                        widgetId = widgetId,
                        socialState = socialState,
                        repository = repository,
                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                    WidgetType.GROUP_QUESTION -> GroupQuestionHistoryContent(
                        config = allState.groupQuestion,
                        widgetId = widgetId,
                        socialState = socialState,
                        repository = repository,
                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

// =========================================================
// 1. COUNTDOWN CALENDAR (marca los días que faltan)
// =========================================================
@Composable
private fun CountdownHistoryContent(config: CountdownConfig) {
    val colors = MaterialTheme.colorScheme
    val locale = remember { Locale("es", "MX") }
    val today = remember { LocalDate.now() }
    val targetDate = remember(config.targetDateEpochDay) { LocalDate.ofEpochDay(config.targetDateEpochDay) }
    val startDate = remember(config.startDateEpochDay) { LocalDate.ofEpochDay(config.startDateEpochDay) }

    val minDate = remember(startDate, today, targetDate) { minOfDate(minOfDate(startDate, today), targetDate) }
    val maxDate = remember(startDate, today, targetDate) { maxOfDate(maxOfDate(startDate, today), targetDate) }
    val minMonth = remember(minDate) { YearMonth.from(minDate) }
    val maxMonth = remember(maxDate) { YearMonth.from(maxDate) }
    var visibleMonth by remember(targetDate) { mutableStateOf(YearMonth.from(today).coerceInRange(minMonth, maxMonth)) }

    val daysLeft = config.daysRemaining(today)
    val statusLine = when {
        daysLeft > 1 -> "Faltan $daysLeft días para ${config.title}"
        daysLeft == 1L -> "¡Falta solo 1 día!"
        daysLeft == 0L -> "¡Hoy es el gran día!"
        else -> "Ocurrió hace ${-daysLeft} días"
    }

    HistoryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(config.emoji, fontSize = 24.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(statusLine, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                Text(
                    text = "Fecha especial: ${config.formattedDate()}",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { config.progressFraction(today) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = colors.primary,
            trackColor = colors.surfaceVariant
        )
    }

    HistoryCard {
        MonthNavigatorRow(
            visibleMonth = visibleMonth,
            minMonth = minMonth,
            maxMonth = maxMonth,
            locale = locale,
            onChange = { visibleMonth = it }
        )
        Spacer(Modifier.height(10.dp))
        WeekdayHeaderRow()
        Spacer(Modifier.height(8.dp))

        val firstOfMonth = visibleMonth.atDay(1)
        val offset = firstOfMonth.dayOfWeek.value - 1
        val totalDays = visibleMonth.lengthOfMonth()
        val rows = (offset + totalDays + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0..6) {
                        val dayNum = r * 7 + c - offset + 1
                        if (dayNum !in 1..totalDays) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val cellDate = visibleMonth.atDay(dayNum)
                            val isTarget = cellDate == targetDate
                            val isToday = cellDate == today
                            val isUpcomingGap = cellDate.isAfter(today) && cellDate.isBefore(targetDate)
                            val isPastSinceStart = !cellDate.isBefore(startDate) && cellDate.isBefore(today)

                            val bg = when {
                                isTarget -> colors.primary
                                isUpcomingGap -> colors.primaryContainer
                                isToday -> colors.secondaryContainer
                                isPastSinceStart -> colors.surfaceVariant.copy(alpha = 0.65f)
                                else -> Color.Transparent
                            }
                            val fg = when {
                                isTarget -> colors.onPrimary
                                isUpcomingGap -> colors.primary
                                isToday -> colors.onSecondaryContainer
                                else -> colors.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        width = if (isToday && !isTarget) 2.dp else 0.dp,
                                        color = if (isToday && !isTarget) colors.primary else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isTarget) config.emoji else dayNum.toString(),
                                    fontSize = if (isTarget) 15.sp else 12.sp,
                                    fontWeight = if (isTarget || isToday || isUpcomingGap) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendDot(color = colors.primary, label = "Meta (${config.emoji})")
            LegendDot(color = colors.primaryContainer, label = "Días que faltan")
            LegendDot(color = colors.secondaryContainer, label = "Hoy", borderColor = colors.primary)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, borderColor: Color = Color.Transparent) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(color)
                .border(if (borderColor != Color.Transparent) 1.5.dp else 0.dp, borderColor, CircleShape)
        )
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =========================================================
// 2, 3, 8. HABIT, WATER & MOOD_QUOTE (calendario visual clásico)
// =========================================================
private enum class HistoryCategory { HABIT, WATER, MOOD }

@Composable
private fun DailyCalendarHistoryContent(
    category: HistoryCategory,
    historyEntries: List<DailyHistoryEntity>,
    firstInstallEpochDay: Long,
    waterConfig: WaterConfig
) {
    val colors = MaterialTheme.colorScheme
    val locale = remember { Locale("es", "MX") }
    val today = remember { LocalDate.now() }
    val firstDate = remember(firstInstallEpochDay) {
        LocalDate.ofEpochDay(firstInstallEpochDay).let { if (it.isAfter(today)) today else it }
    }
    val minMonth = remember(firstDate) { YearMonth.from(firstDate) }
    val maxMonth = remember(today) { YearMonth.from(today) }
    var visibleMonth by remember { mutableStateOf(maxMonth) }
    var selectedDate by remember { mutableStateOf(today) }

    val historyByDay = remember(historyEntries) { historyEntries.associateBy { it.dateEpochDay } }

    HistoryCard {
        MonthNavigatorRow(
            visibleMonth = visibleMonth,
            minMonth = minMonth,
            maxMonth = maxMonth,
            locale = locale,
            onChange = { visibleMonth = it }
        )
        Spacer(Modifier.height(10.dp))
        WeekdayHeaderRow()
        Spacer(Modifier.height(10.dp))

        val firstOfMonth = visibleMonth.atDay(1)
        val offset = firstOfMonth.dayOfWeek.value - 1
        val totalDays = visibleMonth.lengthOfMonth()
        val rows = (offset + totalDays + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0..6) {
                        val dayNum = r * 7 + c - offset + 1
                        if (dayNum !in 1..totalDays) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val cellDate = visibleMonth.atDay(dayNum)
                            val inActiveRange = !cellDate.isBefore(firstDate) && !cellDate.isAfter(today)
                            val record = historyByDay[cellDate.toEpochDay()]
                            val isSelected = cellDate == selectedDate

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .clickable(enabled = inActiveRange) { selectedDate = cellDate },
                                contentAlignment = Alignment.Center
                            ) {
                                if (!inActiveRange) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.onSurfaceVariant.copy(alpha = 0.14f))
                                    )
                                } else {
                                    when (category) {
                                        HistoryCategory.HABIT -> HabitBlossomBead(
                                            dayNum = dayNum,
                                            completed = record?.habitCompleted == true,
                                            isSelected = isSelected,
                                            accentColor = colors.primary,
                                            surfaceTint = colors.surfaceVariant,
                                            mutedText = colors.onSurfaceVariant,
                                            ringColor = colors.onBackground
                                        )
                                        HistoryCategory.WATER -> WaterGlassCell(
                                            dayNum = dayNum,
                                            waterMl = record?.waterMl ?: 0,
                                            waterConfig = waterConfig,
                                            isSelected = isSelected,
                                            accentColor = colors.primary,
                                            surfaceColor = colors.surfaceVariant,
                                            textColor = colors.onSurface,
                                            mutedColor = colors.onSurfaceVariant,
                                            ringColor = colors.onBackground
                                        )
                                        HistoryCategory.MOOD -> MoodStickerBead(
                                            dayNum = dayNum,
                                            rawMood = record?.moodEmoji,
                                            isSelected = isSelected,
                                            emptyBg = colors.surfaceVariant,
                                            textColor = colors.onSurfaceVariant,
                                            ringColor = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeMonthDates = remember(visibleMonth, firstDate, today) {
        (1..visibleMonth.lengthOfMonth())
            .map { visibleMonth.atDay(it) }
            .filter { !it.isBefore(firstDate) && !it.isAfter(today) }
    }
    HistoryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (category) {
                HistoryCategory.HABIT -> {
                    val todayDone = historyByDay[today.toEpochDay()]?.habitCompleted == true
                    var cursor = if (todayDone) today else today.minusDays(1)
                    var streak = 0
                    while (!cursor.isBefore(firstDate) && historyByDay[cursor.toEpochDay()]?.habitCompleted == true) {
                        streak++
                        cursor = cursor.minusDays(1)
                    }
                    val doneInMonth = activeMonthDates.count { historyByDay[it.toEpochDay()]?.habitCompleted == true }
                    Text("Racha: ${streak}d", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                    Text("Este mes: $doneInMonth/${activeMonthDates.size} d", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                }
                HistoryCategory.WATER -> {
                    val monthMls = activeMonthDates.map { historyByDay[it.toEpochDay()]?.waterMl ?: 0 }
                    val avgMl = if (monthMls.isEmpty()) 0 else monthMls.sum() / monthMls.size
                    val goalDays = monthMls.count { it >= waterConfig.goalMl }
                    val avgLabel = if (waterConfig.displayUnit == WaterDisplayUnit.GLASSES) {
                        val avgGlasses = avgMl / waterConfig.stepMl.coerceAtLeast(50)
                        if (avgGlasses == 1) "1 vaso" else "$avgGlasses vasos"
                    } else "$avgMl ml"
                    Text("Promedio: $avgLabel", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                    Text("Meta cumplida: $goalDays d", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                }
                HistoryCategory.MOOD -> {
                    val counts = activeMonthDates
                        .mapNotNull { CuteMoodCatalog.resolveOrNull(historyByDay[it.toEpochDay()]?.moodEmoji)?.id }
                        .groupingBy { it }
                        .eachCount()
                    val top = counts.maxByOrNull { it.value }
                    Text("Más frecuente", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                    if (top != null) {
                        val item = CuteMoodCatalog.resolve(top.key)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Image(
                                painter = painterResource(item.drawableRes),
                                contentDescription = item.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(22.dp).clip(CircleShape)
                            )
                            Text("${item.label} (${top.value}d)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                    } else {
                        Text("Sin registros", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }

    val selectedRecord = historyByDay[selectedDate.toEpochDay()]
    val dateLabel = selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
    HistoryCard {
        Text(dateLabel, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        when (category) {
            HistoryCategory.HABIT -> {
                val done = selectedRecord?.habitCompleted == true
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado del hábito", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CherryBlossomIcon(filled = done, accentColor = colors.primary, mutedColor = colors.onSurfaceVariant.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
                        Text(if (done) "Completado" else "Sin marcar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    }
                }
            }
            HistoryCategory.WATER -> {
                val waterMl = selectedRecord?.waterMl ?: 0
                val glasses = waterMl / waterConfig.stepMl.coerceAtLeast(50)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Consumo", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    Text("$waterMl ml ($glasses vasos)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
            }
            HistoryCategory.MOOD -> {
                val moodItem = CuteMoodCatalog.resolveOrNull(selectedRecord?.moodEmoji)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado de ánimo", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    if (moodItem != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Image(painterResource(moodItem.drawableRes), moodItem.label, contentScale = ContentScale.Fit, modifier = Modifier.size(24.dp).clip(CircleShape))
                            Text(moodItem.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                    } else {
                        Text("Sin registro", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// 4. POMODORO HISTORY
// =========================================================
@Composable
private fun PomodoroHistoryContent(
    logs: WidgetHistoryLogs,
    focusMinutes: Int,
    completedSessions: Int,
    onLogSession: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val entries = logs.pomodoroLogs
    val grouped = remember(entries) {
        entries.groupBy { epochDayFromMs(it.timestampMs) }.toSortedMap(reverseOrder())
    }

    HistoryCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Sesiones registradas", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Text("${entries.size} registros · Hoy: $completedSessions bloques", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            }
            OutlinedButton(onClick = onLogSession, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("${focusMinutes}m", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (grouped.isEmpty()) {
        EmptyHistoryCard("Inicia o completa un bloque en tu widget de Pomodoro para guardar día y hora exacta aquí.")
    } else {
        grouped.forEach { (epochDay, dayEntries) ->
            HistoryCard {
                Text(formatEpochDayLabel(epochDay), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                dayEntries.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🍅 ${item.label}", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text(formatTimeFromMs(item.timestampMs), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// 5. TODO HISTORY (añadidas y completadas por día)
// =========================================================
@Composable
private fun TodoHistoryContent(
    config: com.panorama.widgets.data.TodoConfig,
    logs: List<TodoDayLog>
) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now().toEpochDay()
    val mergedDays = remember(logs, config.items) {
        val map = logs.associateBy { it.epochDay }.toMutableMap()
        if (!map.containsKey(today) && config.items.isNotEmpty()) {
            map[today] = TodoDayLog(
                epochDay = today,
                addedTexts = config.items.map { it.text },
                completedTexts = config.items.filter { it.done }.map { it.text }
            )
        }
        map.values.sortedByDescending { it.epochDay }
    }

    HistoryCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Estado actual", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Text("${config.doneCount} de ${config.items.size} tareas hechas", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            }
        }
    }

    if (mergedDays.isEmpty()) {
        EmptyHistoryCard("Cada tarea que agregues o marques como hecha aparecerá organizada por día.")
    } else {
        mergedDays.forEach { day ->
            HistoryCard {
                Text(formatEpochDayLabel(day.epochDay), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                if (day.addedTexts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Añadidas (${day.addedTexts.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant)
                    day.addedTexts.forEach { t ->
                        Text("＋ $t", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                if (day.completedTexts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Completadas (${day.completedTexts.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    day.completedTexts.forEach { t ->
                        Text("✓ $t", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}

// =========================================================
// 6. DAY SUMMARY HISTORY (Mi Día)
// =========================================================
@Composable
private fun DaySummaryHistoryContent(
    config: com.panorama.widgets.data.DaySummaryConfig,
    logs: List<DaySummaryDayLog>
) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now().toEpochDay()
    val mergedDays = remember(logs, config) {
        val map = logs.associateBy { it.epochDay }.toMutableMap()
        if (!map.containsKey(today)) {
            map[today] = DaySummaryDayLog(
                epochDay = today,
                weatherEmoji = config.weatherEmoji,
                temperature = config.temperature,
                locationName = config.locationName,
                addedEvents = config.events.map { it.title },
                completedEvents = config.events.filter { it.done }.map { it.title }
            )
        }
        map.values.sortedByDescending { it.epochDay }
    }

    HistoryCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Clima actual", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Text("${config.weatherEmoji} ${config.temperature} · ${config.displayDescription()}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            }
        }
    }

    mergedDays.forEach { day ->
        HistoryCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(formatEpochDayLabel(day.epochDay), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Text("${day.weatherEmoji} ${day.temperature}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            }
            if (day.addedEvents.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Citas agregadas (${day.addedEvents.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant)
                day.addedEvents.forEach { ev ->
                    Text("• $ev", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.padding(top = 3.dp))
                }
            }
            if (day.completedEvents.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Citas completadas (${day.completedEvents.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                day.completedEvents.forEach { ev ->
                    Text("✓ $ev", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

// =========================================================
// 7. DEVICE STATUS HISTORY (Batería + Bluetooth + RAM/Espacio)
// =========================================================
@Composable
private fun DeviceStatusHistoryContent(
    logs: WidgetHistoryLogs
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var metrics by remember { mutableStateOf(DeviceMetricsHelper.read(context)) }
    val readings = logs.deviceLogs

    val btLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        metrics = DeviceMetricsHelper.read(context)
    }

    fun openSystemScreen(action: String) {
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    HistoryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (metrics.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = colors.primary
                    )
                }
                Column {
                    Text(
                        text = "${metrics.batteryPercent}% · ${if (metrics.isCharging) "Cargando" else "En batería"}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = "${metrics.freeStorageGb} GB libres de ${metrics.totalStorageGb} GB",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        if (metrics.ramTotalMb > 0) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                val freeGbRam = String.format(Locale("es", "MX"), "%.1f", metrics.ramFreeMb / 1024f)
                val totalGbRam = String.format(Locale("es", "MX"), "%.1f", metrics.ramTotalMb / 1024f)
                Text(
                    text = "RAM libre: $freeGbRam GB de $totalGbRam GB",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { openSystemScreen(Intent.ACTION_POWER_USAGE_SUMMARY) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.BatteryStd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Uso batería", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { openSystemScreen(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Espacio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Dispositivos Bluetooth conectados
    HistoryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text("Bluetooth conectado", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            }
            IconButton(
                onClick = { openSystemScreen(Settings.ACTION_BLUETOOTH_SETTINGS) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = "Ajustes Bluetooth", tint = colors.primary, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!metrics.hasBluetoothPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Text(
                text = "Activa el permiso Bluetooth para detectar tus audífonos, reloj o bocinas y ver su batería.",
                fontSize = 12.5.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Permitir Bluetooth", fontWeight = FontWeight.Bold)
            }
        } else if (metrics.bluetoothDevices.isEmpty()) {
            Text(
                text = "No hay audífonos ni dispositivos Bluetooth conectados ahora mismo.",
                fontSize = 12.5.sp,
                color = colors.onSurfaceVariant
            )
        } else {
            metrics.bluetoothDevices.forEach { dev ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(dev.name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, modifier = Modifier.weight(1f))
                    Text(
                        text = if (dev.batteryPercent >= 0) "${dev.batteryPercent}%" else "Conectado",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.primary
                    )
                }
                if (dev.batteryPercent >= 0) {
                    LinearProgressIndicator(
                        progress = { dev.batteryPercent / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    if (readings.isNotEmpty()) {
        HistoryCard {
            Text("Tendencia reciente de batería", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(90.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                readings.take(12).reversed().forEach { r ->
                    val frac = (r.batteryPercent / 100f).coerceIn(0.08f, 1f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text("${r.batteryPercent}%", fontSize = 9.sp, color = colors.onSurfaceVariant)
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac * 0.72f)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (r.isCharging) colors.tertiary else colors.primary)
                        )
                    }
                }
            }
        }

        HistoryCard {
            Text("Registro de lecturas", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            Spacer(Modifier.height(8.dp))
            readings.take(20).forEach { r ->
                val whenStr = "${formatEpochDayLabel(epochDayFromMs(r.timestampMs))} · ${formatTimeFromMs(r.timestampMs)}"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(whenStr, fontSize = 12.sp, color = colors.onSurfaceVariant)
                    Text(
                        text = "${r.batteryPercent}% ${if (r.isCharging) "⚡" else ""} · ${r.freeStorageGb} GB",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

// =========================================================
// 9. GROUP MOOD HISTORY (estados por días + acceso rápido)
// =========================================================
@Composable
private fun GroupMoodHistoryContent(
    config: GroupMoodConfig,
    socialState: SocialUiState,
    logs: List<GroupMoodLogEntry>,
    onQuickUpdate: (String, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val myUid = socialState.profile?.uid.orEmpty()
    val cloudDoc = socialState.sharedWidgets.find { it.sharedId == config.sharedId }
    val liveConfig = remember(cloudDoc, config, myUid) {
        if (cloudDoc != null) SharedPayloadCodec.decodeGroupMood(cloudDoc, myUid) else config
    }

    var pickedMood by remember(liveConfig.myMoodId) { mutableStateOf(CuteMoodCatalog.normalizeId(liveConfig.myMoodId)) }
    var statusInput by remember(liveConfig.myStatusText) { mutableStateOf(liveConfig.myStatusText) }

    HistoryCard {
        Text("Actualizar mi ánimo hoy", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CuteMoodCatalog.all.forEach { mood ->
                val sel = mood.id == pickedMood
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (sel) colors.primaryContainer else Color.Transparent)
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) colors.primary else colors.outline.copy(alpha = 0.25f), CircleShape)
                        .padding(3.dp)
                        .clickable { pickedMood = mood.id },
                    contentAlignment = Alignment.Center
                ) {
                    Image(painterResource(mood.drawableRes), mood.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = statusInput,
                onValueChange = { statusInput = it.take(40) },
                label = { Text("Estado") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = { onQuickUpdate(pickedMood, statusInput.trim()) },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Enviar", fontWeight = FontWeight.Bold)
            }
        }
    }

    val relevantLogs = remember(logs, liveConfig.entries, liveConfig.sharedId) {
        val stored = logs.filter { liveConfig.sharedId.isBlank() || it.sharedId == liveConfig.sharedId }
        if (stored.isNotEmpty()) stored
        else liveConfig.entries.map { e ->
            val ts = e.updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            GroupMoodLogEntry(
                id = "${e.uid}_$ts",
                sharedId = liveConfig.sharedId,
                timestampMs = ts,
                epochDay = epochDayFromMs(ts),
                uid = e.uid,
                name = e.name,
                moodId = e.moodId,
                statusText = e.statusText
            )
        }
    }

    val groupedByDay = remember(relevantLogs) {
        relevantLogs.groupBy { it.epochDay }.toSortedMap(reverseOrder())
    }

    if (groupedByDay.isEmpty()) {
        EmptyHistoryCard("Cuando tú o tus amigos actualicen su estado en el grupo, aparecerá aquí organizado por días.")
    } else {
        groupedByDay.forEach { (epochDay, entries) ->
            HistoryCard {
                Text(formatEpochDayLabel(epochDay), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                entries.sortedByDescending { it.timestampMs }.forEach { item ->
                    val mood = CuteMoodCatalog.resolve(item.moodId)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(painterResource(mood.drawableRes), mood.label, contentScale = ContentScale.Fit, modifier = Modifier.size(34.dp).clip(CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                            Text(item.statusText.ifBlank { mood.label }, fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                        Text(formatTimeFromMs(item.timestampMs), fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// 10. GROUP NOTE HISTORY (por días o por amigos)
// =========================================================
@Composable
private fun GroupNoteHistoryContent(
    config: GroupNoteConfig,
    socialState: SocialUiState
) {
    val colors = MaterialTheme.colorScheme
    val cloudDoc = socialState.sharedWidgets.find { it.sharedId == config.sharedId }
    val liveConfig = remember(cloudDoc, config) {
        if (cloudDoc != null) SharedPayloadCodec.decodeGroupNote(cloudDoc) else config
    }
    var groupByDay by remember { mutableStateOf(true) }

    val allNotes = remember(liveConfig) {
        if (liveConfig.history.isNotEmpty()) liveConfig.history
        else if (liveConfig.currentText.isNotBlank()) listOf(
            GroupNoteHistoryItem(
                id = "curr",
                authorUid = liveConfig.authorUid,
                authorName = liveConfig.authorName.ifBlank { "Tú" },
                text = liveConfig.currentText,
                createdAtMs = liveConfig.updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        ) else emptyList()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = groupByDay,
            onClick = { groupByDay = true },
            label = { Text("Por días", fontSize = 12.sp) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary)
        )
        FilterChip(
            selected = !groupByDay,
            onClick = { groupByDay = false },
            label = { Text("Por amigos", fontSize = 12.sp) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary)
        )
    }

    if (allNotes.isEmpty()) {
        EmptyHistoryCard("Aún no hay notas enviadas en este pizarrón.")
    } else if (groupByDay) {
        val byDay = remember(allNotes) {
            allNotes.groupBy { epochDayFromMs(it.createdAtMs.takeIf { ts -> ts > 0L } ?: System.currentTimeMillis()) }
                .toSortedMap(reverseOrder())
        }
        byDay.forEach { (day, notes) ->
            HistoryCard {
                Text(formatEpochDayLabel(day), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                notes.sortedByDescending { it.createdAtMs }.forEach { n ->
                    NoteHistoryBubble(author = n.authorName, text = n.text, meta = formatTimeFromMs(n.createdAtMs))
                }
            }
        }
    } else {
        val byFriend = remember(allNotes) {
            allNotes.groupBy { it.authorName.ifBlank { "Amigo" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        }
        byFriend.forEach { (friend, notes) ->
            HistoryCard {
                Text("$friend (${notes.size})", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                notes.sortedByDescending { it.createdAtMs }.forEach { n ->
                    val label = if (n.createdAtMs > 0L) "${formatEpochDayLabel(epochDayFromMs(n.createdAtMs))} · ${formatTimeFromMs(n.createdAtMs)}" else ""
                    NoteHistoryBubble(author = "", text = n.text, meta = label)
                }
            }
        }
    }
}

@Composable
private fun NoteHistoryBubble(author: String, text: String, meta: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (author.isNotBlank()) {
                Text(author, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
            }
            Text(text, fontSize = 13.sp, color = colors.onSurface)
            if (meta.isNotBlank()) {
                Text(meta, fontSize = 10.5.sp, color = colors.onSurfaceVariant)
            }
        }
    }
}

// =========================================================
// 11. GROUP LIST HISTORY (actividad por días)
// =========================================================
@Composable
private fun GroupListHistoryContent(
    config: GroupListConfig,
    logs: List<GroupListLogEntry>
) {
    val colors = MaterialTheme.colorScheme
    val filtered = remember(logs, config.sharedId) {
        logs.filter { config.sharedId.isBlank() || it.sharedId == config.sharedId }
    }
    val byDay = remember(filtered) { filtered.groupBy { it.epochDay }.toSortedMap(reverseOrder()) }

    HistoryCard {
        Text("${config.mode.label} · ${config.doneCount}/${config.items.size} completados", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
    }

    if (byDay.isEmpty()) {
        HistoryCard {
            Text("Elementos actuales", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            config.items.forEach { item ->
                val who = if (item.addedByName.isNotBlank()) " · ${item.addedByName}" else ""
                Text("${if (item.done) "✓" else "○"} ${item.text}$who", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    } else {
        byDay.forEach { (day, entries) ->
            HistoryCard {
                Text(formatEpochDayLabel(day), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                entries.forEach { e ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${e.actorName} ${e.actionLabel}: ${e.itemText}", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text(formatTimeFromMs(e.timestampMs), fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// 12. GROUP GOAL HISTORY (avances por día y aportes)
// =========================================================
@Composable
private fun GroupGoalHistoryContent(
    config: GroupGoalConfig,
    logs: List<GroupGoalLogEntry>
) {
    val colors = MaterialTheme.colorScheme
    val filtered = remember(logs, config.sharedId) {
        logs.filter { config.sharedId.isBlank() || it.sharedId == config.sharedId }
    }
    val byDay = remember(filtered) { filtered.groupBy { it.epochDay }.toSortedMap(reverseOrder()) }

    HistoryCard {
        Text("${config.emoji} ${config.totalProgress} / ${config.targetValue} ${config.unit} (${config.percent}%)", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { config.progressFraction },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = colors.primary,
            trackColor = colors.surfaceVariant
        )
        if (config.contributions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            config.contributions.entries.sortedByDescending { it.value }.forEach { (uid, amt) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(config.contributorNames[uid] ?: "Amigo", fontSize = 13.sp, color = colors.onSurface)
                    Text("$amt ${config.unit}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                }
            }
        }
    }

    if (byDay.isNotEmpty()) {
        byDay.forEach { (day, entries) ->
            HistoryCard {
                Text(formatEpochDayLabel(day), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(8.dp))
                entries.forEach { e ->
                    val sign = if (e.delta >= 0) "+${e.delta}" else "${e.delta}"
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${e.actorName} ($sign ${e.unit}) → ${e.newTotal}", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text(formatTimeFromMs(e.timestampMs), fontSize = 11.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// COMPONENTES VISUALES COMPARTIDOS
// =========================================================
@Composable
private fun HistoryCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun EmptyHistoryCard(message: String) {
    HistoryCard {
        Text(message, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthNavigatorRow(
    visibleMonth: YearMonth,
    minMonth: YearMonth,
    maxMonth: YearMonth,
    locale: Locale,
    onChange: (YearMonth) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val monthName = visibleMonth.month.getDisplayName(TextStyle.FULL, locale)
            .replaceFirstChar { it.titlecase(locale) }
        Text(
            text = "$monthName ${visibleMonth.year}",
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.surfaceVariant.copy(alpha = 0.7f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (visibleMonth > minMonth) onChange(visibleMonth.minusMonths(1)) },
                    enabled = visibleMonth > minMonth,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mes anterior", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { if (visibleMonth < maxMonth) onChange(visibleMonth.plusMonths(1)) },
                    enabled = visibleMonth < maxMonth,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Mes siguiente", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeaderRow() {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth()) {
        listOf("L", "M", "X", "J", "V", "S", "D").forEach { d ->
            Text(
                text = d,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun HabitBlossomBead(
    dayNum: Int,
    completed: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    surfaceTint: Color,
    mutedText: Color,
    ringColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) ringColor else Color.Transparent,
                shape = CircleShape
            )
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (completed) {
            Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                CherryBlossomIcon(filled = true, accentColor = accentColor, mutedColor = mutedText, modifier = Modifier.fillMaxSize(0.84f))
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape).background(surfaceTint.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = dayNum.toString(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = mutedText)
            }
        }
    }
}

@Composable
private fun CherryBlossomIcon(
    filled: Boolean,
    accentColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.45f
        val petalColor = if (filled) accentColor else mutedColor
        val centerColor = if (filled) lerp(accentColor, Color.White, 0.55f) else mutedColor

        for (i in 0 until 5) {
            val angleDeg = i * 72f - 90f
            val rad = angleDeg * (PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val perpX = -sinA
            val perpY = cosA

            val tip = Offset(c.x + cosA * outerR, c.y + sinA * outerR)
            val notch = Offset(c.x + cosA * (outerR * 0.80f), c.y + sinA * (outerR * 0.80f))
            val leftCtrl = Offset(c.x + cosA * (outerR * 0.58f) + perpX * (outerR * 0.44f), c.y + sinA * (outerR * 0.58f) + perpY * (outerR * 0.44f))
            val rightCtrl = Offset(c.x + cosA * (outerR * 0.58f) - perpX * (outerR * 0.44f), c.y + sinA * (outerR * 0.58f) - perpY * (outerR * 0.44f))
            val leftTip = Offset(tip.x + perpX * (outerR * 0.16f), tip.y + perpY * (outerR * 0.16f))
            val rightTip = Offset(tip.x - perpX * (outerR * 0.16f), tip.y - perpY * (outerR * 0.16f))

            val path = Path().apply {
                moveTo(c.x, c.y)
                quadraticTo(leftCtrl.x, leftCtrl.y, leftTip.x, leftTip.y)
                lineTo(notch.x, notch.y)
                lineTo(rightTip.x, rightTip.y)
                quadraticTo(rightCtrl.x, rightCtrl.y, c.x, c.y)
                close()
            }
            if (filled) drawPath(path = path, color = petalColor)
            else drawPath(path = path, color = petalColor, style = Stroke(width = 1.6.dp.toPx()))
        }
        drawCircle(color = centerColor, radius = outerR * 0.22f, center = c)
    }
}

@Composable
private fun WaterGlassCell(
    dayNum: Int,
    waterMl: Int,
    waterConfig: WaterConfig,
    isSelected: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    textColor: Color,
    mutedColor: Color,
    ringColor: Color
) {
    val fillFraction = (waterMl.toFloat() / waterConfig.goalMl.coerceAtLeast(250).toFloat()).coerceIn(0f, 1f)
    val label = when {
        waterMl <= 0 -> dayNum.toString()
        waterConfig.displayUnit == WaterDisplayUnit.GLASSES -> "${waterMl / waterConfig.stepMl.coerceAtLeast(50)}v"
        waterMl >= 1000 -> {
            val liters = waterMl / 1000
            val tenths = (waterMl % 1000) / 100
            if (tenths == 0) "${liters}L" else "$liters.${tenths}L"
        }
        else -> "$waterMl"
    }

    val waterLight = lerp(Color(0xFF6DD5FA), accentColor, 0.28f)
    val waterDeep = lerp(Color(0xFF2980B9), accentColor, 0.45f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(width = if (isSelected) 2.dp else 0.dp, color = if (isSelected) ringColor else Color.Transparent, shape = RoundedCornerShape(10.dp))
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val topInset = w * 0.14f
            val botInset = w * 0.24f
            val topY = h * 0.10f
            val botY = h * 0.90f

            val glassPath = Path().apply {
                moveTo(topInset, topY); lineTo(w - topInset, topY)
                lineTo(w - botInset, botY); lineTo(botInset, botY); close()
            }
            drawPath(path = glassPath, color = surfaceColor.copy(alpha = 0.7f))

            if (fillFraction > 0f) {
                val waterTopY = botY - (botY - topY) * fillFraction.coerceAtLeast(0.14f)
                clipPath(glassPath) {
                    val waterPath = Path().apply {
                        moveTo(0f, waterTopY)
                        quadraticTo(w * 0.28f, waterTopY - 2.dp.toPx(), w * 0.5f, waterTopY)
                        quadraticTo(w * 0.72f, waterTopY + 2.dp.toPx(), w, waterTopY)
                        lineTo(w, botY); lineTo(0f, botY); close()
                    }
                    drawPath(path = waterPath, color = lerp(waterLight, waterDeep, fillFraction))
                }
            }
            drawPath(
                path = glassPath,
                color = if (fillFraction >= 1f) accentColor else mutedColor.copy(alpha = 0.55f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        Text(
            text = label,
            fontSize = if (waterMl > 0 && label.length >= 3) 9.sp else 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (fillFraction >= 0.52f) Color.White else if (waterMl > 0) textColor else mutedColor
        )
    }
}

@Composable
private fun MoodStickerBead(
    dayNum: Int,
    rawMood: String?,
    isSelected: Boolean,
    emptyBg: Color,
    textColor: Color,
    ringColor: Color
) {
    val moodItem = CuteMoodCatalog.resolveOrNull(rawMood)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .border(width = if (isSelected) 2.5.dp else 0.dp, color = if (isSelected) ringColor else Color.Transparent, shape = CircleShape)
            .padding(if (isSelected) 2.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        if (moodItem != null) {
            Image(painterResource(moodItem.drawableRes), moodItem.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().clip(CircleShape))
        } else {
            Box(modifier = Modifier.fillMaxSize().clip(CircleShape).background(emptyBg.copy(alpha = 0.8f)), contentAlignment = Alignment.Center) {
                Text(dayNum.toString(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textColor)
            }
        }
    }
}

private fun epochDayFromMs(ms: Long): Long =
    if (ms <= 0L) LocalDate.now().toEpochDay()
    else Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

private fun formatEpochDayLabel(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (date) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "MX")))
            .replaceFirstChar { it.titlecase(Locale("es", "MX")) }
    }
}

private fun formatTimeFromMs(ms: Long): String =
    if (ms <= 0L) "" else SimpleDateFormat("HH:mm", Locale("es", "MX")).format(Date(ms))

private fun minOfDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isBefore(b)) a else b
private fun maxOfDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b
private fun YearMonth.coerceInRange(min: YearMonth, max: YearMonth): YearMonth = when {
    this < min -> min
    this > max -> max
    else -> this
}

// =========================================================
// 13. CONTROL DE SUEÑO (calendario barras + línea de tiempo con pausas)
// =========================================================
@Composable
private fun SleepHistoryContent(
    config: SleepConfig,
    widgetId: Int,
    socialState: SocialUiState,
    repository: WidgetsRepository,
    onNotify: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val locale = remember { Locale("es", "MX") }
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val minMonth = remember(today) { YearMonth.from(today.minusMonths(3)) }
    val maxMonth = remember(today) { YearMonth.from(today) }
    var visibleMonth by remember { mutableStateOf(maxMonth) }
    var selectedDate by remember { mutableStateOf(today) }

    val myUid = socialState.profile?.uid ?: (FirebaseSocialManager.currentUid() ?: "local")
    val myRecordsByDay = remember(config.records, myUid) {
        config.records
            .filter { it.uid == myUid || it.uid == "local" }
            .associateBy { it.epochDay }
    }
    val hasUsagePerm = remember { SleepDetectorHelper.hasUsageAccessPermission(context) }

    var bedHour by remember { mutableStateOf(23) }
    var wakeHour by remember { mutableStateOf(7) }
    var pauseMinutes by remember { mutableStateOf(0) }

    HistoryCard {
        MonthNavigatorRow(
            visibleMonth = visibleMonth,
            minMonth = minMonth,
            maxMonth = maxMonth,
            locale = locale,
            onChange = { visibleMonth = it }
        )
        Spacer(Modifier.height(10.dp))
        WeekdayHeaderRow()
        Spacer(Modifier.height(8.dp))

        val firstOfMonth = visibleMonth.atDay(1)
        val offset = firstOfMonth.dayOfWeek.value - 1
        val totalDays = visibleMonth.lengthOfMonth()
        val rows = (offset + totalDays + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0..6) {
                        val dayNum = r * 7 + c - offset + 1
                        if (dayNum !in 1..totalDays) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val cellDate = visibleMonth.atDay(dayNum)
                            val rec = myRecordsByDay[cellDate.toEpochDay()]
                            val isSelected = cellDate == selectedDate
                            val goalMin = (config.goalHours * 60f).coerceAtLeast(240f)
                            val frac = if (rec != null) (rec.netSleepMinutes / goalMin).coerceIn(0.12f, 1f) else 0f
                            val barColor = when {
                                rec == null -> colors.surfaceVariant
                                rec.isLateNight -> Color(0xFFF59E0B) // aviso desvelo
                                else -> colors.primary
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceVariant.copy(alpha = 0.5f))
                                    .border(
                                        width = if (isSelected) 2.dp else 0.dp,
                                        color = if (isSelected) colors.onBackground else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedDate = cellDate },
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (rec != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(frac)
                                            .background(barColor.copy(alpha = 0.85f))
                                    )
                                }
                                Text(
                                    text = if (rec != null) "${rec.netSleepMinutes / 60}h" else dayNum.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rec != null && frac > 0.45f) Color.White else colors.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            LegendDot(color = colors.primary, label = "Buen horario")
            LegendDot(color = Color(0xFFF59E0B), label = "Desvelo (>00:15)")
        }
    }

    // Detalle visual del día seleccionado con pausas nocturnas marcadas en la barra
    val selectedRec = myRecordsByDay[selectedDate.toEpochDay()]
    HistoryCard {
        Text(formatEpochDayLabel(selectedDate.toEpochDay()), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        if (selectedRec == null) {
            Text(
                text = "Sin registro para este día. Puedes activar detección automática o registrar abajo.",
                fontSize = 12.5.sp,
                color = colors.onSurfaceVariant
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${selectedRec.formattedDuration()} (${selectedRec.formattedWindow()})", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Text(
                    text = if (selectedRec.isLateNight) "⚠️ Desvelo" else "✨ Buen horario",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedRec.isLateNight) Color(0xFFD97706) else colors.primary
                )
            }
            Spacer(Modifier.height(10.dp))

            // Barra de línea de tiempo nocturna mostrando sueño y huecos/pausas
            val totalSpan = (selectedRec.wakeTimeMs - selectedRec.bedTimeMs).coerceAtLeast(1L).toFloat()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.primary)
            ) {
                selectedRec.pauses.forEach { gap ->
                    val startFrac = ((gap.startMs - selectedRec.bedTimeMs).toFloat() / totalSpan).coerceIn(0f, 0.96f)
                    val widthFrac = ((gap.endMs - gap.startMs).toFloat() / totalSpan).coerceIn(0.04f, 1f - startFrac)
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (startFrac > 0f) Spacer(Modifier.weight(startFrac))
                        Box(
                            modifier = Modifier
                                .weight(widthFrac)
                                .fillMaxHeight()
                                .background(Color(0xFFFBBF24))
                        )
                        val rem = (1f - startFrac - widthFrac).coerceAtLeast(0f)
                        if (rem > 0.001f) Spacer(Modifier.weight(rem))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (selectedRec.pauses.isEmpty()) {
                Text("Sueño continuo sin pausas nocturnas.", fontSize = 12.sp, color = colors.onSurfaceVariant)
            } else {
                selectedRec.pauses.forEach { gap ->
                    val gapStr = "${formatTimeFromMs(gap.startMs)} – ${formatTimeFromMs(gap.endMs)} (${gap.durationMinutes} min)"
                    Text("⚡ Pausa despierto: $gapStr", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFD97706))
                }
            }
        }
    }

    // Registro manual rápido + detección automática
    HistoryCard {
        Text("Registrar / ajustar sueño para ${formatEpochDayLabel(selectedDate.toEpochDay())}", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { bedHour = (bedHour + 1) % 24 }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Dormí: %02d:00".format(bedHour), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { wakeHour = (wakeHour + 1) % 24 }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Desperté: %02d:00".format(wakeHour), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Pausa nocturna: ${pauseMinutes}m", fontSize = 12.5.sp, color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 15, 30, 60).forEach { pm ->
                    FilterChip(
                        selected = pauseMinutes == pm,
                        onClick = { pauseMinutes = pm },
                        label = { Text("${pm}m", fontSize = 11.sp) }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val zone = ZoneId.systemDefault()
                    val bedDate = if (bedHour >= 16) selectedDate.minusDays(1) else selectedDate
                    val bedMs = bedDate.atTime(LocalTime.of(bedHour, 0)).atZone(zone).toInstant().toEpochMilli()
                    val wakeMs = selectedDate.atTime(LocalTime.of(wakeHour, 0)).atZone(zone).toInstant().toEpochMilli()
                    if (wakeMs <= bedMs) {
                        onNotify("La hora de despertar debe ser después de dormir")
                        return@Button
                    }
                    val mid = bedMs + (wakeMs - bedMs) / 2L
                    val pauses = if (pauseMinutes > 0) listOf(SleepWakeGap(mid, mid + pauseMinutes * 60_000L)) else emptyList()
                    val rec = SleepRecord(
                        epochDay = selectedDate.toEpochDay(),
                        bedTimeMs = bedMs,
                        wakeTimeMs = wakeMs,
                        pauses = pauses,
                        autoDetected = false,
                        uid = myUid,
                        name = FirebaseSocialManager.currentDisplayName()
                    )
                    val nextList = (listOf(rec) + config.records.filterNot { it.epochDay == rec.epochDay && (it.uid == myUid || it.uid == "local") })
                        .sortedByDescending { it.epochDay }
                    scope.launch {
                        repository.saveSleep(config.copy(records = nextList), widgetId = widgetId, refresh = true, syncToCloud = true)
                        onNotify("Sueño guardado: ${rec.formattedDuration()}")
                    }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
            if (!hasUsagePerm) {
                OutlinedButton(
                    onClick = { SleepDetectorHelper.openUsageAccessSettings(context) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Auto ON", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Si es compartido, mostrar últimos sueños de tus amigos
    val friendRecords = remember(config.records, myUid) {
        config.records.filter { it.uid != myUid && it.uid != "local" }.sortedByDescending { it.epochDay }
    }
    if (friendRecords.isNotEmpty()) {
        HistoryCard {
            Text("Sueño de tus amigos", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            friendRecords.take(10).forEach { rec ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${rec.name} · ${formatEpochDayLabel(rec.epochDay)}", fontSize = 12.5.sp, color = colors.onSurface)
                    Text(
                        text = "${rec.formattedDuration()} ${if (rec.isLateNight) "⚠️" else "✨"}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (rec.isLateNight) Color(0xFFD97706) else colors.primary
                    )
                }
            }
        }
    }
}

// =========================================================
// 14. GALERÍA DE RECUERDOS (Polaroids con fecha y nota)
// =========================================================
@Composable
private fun MemoryGalleryHistoryContent(
    config: MemoryGalleryConfig,
    widgetId: Int,
    repository: WidgetsRepository,
    onNotify: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var caption by remember { mutableStateOf("") }
    var dateText by remember {
        mutableStateOf(
            LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "MX")))
        )
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = WidgetBitmapHelper.savePolaroidImage(context, uri)
            if (saved != null) {
                val (localPath, base64) = saved
                val item = MemoryPhotoItem(
                    id = UUID.randomUUID().toString(),
                    caption = caption.trim().ifBlank { "Recuerdo" },
                    dateLabel = dateText.trim(),
                    createdAtMs = System.currentTimeMillis(),
                    localImagePath = localPath,
                    imageBase64 = base64,
                    authorName = FirebaseSocialManager.currentDisplayName()
                )
                scope.launch {
                    repository.saveMemoryGallery(
                        config.copy(photos = listOf(item) + config.photos, activeIndex = 0),
                        widgetId = widgetId,
                        refresh = true,
                        syncToCloud = true
                    )
                    caption = ""
                    onNotify("Polaroid agregada al álbum")
                }
            }
        }
    }

    HistoryCard {
        Text("Agregar nuevo recuerdo Polaroid", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it.take(40) },
            label = { Text("Nota o título") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it.take(24) },
                label = { Text("Fecha") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("+ Foto", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (config.photos.isEmpty()) {
        EmptyHistoryCard("Aún no tienes recuerdos Polaroid en este álbum. Agrega tu primera foto arriba.")
    } else {
        config.photos.forEach { photo ->
            val bmp = remember(photo.id, photo.localImagePath, photo.imageBase64) {
                WidgetBitmapHelper.decodePolaroidBitmap(photo.localImagePath, photo.imageBase64)?.asImageBitmap()
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFFFFCF7),
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = photo.caption, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(photo.caption.ifBlank { "Recuerdo" }, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2B211E))
                    Text("${photo.dateLabel} · ${photo.authorName}", fontSize = 12.sp, color = Color(0xFF7D6B63))
                }
            }
        }
    }
}

// =========================================================
// 15. PING / TOQUE RÁPIDO (historial enviados y recibidos)
// =========================================================
@Composable
private fun GroupPingHistoryContent(
    config: GroupPingConfig,
    widgetId: Int,
    socialState: SocialUiState,
    repository: WidgetsRepository,
    onNotify: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val myUid = socialState.profile?.uid ?: (FirebaseSocialManager.currentUid() ?: "")
    val doc = socialState.sharedWidgets.find { it.sharedId == config.sharedId }
    val members = remember(doc, config.memberNames, myUid) {
        (doc?.memberNames ?: config.memberNames).entries.filter { it.key != myUid }
    }

    var pickedEffect by remember(config.selectedEffectId) { mutableStateOf(PingEffectType.fromId(config.selectedEffectId)) }
    var filterMode by remember { mutableStateOf("all") }

    HistoryCard {
        Text("Enviar toque rápido", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PingEffectType.entries.forEach { eff ->
                FilterChip(
                    selected = pickedEffect == eff,
                    onClick = { pickedEffect = eff },
                    label = { Text("${eff.emoji} ${eff.label}", fontSize = 12.sp) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (members.isEmpty()) {
            Text("Acepta o invita amigos al widget para enviarles toques.", fontSize = 12.sp, color = colors.onSurfaceVariant)
        } else {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                members.forEach { (uid, name) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch {
                                    repository.sendGroupPing(widgetId, uid, name, pickedEffect.id)
                                    onNotify("Enviaste ${pickedEffect.emoji} a ${name.substringBefore(" ")}")
                                }
                            }
                            .padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text((name.firstOrNull() ?: 'A').uppercase(), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(name.substringBefore(" "), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    }
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("all" to "Todos", "in" to "Recibidos", "out" to "Enviados").forEach { (key, lbl) ->
            FilterChip(
                selected = filterMode == key,
                onClick = { filterMode = key },
                label = { Text(lbl, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary)
            )
        }
    }

    val liveEvents = remember(doc, config.events) {
        if (doc != null) {
            SharedPayloadCodec.applyPayloadToState(
                WidgetType.GROUP_PING, doc.payloadJson, doc.sharedId, AllWidgetsState(), myUid, doc.memberNames
            ).groupPing.events
        } else config.events
    }
    val filtered = remember(liveEvents, filterMode, myUid) {
        when (filterMode) {
            "in" -> liveEvents.filter { it.toUid == myUid }
            "out" -> liveEvents.filter { it.fromUid == myUid }
            else -> liveEvents
        }
    }

    if (filtered.isEmpty()) {
        EmptyHistoryCard("Sin toques registrados todavía.")
    } else {
        filtered.groupBy { epochDayFromMs(it.timestampMs) }.toSortedMap(reverseOrder()).forEach { (day, list) ->
            HistoryCard {
                Text(formatEpochDayLabel(day), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                Spacer(Modifier.height(6.dp))
                list.forEach { ev ->
                    val eff = PingEffectType.fromId(ev.effectId)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${eff.emoji} ${ev.fromName} → ${ev.toName}", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text(formatTimeFromMs(ev.timestampMs), fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =========================================================
// 16. PREGUNTA DEL DÍA (responder hoy + historial de preguntas y respuestas)
// =========================================================
@Composable
private fun GroupQuestionHistoryContent(
    config: GroupQuestionConfig,
    widgetId: Int,
    socialState: SocialUiState,
    repository: WidgetsRepository,
    onNotify: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val myUid = socialState.profile?.uid ?: (FirebaseSocialManager.currentUid() ?: "local")
    val myName = FirebaseSocialManager.currentDisplayName()
    val doc = socialState.sharedWidgets.find { it.sharedId == config.sharedId }
    val liveConfig = remember(doc, config) {
        if (doc != null) {
            SharedPayloadCodec.applyPayloadToState(
                WidgetType.GROUP_QUESTION, doc.payloadJson, doc.sharedId, AllWidgetsState(), myUid, doc.memberNames
            ).groupQuestion
        } else config
    }

    val todayEpoch = LocalDate.now().toEpochDay()
    val todayDay = remember(liveConfig, todayEpoch) { liveConfig.todayQuestion() }
    var answerInput by remember(todayDay) {
        mutableStateOf(todayDay.answers.find { it.uid == myUid }?.answer.orEmpty())
    }

    HistoryCard {
        Text("Pregunta de hoy", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
        Spacer(Modifier.height(4.dp))
        Text("💬 ${todayDay.question}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = answerInput,
                onValueChange = { answerInput = it.take(100) },
                label = { Text("Tu respuesta") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = {
                    val trimmed = answerInput.trim()
                    if (trimmed.isBlank()) return@Button
                    val newAns = DailyQuestionAnswer(
                        uid = myUid,
                        name = myName,
                        answer = trimmed,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    val updatedDay = todayDay.copy(
                        answers = listOf(newAns) + todayDay.answers.filterNot { it.uid == myUid }
                    )
                    val updatedDays = (listOf(updatedDay) + liveConfig.days.filterNot { it.epochDay == todayEpoch })
                        .sortedByDescending { it.epochDay }
                    scope.launch {
                        repository.saveGroupQuestion(
                            liveConfig.copy(days = updatedDays),
                            widgetId = widgetId,
                            refresh = true,
                            syncToCloud = true
                        )
                        onNotify("Respuesta guardada")
                    }
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Enviar", fontWeight = FontWeight.Bold)
            }
        }

        if (todayDay.answers.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            todayDay.answers.forEach { ans ->
                NoteHistoryBubble(author = ans.name, text = ans.answer, meta = formatTimeFromMs(ans.updatedAtMs))
            }
        }
    }

    val pastDays = remember(liveConfig.days, todayEpoch) {
        liveConfig.days.filter { it.epochDay != todayEpoch && it.answers.isNotEmpty() }.sortedByDescending { it.epochDay }
    }
    if (pastDays.isNotEmpty()) {
        pastDays.forEach { day ->
            HistoryCard {
                Text(formatEpochDayLabel(day.epochDay), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                Text("💬 ${day.question}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                Spacer(Modifier.height(8.dp))
                day.answers.forEach { ans ->
                    NoteHistoryBubble(author = ans.name, text = ans.answer, meta = formatTimeFromMs(ans.updatedAtMs))
                }
            }
        }
    }
}
