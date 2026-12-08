package com.panorama.widgets.ui.screens

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.DayEventItem
import com.panorama.widgets.data.FadeColorOption
import com.panorama.widgets.data.TodoItemData
import com.panorama.widgets.data.WaterDisplayUnit
import com.panorama.widgets.data.WidgetPalette
import com.panorama.widgets.data.WidgetShape
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.SharedPayloadCodec
import com.panorama.widgets.data.social.SocialUiState
import com.panorama.widgets.data.weather.WeatherFetchResult
import com.panorama.widgets.data.weather.WeatherLocationService
import com.panorama.widgets.data.weather.WeatherSyncWorker
import com.panorama.widgets.ui.components.ColorWheelWithPresets
import com.panorama.widgets.ui.components.WidgetPreviewByType
import com.panorama.widgets.ui.theme.PanoramaColors
import com.panorama.widgets.widget.CountdownWidgetReceiver
import com.panorama.widgets.widget.DaySummaryWidgetReceiver
import com.panorama.widgets.widget.DeviceStatusWidgetReceiver
import com.panorama.widgets.widget.HabitWidgetReceiver
import com.panorama.widgets.widget.MoodQuoteWidgetReceiver
import com.panorama.widgets.widget.PinWidgetCallbackReceiver
import com.panorama.widgets.widget.PomodoroWidgetReceiver
import com.panorama.widgets.widget.TodoWidgetReceiver
import com.panorama.widgets.widget.WaterWidgetReceiver
import com.panorama.widgets.widget.WidgetBitmapHelper
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetConfigScreen(
    type: WidgetType,
    widgetId: Int = 0,
    allState: AllWidgetsState,
    socialState: SocialUiState = SocialUiState(),
    repository: WidgetsRepository,
    onBack: () -> Unit
) {
    var draftState by remember(allState, type, widgetId) { mutableStateOf(allState) }
    var shareEnabled by remember(type, widgetId) { mutableStateOf(false) }
    var selectedFriendUids by remember(type, widgetId) { mutableStateOf<Set<String>>(emptySet()) }
    var isSharingBusy by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var newTodoText by remember { mutableStateOf("") }
    var newEventTitle by remember { mutableStateOf("") }
    var newEventPlace by remember { mutableStateOf("") }
    var newQuoteText by remember { mutableStateOf("") }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasLocationPerm by remember { mutableStateOf(WeatherLocationService.hasLocationPermission(context)) }
    var isFetchingWeather by remember { mutableStateOf(false) }
    var askedLocationOnOpen by remember(type) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPerm = WeatherLocationService.hasLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    suspend fun refreshLiveWeather(showFeedback: Boolean = true) {
        if (isFetchingWeather) return
        isFetchingWeather = true
        try {
            when (val res = WeatherLocationService.fetchCurrentWeather(context)) {
                is WeatherFetchResult.Success -> {
                    val updated = draftState.daySummary.copy(
                        weatherEmoji = res.weatherEmoji,
                        temperature = res.temperature,
                        weatherDesc = res.weatherDesc,
                        locationName = res.locationName,
                        useLiveWeather = true,
                        lastWeatherSyncMs = res.fetchedAtMs
                    )
                    draftState = draftState.copy(daySummary = updated)
                    if (widgetId > 0) {
                        repository.saveDaySummary(updated, widgetId = widgetId, refresh = true)
                    }
                    WeatherSyncWorker.schedulePeriodic(context)
                    if (showFeedback) {
                        val placeSuffix = if (res.locationName.isNotBlank()) " · ${res.locationName}" else ""
                        snackbarHostState.showSnackbar("Clima actualizado$placeSuffix (${res.temperature})")
                    }
                }
                WeatherFetchResult.PermissionDenied -> {
                    hasLocationPerm = false
                    if (showFeedback) {
                        snackbarHostState.showSnackbar("Permite la ubicación aproximada para obtener el clima real.")
                    }
                }
                WeatherFetchResult.LocationDisabledOrUnavailable -> {
                    if (showFeedback) {
                        snackbarHostState.showSnackbar("No se pudo leer tu ubicación. Revisa que la Ubicación del teléfono esté encendida.")
                    }
                }
                is WeatherFetchResult.NetworkError -> {
                    if (showFeedback) {
                        snackbarHostState.showSnackbar("Sin conexión para actualizar clima (${res.detail}).")
                    }
                }
            }
        } finally {
            isFetchingWeather = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPerm = granted
        if (granted) {
            scope.launch { refreshLiveWeather(showFeedback = true) }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permiso denegado: puedes editar el clima manualmente o activarlo en Ajustes.")
            }
        }
    }

    LaunchedEffect(type) {
        if (type == WidgetType.DAY_SUMMARY && draftState.daySummary.useLiveWeather) {
            if (!hasLocationPerm && !askedLocationOnOpen) {
                askedLocationOnOpen = true
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            } else if (hasLocationPerm &&
                System.currentTimeMillis() - draftState.daySummary.lastWeatherSyncMs > 15 * 60 * 1000L
            ) {
                refreshLiveWeather(showFeedback = false)
            }
        }
    }

    fun currentStyle(): WidgetStyleConfig = when (type) {
        WidgetType.COUNTDOWN -> draftState.countdown.style
        WidgetType.HABIT -> draftState.habit.style
        WidgetType.WATER -> draftState.water.style
        WidgetType.POMODORO -> draftState.pomodoro.style
        WidgetType.TODO -> draftState.todo.style
        WidgetType.DAY_SUMMARY -> draftState.daySummary.style
        WidgetType.DEVICE_STATUS -> draftState.deviceStatus.style
        WidgetType.MOOD_QUOTE -> draftState.moodQuote.style
    }

    fun updateStyle(transform: (WidgetStyleConfig) -> WidgetStyleConfig) {
        draftState = when (type) {
            WidgetType.COUNTDOWN -> draftState.copy(countdown = draftState.countdown.copy(style = transform(draftState.countdown.style)))
            WidgetType.HABIT -> draftState.copy(habit = draftState.habit.copy(style = transform(draftState.habit.style)))
            WidgetType.WATER -> draftState.copy(water = draftState.water.copy(style = transform(draftState.water.style)))
            WidgetType.POMODORO -> draftState.copy(pomodoro = draftState.pomodoro.copy(style = transform(draftState.pomodoro.style)))
            WidgetType.TODO -> draftState.copy(todo = draftState.todo.copy(style = transform(draftState.todo.style)))
            WidgetType.DAY_SUMMARY -> draftState.copy(daySummary = draftState.daySummary.copy(style = transform(draftState.daySummary.style)))
            WidgetType.DEVICE_STATUS -> draftState.copy(deviceStatus = draftState.deviceStatus.copy(style = transform(draftState.deviceStatus.style)))
            WidgetType.MOOD_QUOTE -> draftState.copy(moodQuote = draftState.moodQuote.copy(style = transform(draftState.moodQuote.style)))
        }
    }

    fun currentSharedId(state: AllWidgetsState = draftState): String = when (type) {
        WidgetType.COUNTDOWN -> state.countdown.sharedId
        WidgetType.HABIT -> state.habit.sharedId
        WidgetType.WATER -> state.water.sharedId
        WidgetType.TODO -> state.todo.sharedId
        WidgetType.DAY_SUMMARY -> state.daySummary.sharedId
        WidgetType.MOOD_QUOTE -> state.moodQuote.sharedId
        WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> ""
    }

    fun withSharedId(state: AllWidgetsState, sharedId: String): AllWidgetsState = when (type) {
        WidgetType.COUNTDOWN -> state.copy(countdown = state.countdown.copy(sharedId = sharedId))
        WidgetType.HABIT -> state.copy(habit = state.habit.copy(sharedId = sharedId))
        WidgetType.WATER -> state.copy(water = state.water.copy(sharedId = sharedId))
        WidgetType.TODO -> state.copy(todo = state.todo.copy(sharedId = sharedId))
        WidgetType.DAY_SUMMARY -> state.copy(daySummary = state.daySummary.copy(sharedId = sharedId))
        WidgetType.MOOD_QUOTE -> state.copy(moodQuote = state.moodQuote.copy(sharedId = sharedId))
        WidgetType.POMODORO, WidgetType.DEVICE_STATUS -> state
    }

    suspend fun prepareSharedBeforeSaveOrPin(): Boolean {
        if (!type.isShareable || currentSharedId().isNotBlank() || !shareEnabled) return true
        val chosen = socialState.friends.filter { it.uid in selectedFriendUids }
        if (chosen.isEmpty()) {
            snackbarHostState.showSnackbar("Elige al menos 1 amigo para compartir")
            return false
        }
        isSharingBusy = true
        val res = FirebaseSocialManager.createSharedWidget(type, draftState, chosen)
        isSharingBusy = false
        return res.fold(
            onSuccess = { sharedId ->
                draftState = withSharedId(draftState, sharedId)
                shareEnabled = false
                selectedFriendUids = emptySet()
                true
            },
            onFailure = { err ->
                snackbarHostState.showSnackbar(err.localizedMessage ?: "No se pudo compartir")
                false
            }
        )
    }

    suspend fun persistCurrentWidget(
        targetId: Int = widgetId,
        refresh: Boolean = targetId >= 0,
        stateToSave: AllWidgetsState = draftState
    ) {
        when (type) {
            WidgetType.COUNTDOWN -> repository.saveCountdown(stateToSave.countdown, widgetId = targetId, refresh = refresh)
            WidgetType.HABIT -> repository.saveHabit(stateToSave.habit, widgetId = targetId, refresh = refresh)
            WidgetType.WATER -> repository.saveWater(stateToSave.water, widgetId = targetId, refresh = refresh)
            WidgetType.POMODORO -> repository.savePomodoro(stateToSave.pomodoro, widgetId = targetId, refresh = refresh)
            WidgetType.TODO -> repository.saveTodo(stateToSave.todo, widgetId = targetId, refresh = refresh)
            WidgetType.DAY_SUMMARY -> repository.saveDaySummary(stateToSave.daySummary, widgetId = targetId, refresh = refresh)
            WidgetType.DEVICE_STATUS -> repository.saveDeviceStatus(stateToSave.deviceStatus, widgetId = targetId, refresh = refresh)
            WidgetType.MOOD_QUOTE -> repository.saveMoodQuote(stateToSave.moodQuote, widgetId = targetId, refresh = refresh)
        }
    }

    fun receiverClassFor(t: WidgetType): Class<*> = when (t) {
        WidgetType.COUNTDOWN -> CountdownWidgetReceiver::class.java
        WidgetType.HABIT -> HabitWidgetReceiver::class.java
        WidgetType.WATER -> WaterWidgetReceiver::class.java
        WidgetType.POMODORO -> PomodoroWidgetReceiver::class.java
        WidgetType.TODO -> TodoWidgetReceiver::class.java
        WidgetType.DAY_SUMMARY -> DaySummaryWidgetReceiver::class.java
        WidgetType.DEVICE_STATUS -> DeviceStatusWidgetReceiver::class.java
        WidgetType.MOOD_QUOTE -> MoodQuoteWidgetReceiver::class.java
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val imageKey = if (widgetId > 0) "${type.id}_$widgetId" else "pending_${type.id}"
            val savedPath = WidgetBitmapHelper.saveResizedWidgetImage(context, imageKey, uri)
            if (savedPath != null) {
                updateStyle { it.copy(backgroundImagePath = savedPath) }
            }
        }
    }

    val style = currentStyle()

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                // Barra superior
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = type.title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (widgetId > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "En pantalla",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            draftState = AllWidgetsState()
                            scope.launch {
                                val msg = if (widgetId > 0) "Diseño restaurado · toca Guardar para aplicar"
                                else "Diseño restaurado al original"
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Restaurar default",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Vista previa FIJA arriba mientras se hace scroll abajo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 14.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetPreviewByType(type = type, state = draftState)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(Modifier.height(2.dp))

                    // Contenido específico de cada widget
                    SectionBox(title = "Contenido") {
                        when (type) {
                            WidgetType.COUNTDOWN -> {
                                val emojis = listOf("🌸", "✈️", "🎓", "🎂", "🎮", "❤️", "🥐", "⭐")
                                OutlinedTextField(
                                    value = draftState.countdown.title,
                                    onValueChange = {
                                        draftState = draftState.copy(
                                            countdown = draftState.countdown.copy(title = it.take(28))
                                        )
                                    },
                                    label = { Text("Nombre del evento") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                EmojiPickerRow(
                                    emojis = emojis,
                                    selected = draftState.countdown.emoji,
                                    onSelect = {
                                        draftState = draftState.copy(countdown = draftState.countdown.copy(emoji = it))
                                    }
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Fecha: ${draftState.countdown.formattedDate()}", fontWeight = FontWeight.Bold)
                                }
                            }

                            WidgetType.HABIT -> {
                                val emojis = listOf("📖", "🏃", "🧘", "💪", "🎨", "🎸", "💻", "🌿")
                                OutlinedTextField(
                                    value = draftState.habit.title,
                                    onValueChange = {
                                        draftState = draftState.copy(habit = draftState.habit.copy(title = it.take(24)))
                                    },
                                    label = { Text("Hábito diario") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                EmojiPickerRow(
                                    emojis = emojis,
                                    selected = draftState.habit.emoji,
                                    onSelect = {
                                        draftState = draftState.copy(habit = draftState.habit.copy(emoji = it))
                                    }
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Historial de últimos 14 días (toca para marcar/desmarcar)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                val bits = draftState.habit.historyBooleans()
                                val todayDate = LocalDate.now()
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (rowIdx in 0..1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            for (colIdx in 0..6) {
                                                val dayIdx = rowIdx * 7 + colIdx
                                                val done = bits[dayIdx]
                                                val dateNum = todayDate.minusDays((13 - dayIdx).toLong()).dayOfMonth
                                                val isToday = dayIdx == 13
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(36.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (done) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.surfaceVariant
                                                        )
                                                        .border(
                                                            width = if (isToday) 2.dp else 0.dp,
                                                            color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                            shape = RoundedCornerShape(10.dp)
                                                        )
                                                        .clickable {
                                                            draftState = draftState.copy(habit = draftState.habit.toggleDay(dayIdx))
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = dateNum.toString(),
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isToday || done) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = if (done) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            WidgetType.WATER -> {
                                Text("Mostrar en", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WaterDisplayUnit.entries.forEach { unit ->
                                        FilterChip(
                                            selected = draftState.water.displayUnit == unit,
                                            onClick = { draftState = draftState.copy(water = draftState.water.copy(displayUnit = unit)) },
                                            label = { Text(unit.label, fontSize = 12.sp) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Meta diaria (ml)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1500, 2000, 2500, 3000).forEach { goal ->
                                        FilterChip(
                                            selected = draftState.water.goalMl == goal,
                                            onClick = { draftState = draftState.copy(water = draftState.water.copy(goalMl = goal)) },
                                            label = { Text("${goal}ml", fontSize = 12.sp) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Cantidad por toque", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(150, 250, 350, 500).forEach { step ->
                                        FilterChip(
                                            selected = draftState.water.stepMl == step,
                                            onClick = { draftState = draftState.copy(water = draftState.water.copy(stepMl = step)) },
                                            label = { Text("${step}ml", fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            WidgetType.POMODORO -> {
                                Text("Duración de sesión", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(15, 25, 45, 60).forEach { mins ->
                                        FilterChip(
                                            selected = draftState.pomodoro.focusMinutes == mins,
                                            onClick = {
                                                draftState = draftState.copy(
                                                    pomodoro = draftState.pomodoro.copy(
                                                        focusMinutes = mins,
                                                        remainingSeconds = mins * 60,
                                                        isRunning = false
                                                    )
                                                )
                                            },
                                            label = { Text("${mins} min", fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            WidgetType.TODO -> {
                                OutlinedTextField(
                                    value = draftState.todo.title,
                                    onValueChange = { draftState = draftState.copy(todo = draftState.todo.copy(title = it.take(22))) },
                                    label = { Text("Título de la lista") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newTodoText,
                                        onValueChange = { newTodoText = it.take(40) },
                                        label = { Text("Nueva tarea") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (newTodoText.isNotBlank()) {
                                                val item = TodoItemData(UUID.randomUUID().toString(), newTodoText.trim(), false)
                                                draftState = draftState.copy(
                                                    todo = draftState.todo.copy(items = draftState.todo.items + item)
                                                )
                                                newTodoText = ""
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Agregar", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                draftState.todo.items.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = (if (item.done) "✓ " else "• ") + item.text,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                draftState = draftState.copy(
                                                    todo = draftState.todo.copy(items = draftState.todo.items.filterNot { it.id == item.id })
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            WidgetType.DAY_SUMMARY -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Clima real según tu ubicación",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    "Usa ubicación aproximada (ciudad/zona)",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = draftState.daySummary.useLiveWeather,
                                                onCheckedChange = { enabled ->
                                                    draftState = draftState.copy(
                                                        daySummary = draftState.daySummary.copy(useLiveWeather = enabled)
                                                    )
                                                    if (enabled) {
                                                        if (hasLocationPerm) {
                                                            scope.launch { refreshLiveWeather(showFeedback = true) }
                                                        } else {
                                                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                        }
                                                    } else {
                                                        WeatherSyncWorker.cancelPeriodic(context)
                                                    }
                                                }
                                            )
                                        }

                                        if (draftState.daySummary.useLiveWeather) {
                                            if (!hasLocationPerm) {
                                                Text(
                                                    "Necesita permiso de ubicación aproximada para mostrar la temperatura real donde estás.",
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = {
                                                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                        },
                                                        shape = RoundedCornerShape(12.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Permitir ubicación", fontSize = 12.sp)
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            val intent = Intent(
                                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                                Uri.fromParts("package", context.packageName, null)
                                                            )
                                                            context.startActivity(intent)
                                                        }
                                                    ) {
                                                        Text("Ajustes", fontSize = 12.sp)
                                                    }
                                                }
                                            } else {
                                                val lastTimeLabel = if (draftState.daySummary.lastWeatherSyncMs > 0L) {
                                                    val hhmm = Instant.ofEpochMilli(draftState.daySummary.lastWeatherSyncMs)
                                                        .atZone(ZoneId.systemDefault())
                                                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                                                    " · Actualizado $hhmm"
                                                } else {
                                                    ""
                                                }
                                                Text(
                                                    text = "📍 ${draftState.daySummary.locationName.ifBlank { "Ubicación activa" }}$lastTimeLabel",
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                OutlinedButton(
                                                    onClick = { scope.launch { refreshLiveWeather(showFeedback = true) } },
                                                    enabled = !isFetchingWeather,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        if (isFetchingWeather) "Actualizando clima..." else "Actualizar clima ahora",
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draftState.daySummary.temperature,
                                        onValueChange = { draftState = draftState.copy(daySummary = draftState.daySummary.copy(temperature = it.take(8))) },
                                        label = { Text("Temp") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    OutlinedTextField(
                                        value = draftState.daySummary.weatherDesc,
                                        onValueChange = { draftState = draftState.copy(daySummary = draftState.daySummary.copy(weatherDesc = it.take(28))) },
                                        label = { Text("Clima") },
                                        singleLine = true,
                                        modifier = Modifier.weight(2f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = newEventTitle,
                                    onValueChange = { newEventTitle = it.take(36) },
                                    label = { Text("Nueva cita o evento") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newEventPlace,
                                        onValueChange = { newEventPlace = it.take(36) },
                                        label = { Text("Hora / lugar (opcional)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (newEventTitle.isNotBlank()) {
                                                val ev = DayEventItem(
                                                    id = UUID.randomUUID().toString(),
                                                    title = newEventTitle.trim(),
                                                    place = newEventPlace.trim(),
                                                    done = false
                                                )
                                                draftState = draftState.copy(
                                                    daySummary = draftState.daySummary.copy(events = draftState.daySummary.events + ev)
                                                )
                                                newEventTitle = ""
                                                newEventPlace = ""
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Agregar cita", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                draftState.daySummary.events.forEach { ev ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = (if (ev.done) "✓ " else "• ") + ev.title,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (ev.place.isNotBlank()) {
                                                Text(ev.place, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                draftState = draftState.copy(
                                                    daySummary = draftState.daySummary.copy(events = draftState.daySummary.events.filterNot { it.id == ev.id })
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            WidgetType.DEVICE_STATUS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Mostrar almacenamiento libre", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Switch(
                                        checked = draftState.deviceStatus.showStorage,
                                        onCheckedChange = {
                                            draftState = draftState.copy(deviceStatus = draftState.deviceStatus.copy(showStorage = it))
                                        }
                                    )
                                }
                            }

                            WidgetType.MOOD_QUOTE -> {
                                val activeIds = draftState.moodQuote.moods.map { CuteMoodCatalog.normalizeId(it) }.distinct()
                                val selectedId = CuteMoodCatalog.normalizeId(draftState.moodQuote.selectedMood)

                                fun removeMood(idToRemove: String) {
                                    if (activeIds.size <= 1) {
                                        scope.launch { snackbarHostState.showSnackbar("Deja al menos 1 sticker en el widget") }
                                        return
                                    }
                                    val nextList = activeIds - idToRemove
                                    draftState = draftState.copy(
                                        moodQuote = draftState.moodQuote.copy(
                                            moods = nextList,
                                            selectedMood = if (selectedId in nextList) selectedId else nextList.first()
                                        )
                                    )
                                }

                                Text(
                                    text = "En tu widget (${activeIds.size}/5)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    activeIds.forEach { id ->
                                        val item = CuteMoodCatalog.resolve(id)
                                        val isCurrent = item.id == selectedId
                                        Box(modifier = Modifier.size(50.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .align(Alignment.BottomStart)
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = if (isCurrent) 2.5.dp else 0.dp,
                                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                        shape = CircleShape
                                                    )
                                                    .padding(3.dp)
                                                    .clickable {
                                                        draftState = draftState.copy(
                                                            moodQuote = draftState.moodQuote.copy(selectedMood = item.id)
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    painter = painterResource(item.drawableRes),
                                                    contentDescription = item.label,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                                )
                                            }
                                            if (activeIds.size > 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.errorContainer)
                                                        .clickable { removeMood(item.id) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Quitar ${item.label}",
                                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Elige stickers",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CuteMoodCatalog.all.chunked(5).forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            rowItems.forEach { mood ->
                                                val active = mood.id in activeIds
                                                Box(
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (active) MaterialTheme.colorScheme.primaryContainer
                                                            else Color.Transparent
                                                        )
                                                        .border(
                                                            width = if (active) 2.5.dp else 1.dp,
                                                            color = if (active) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                            shape = CircleShape
                                                        )
                                                        .padding(3.dp)
                                                        .clickable {
                                                            if (active) {
                                                                removeMood(mood.id)
                                                            } else if (activeIds.size < 5) {
                                                                val nextList = activeIds + mood.id
                                                                draftState = draftState.copy(
                                                                    moodQuote = draftState.moodQuote.copy(
                                                                        moods = nextList,
                                                                        selectedMood = if (selectedId in nextList) selectedId else nextList.first()
                                                                    )
                                                                )
                                                            } else {
                                                                scope.launch {
                                                                    snackbarHostState.showSnackbar("Máximo 5: quita uno con ✕ para añadir otro")
                                                                }
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Image(
                                                        painter = painterResource(mood.drawableRes),
                                                        contentDescription = mood.label,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Frases",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newQuoteText,
                                        onValueChange = { newQuoteText = it.take(90) },
                                        label = { Text("Nueva frase") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (newQuoteText.isNotBlank()) {
                                                draftState = draftState.copy(
                                                    moodQuote = draftState.moodQuote.copy(
                                                        quotes = draftState.moodQuote.quotes + newQuoteText.trim()
                                                    )
                                                )
                                                newQuoteText = ""
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Agregar frase", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                draftState.moodQuote.quotes.forEachIndexed { idx, q ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "“$q”",
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (draftState.moodQuote.quotes.size > 1) {
                                                    val updated = draftState.moodQuote.quotes.toMutableList().apply { removeAt(idx) }
                                                    draftState = draftState.copy(
                                                        moodQuote = draftState.moodQuote.copy(quotes = updated, currentQuoteIndex = 0)
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (type.isShareable) {
                        val activeSharedId = currentSharedId()
                        val sharedDoc = socialState.sharedWidgets.find { it.sharedId == activeSharedId }

                        SectionBox(title = "Compartir") {
                            if (activeSharedId.isNotBlank()) {
                                val members = sharedDoc?.memberNames?.values?.joinToString(" · ")
                                    ?.takeIf { it.isNotBlank() } ?: "Amigos conectados"
                                Text(
                                    text = "Sincronizado con: $members",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val extraFriends = socialState.friends.filter { f ->
                                    f.uid !in (sharedDoc?.memberUids ?: emptyList()) &&
                                        f.uid !in (sharedDoc?.invitedUids ?: emptyList())
                                }
                                if (extraFriends.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "Invitar más amigos",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        extraFriends.forEach { friend ->
                                            val picked = friend.uid in selectedFriendUids
                                            FilterChip(
                                                selected = picked,
                                                onClick = {
                                                    selectedFriendUids = if (picked) selectedFriendUids - friend.uid
                                                    else selectedFriendUids + friend.uid
                                                },
                                                label = { Text(friend.displayName, fontSize = 12.sp) }
                                            )
                                        }
                                    }
                                    if (selectedFriendUids.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val invitees = extraFriends.filter { it.uid in selectedFriendUids }
                                                    val res = FirebaseSocialManager.inviteMoreFriends(
                                                        sharedId = activeSharedId,
                                                        type = type,
                                                        widgetTitle = SharedPayloadCodec.displayTitle(type, draftState),
                                                        friends = invitees
                                                    )
                                                    res.onSuccess {
                                                        selectedFriendUids = emptySet()
                                                        snackbarHostState.showSnackbar("Invitación enviada")
                                                    }.onFailure { err ->
                                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Error al invitar")
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Enviar invitación", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (!socialState.isSignedIn) {
                                Text(
                                    text = "Conecta tu cuenta de Google en Amigos para compartir widgets.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (socialState.friends.isEmpty()) {
                                Text(
                                    text = "Agrega amigos en la pestaña Amigos para compartir.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Compartir con amigos",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Cada uno personaliza su estilo local",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = shareEnabled,
                                        onCheckedChange = { shareEnabled = it }
                                    )
                                }

                                if (shareEnabled) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        socialState.friends.forEach { friend ->
                                            val picked = friend.uid in selectedFriendUids
                                            FilterChip(
                                                selected = picked,
                                                onClick = {
                                                    selectedFriendUids = if (picked) selectedFriendUids - friend.uid
                                                    else selectedFriendUids + friend.uid
                                                },
                                                label = { Text(friend.displayName, fontSize = 12.sp) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SectionBox(title = "Fondo") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (style.hasCustomImage) "Cambiar imagen" else "Elegir imagen", fontWeight = FontWeight.Bold)
                            }
                            if (style.hasCustomImage) {
                                OutlinedButton(
                                    onClick = { updateStyle { it.copy(backgroundImagePath = null) } },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Quitar")
                                }
                            }
                        }

                        if (style.hasCustomImage) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Desvanecido",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = style.useFadeOverlay,
                                    onCheckedChange = { enabled -> updateStyle { it.copy(useFadeOverlay = enabled) } }
                                )
                            }

                            if (style.useFadeOverlay) {
                                Spacer(Modifier.height(10.dp))
                                Text("Color del desvanecido", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                val rainbowBrush = Brush.sweepGradient(
                                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FadeColorOption.entries.forEach { option ->
                                        val selected = style.fadeColorOption == option
                                        val previewColor = when (option) {
                                            FadeColorOption.AUTO -> style.palette.surfaceColor
                                            FadeColorOption.CUSTOM -> Color(style.customFadeColorArgb.toInt())
                                            else -> option.color
                                        }
                                        val circleMod = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .let { m ->
                                                if (option == FadeColorOption.CUSTOM) m.background(rainbowBrush)
                                                else m.background(previewColor)
                                            }
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable { updateStyle { it.copy(fadeColorOption = option) } }

                                        Box(modifier = circleMod, contentAlignment = Alignment.Center) {
                                            if (selected) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    null,
                                                    tint = if (option == FadeColorOption.CUSTOM || previewColor.luminance() > 0.4f) Color.Black else Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (style.fadeColorOption == FadeColorOption.CUSTOM) {
                                    Spacer(Modifier.height(12.dp))
                                    ColorWheelWithPresets(
                                        selectedColor = Color(style.customFadeColorArgb.toInt()),
                                        onColorSelected = { c ->
                                            updateStyle { it.copy(customFadeColorArgb = c.toArgb().toLong() and 0xFFFFFFFFL) }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    SectionBox(title = "Color de texto") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Contraste automático",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = style.autoContrastText,
                                onCheckedChange = { auto -> updateStyle { it.copy(autoContrastText = auto) } }
                            )
                        }

                        if (!style.autoContrastText) {
                            Spacer(Modifier.height(12.dp))
                            ColorWheelWithPresets(
                                selectedColor = Color(style.customTextColorArgb.toInt()),
                                onColorSelected = { c ->
                                    updateStyle { it.copy(customTextColorArgb = c.toArgb().toLong() and 0xFFFFFFFFL) }
                                }
                            )
                        }
                    }

                    SectionBox(title = "Paleta") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WidgetPalette.entries.forEach { palette ->
                                val selected = style.palette == palette
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(palette.surfaceColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.5.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else palette.accentColor,
                                            shape = CircleShape
                                        )
                                        .clickable { updateStyle { it.copy(palette = palette) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier.size(20.dp).clip(CircleShape).background(palette.accentColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, null, tint = palette.onAccentColor, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SectionBox(title = "Forma y tamaño") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetShape.entries.forEach { shape ->
                                FilterChip(
                                    selected = style.shape == shape,
                                    onClick = { updateStyle { it.copy(shape = shape) } },
                                    label = { Text(shape.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetSizePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = style.sizePreset == preset,
                                    onClick = { updateStyle { it.copy(sizePreset = preset) } },
                                    label = { Text(preset.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                // Acciones inferiores
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 10.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (widgetId > 0) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (!prepareSharedBeforeSaveOrPin()) return@launch
                                        persistCurrentWidget()
                                        snackbarHostState.showSnackbar("Guardado")
                                    }
                                },
                                enabled = !isSharingBusy,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(if (isSharingBusy) "Compartiendo..." else "Guardar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (!prepareSharedBeforeSaveOrPin()) return@launch
                                        val manager = AppWidgetManager.getInstance(context)
                                        val provider = ComponentName(context, receiverClassFor(type))
                                        if (manager.isRequestPinAppWidgetSupported) {
                                            persistCurrentWidget(
                                                targetId = WidgetsRepository.PENDING_PIN_WIDGET_ID,
                                                refresh = false
                                            )
                                            val callbackIntent = Intent(context, PinWidgetCallbackReceiver::class.java).apply {
                                                putExtra(PinWidgetCallbackReceiver.EXTRA_WIDGET_TYPE, type.id)
                                                putExtra(
                                                    PinWidgetCallbackReceiver.EXTRA_SOURCE_WIDGET_ID,
                                                    WidgetsRepository.PENDING_PIN_WIDGET_ID
                                                )
                                            }
                                            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                                            val successCallback = PendingIntent.getBroadcast(
                                                context,
                                                1000 + type.ordinal,
                                                callbackIntent,
                                                flags
                                            )
                                            manager.requestPinAppWidget(provider, null, successCallback)
                                        } else {
                                            persistCurrentWidget(targetId = 0, refresh = true)
                                            snackbarHostState.showSnackbar("Mantén presionado tu escritorio y elige PanOrama")
                                        }
                                    }
                                },
                                enabled = !isSharingBusy,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSharingBusy) "Enviando..." else "Añadir al inicio", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker && type == WidgetType.COUNTDOWN) {
        val initialMillis = LocalDate.ofEpochDay(draftState.countdown.targetDateEpochDay)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            draftState = draftState.copy(countdown = draftState.countdown.copy(targetDateEpochDay = picked))
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } }
        ) { DatePicker(state = datePickerState) }
    }
}

@Composable
private fun SectionBox(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun EmojiPickerRow(
    emojis: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        emojis.forEach { emoji ->
            val isSelected = selected == emoji
            Surface(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onSelect(emoji) },
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 19.sp)
                }
            }
        }
    }
}
