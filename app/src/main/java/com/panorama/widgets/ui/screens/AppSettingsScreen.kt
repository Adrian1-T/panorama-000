package com.panorama.widgets.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.BuildConfig
import com.panorama.widgets.data.AppAccentPreset
import com.panorama.widgets.data.AppIconManager
import com.panorama.widgets.data.AppSettings
import com.panorama.widgets.data.AppThemeMode
import com.panorama.widgets.data.reminder.DailyReminderWorker
import com.panorama.widgets.data.update.AppUpdateManager
import com.panorama.widgets.data.update.AvailableAppUpdate
import com.panorama.widgets.data.update.UpdateCheckResult
import com.panorama.widgets.ui.components.AppUpdateDialog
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
    val isDark = settings.themeMode.resolvedIsDark(isSystemInDarkTheme())
    val snackbarHostState = remember { SnackbarHostState() }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<AvailableAppUpdate?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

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
                            val previewBgBrush = if (mode == AppThemeMode.SYSTEM) {
                                Brush.horizontalGradient(listOf(Color(0xFFF6F2FC), Color(0xFF13101B)))
                            } else {
                                Brush.horizontalGradient(listOf(mode.background, mode.background))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        val updated = settings.copy(themeMode = mode)
                                        onSaveSettings(updated)
                                        if (updated.syncLauncherIconWithTheme) {
                                            AppIconManager.syncIcon(context, updated)
                                        }
                                    }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 66.dp, height = 46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(previewBgBrush)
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
                                            .background(
                                                if (mode == AppThemeMode.SYSTEM) colors.surface else mode.surface
                                            ),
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

            // Color principal de la app (solo bolitas de colores + opcional Sistema)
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
                            val swatchColor = if (isDark) preset.primaryDark else preset.primaryLight
                            val swatchBrush = if (preset == AppAccentPreset.SYSTEM) {
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFF7743DB),
                                        Color(0xFFD81B60),
                                        Color(0xFF1A65B0),
                                        Color(0xFF2A6B3D),
                                        Color(0xFF7743DB)
                                    )
                                )
                            } else {
                                Brush.linearGradient(listOf(swatchColor, swatchColor))
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        val updated = settings.copy(accentPreset = preset)
                                        onSaveSettings(updated)
                                        if (updated.syncLauncherIconWithTheme) {
                                            AppIconManager.syncIcon(context, updated)
                                        }
                                    }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(swatchBrush)
                                        .border(
                                            width = if (selected) 3.dp else 0.dp,
                                            color = colors.onBackground,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            null,
                                            tint = if (preset == AppAccentPreset.SYSTEM) Color.White else if (isDark) Color.Black else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else if (preset == AppAccentPreset.SYSTEM) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (preset == AppAccentPreset.SYSTEM) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = preset.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sincronizar ícono del escritorio con el tema (opcional)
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
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            "Ícono igual al tema",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            "Cambia el logo de tu pantalla de inicio según claro/oscuro y color elegido (Android puede tardar unos segundos).",
                            fontSize = 11.5.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.syncLauncherIconWithTheme,
                        onCheckedChange = { sync ->
                            scope.launch {
                                val updated = settings.copy(syncLauncherIconWithTheme = sync)
                                onSaveSettings(updated)
                                AppIconManager.syncIcon(context, updated)
                                snackbarHostState.showSnackbar(
                                    if (sync) "Ícono actualizado según tu tema (puede tardar unos segundos en verse)"
                                    else "Ícono morado clásico restaurado"
                                )
                            }
                        }
                    )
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

            // Buscar actualizaciones en GitHub
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Actualizaciones",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                "Versión actual: v${BuildConfig.VERSION_NAME}",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Button(
                            enabled = !checkingUpdate,
                            onClick = {
                                checkingUpdate = true
                                updateStatusText = null
                                scope.launch {
                                    when (val res = AppUpdateManager.checkForUpdate()) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            availableUpdate = res.update
                                            updateStatusText = "Disponible v${res.update.versionName}"
                                        }
                                        is UpdateCheckResult.UpToDate -> {
                                            updateStatusText = "Ya tienes la última versión (v${res.currentVersion})"
                                        }
                                        is UpdateCheckResult.Error -> {
                                            updateStatusText = res.message
                                        }
                                    }
                                    checkingUpdate = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (checkingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onPrimary
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (checkingUpdate) "  Buscando..." else "  Buscar actualización",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!updateStatusText.isNullOrBlank()) {
                        Text(
                            text = updateStatusText.orEmpty(),
                            fontSize = 12.sp,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Acerca de, Privacidad y Términos de uso
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Acerca de PanOrama",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Text(
                        "Widgets personalizables y espacios compartidos con amigos. Versión v${BuildConfig.VERSION_NAME} (edición de pruebas).",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPrivacyDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "  Privacidad",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { showTermsDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "  Términos",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = {
                Text("Privacidad y permisos", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "PanOrama solo solicita los permisos necesarios para cada widget:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        "• Cuenta de Google y Firebase: si inicias sesión, guarda tu nombre, código de amigo y los datos de widgets compartidos (ánimos, notas, listas, recuerdos Polaroid, sueño, toques y preguntas) para sincronizarlos únicamente con los amigos del grupo.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "• Acceso de uso (Control de sueño): opcional. Solo consulta eventos de pantalla encendida/apagada por la noche para estimar horas de sueño y pausas.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "• Ubicación aproximada (Mi día): opcional. Se usa únicamente para consultar el clima local.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "• Bluetooth y Notificaciones: opcionales, para mostrar batería de audífonos, recordatorios y alertas de toques recibidos.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "• Actualizaciones (GitHub): verifica versiones nuevas en Adrian1-T/panorama-000 y descarga el APK solo si tú confirmas la instalación.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "PanOrama no muestra anuncios ni vende tus datos a terceros.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Entendido")
                }
            }
        )
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = {
                Text("Términos y condiciones", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "1. Edición de pruebas (Beta): PanOrama es una aplicación independiente en desarrollo continuo y se proporciona tal cual, para pruebas con amigos.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "2. Contenido compartido: cada persona es responsable de los textos, notas, respuestas e imágenes Polaroid que publica en sus grupos compartidos. Úsalos con respeto.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "3. Control de tus widgets: puedes dejar de compartir cualquier widget, borrar tus datos locales o cerrar sesión cuando quieras desde la app.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "4. Estimaciones locales: las mediciones de sueño basadas en el uso de pantalla son aproximadas y no sustituyen asesoría médica.",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    availableUpdate?.let { pendingUpdate ->
        AppUpdateDialog(
            update = pendingUpdate,
            onDismiss = { availableUpdate = null }
        )
    }
}
