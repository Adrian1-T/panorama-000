package com.panorama.widgets.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.update.AppUpdateManager
import com.panorama.widgets.data.update.AvailableAppUpdate
import com.panorama.widgets.data.update.DownloadInstallResult
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppUpdateDialog(
    update: AvailableAppUpdate,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var downloading by remember(update) { mutableStateOf(false) }
    var progress by remember(update) { mutableIntStateOf(0) }
    var errorMsg by remember(update) { mutableStateOf<String?>(null) }
    var pendingFileForPermission by remember(update) { mutableStateOf<File?>(null) }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Text(
                text = "Encontramos una actualización",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versión v${update.versionName} disponible. ¿Deseas instalarla?",
                    fontSize = 14.sp,
                    color = colors.onSurface
                )
                if (update.releaseNotes.isNotBlank()) {
                    Text(
                        text = update.releaseNotes,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                if (downloading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Descargando actualización... $progress%",
                        fontSize = 12.sp,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (pendingFileForPermission != null) {
                    Text(
                        text = "Activa \"Instalar apps desconocidas\" para PanOrama y luego presiona Instalar.",
                        fontSize = 12.sp,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        fontSize = 12.sp,
                        color = colors.error
                    )
                }
            }
        },
        confirmButton = {
            val filePending = pendingFileForPermission
            when {
                downloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Descargando...")
                    }
                }
                filePending != null -> {
                    Button(onClick = {
                        when (val res = AppUpdateManager.launchInstallerOrAskPermission(context, filePending)) {
                            DownloadInstallResult.InstallerOpened -> onDismiss()
                            is DownloadInstallResult.NeedsInstallPermission -> {
                                AppUpdateManager.openInstallPermissionSettings(context)
                            }
                            is DownloadInstallResult.Error -> errorMsg = res.message
                        }
                    }) {
                        Text("Permitir / Instalar")
                    }
                }
                else -> {
                    Button(onClick = {
                        errorMsg = null
                        downloading = true
                        progress = 0
                        scope.launch {
                            when (val res = AppUpdateManager.downloadAndInstall(context, update) { progress = it }) {
                                DownloadInstallResult.InstallerOpened -> {
                                    downloading = false
                                    onDismiss()
                                }
                                is DownloadInstallResult.NeedsInstallPermission -> {
                                    downloading = false
                                    pendingFileForPermission = res.apkFile
                                    AppUpdateManager.openInstallPermissionSettings(context)
                                }
                                is DownloadInstallResult.Error -> {
                                    downloading = false
                                    errorMsg = res.message
                                }
                            }
                        }
                    }) {
                        Text("Sí, instalar")
                    }
                }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) {
                    Text("No")
                }
            }
        }
    )
}
