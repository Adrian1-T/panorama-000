package com.panorama.widgets.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AppAccentPreset
import com.panorama.widgets.data.AppSettings
import com.panorama.widgets.data.AppThemeMode
import com.panorama.widgets.data.reminder.DailyReminderWorker
import kotlinx.coroutines.launch

@Composable
fun AppSettingsScreen(
    settings: AppSettings,
    onSaveSettings: suspend (AppSettings) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val updated = settings.copy(dailyReminderEnabled = true)
                onSaveSettings(updated)
                DailyReminderWorker.schedule(context, updated.reminderHour, forceReplace = true)
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permiso denegado: activa notificaciones en Ajustes del teléfono.")
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = colors.onBackground
                )
            }
            Text(
                text = "Ajustes",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onBackground
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Temas generales de la app
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Tema", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    scope.launch { onSaveSettings(settings.copy(themeMode = mode)) }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 66.dp, height = 46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(mode.background)
                                        .border(
                                            width = if (selected) 3.dp else 1.5.dp,
                                            color = if (selected) colors.primary else mode.onSurfaceVariant.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 34.dp, height = 18.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(mode.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = mode.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = colors.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Color principal de la app (solo bolitas de colores)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Color principal", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppAccentPreset.entries.forEach { preset ->
                            val selected = settings.accentPreset == preset
                            val swatchColor = if (settings.themeMode.isDark) preset.primaryDark else preset.primaryLight
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = colors.onBackground,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        scope.launch { onSaveSettings(settings.copy(accentPreset = preset)) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        null,
                                        tint = if (settings.themeMode.isDark) Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cerezo en inicio
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Cerezo al iniciar",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.showSplashCherry,
                        onCheckedChange = { show ->
                            scope.launch { onSaveSettings(settings.copy(showSplashCherry = show)) }
                        }
                    )
                }
            }

            // Recordatorio diario opcional
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Recordatorio diario",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                "Solo si te falta tu hábito o agua",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.dailyReminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !DailyReminderWorker.hasNotificationPermission(context)
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        scope.launch {
                                            val updated = settings.copy(dailyReminderEnabled = true)
                                            onSaveSettings(updated)
                                            DailyReminderWorker.schedule(context, updated.reminderHour, forceReplace = true)
                                        }
                                    }
                                } else {
                                    scope.launch {
                                        onSaveSettings(settings.copy(dailyReminderEnabled = false))
                                        DailyReminderWorker.cancel(context)
                                    }
                                }
                            }
                        )
                    }

                    if (settings.dailyReminderEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Hora del aviso",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(18, 19, 20, 21, 22).forEach { hour ->
                                FilterChip(
                                    selected = settings.reminderHour == hour,
                                    onClick = {
                                        scope.launch {
                                            val updated = settings.copy(reminderHour = hour)
                                            onSaveSettings(updated)
                                            DailyReminderWorker.schedule(context, hour, forceReplace = true)
                                        }
                                    },
                                    label = { Text("${hour}:00", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primary,
                                        selectedLabelColor = colors.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
    }
}
