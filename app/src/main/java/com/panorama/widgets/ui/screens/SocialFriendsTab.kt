package com.panorama.widgets.ui.screens

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.GroupNoteHistoryItem
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.data.social.SharedPayloadCodec
import com.panorama.widgets.data.social.SharedWidgetDoc
import com.panorama.widgets.data.social.SharedWidgetsSyncWorker
import com.panorama.widgets.data.social.SocialUiState
import com.panorama.widgets.widget.PinWidgetCallbackReceiver
import com.panorama.widgets.widget.receiverClassForWidgetType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SocialFriendsTab(
    socialState: SocialUiState,
    repository: WidgetsRepository
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var friendQuery by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }

    val notesByFriend = remember(socialState.sharedWidgets) {
        val noteDocs = socialState.sharedWidgets.filter { it.widgetType == WidgetType.GROUP_NOTE.id }
        val flatNotes = noteDocs.flatMap { doc ->
            val decoded = SharedPayloadCodec.decodeGroupNote(doc)
            val items = if (decoded.history.isNotEmpty()) {
                decoded.history
            } else if (decoded.currentText.isNotBlank() && decoded.updatedAtMs > 0L) {
                listOf(
                    GroupNoteHistoryItem(
                        id = "current_${doc.sharedId}",
                        authorUid = decoded.authorUid,
                        authorName = decoded.authorName.ifBlank { "Amigo" },
                        text = decoded.currentText,
                        createdAtMs = decoded.updatedAtMs
                    )
                )
            } else {
                emptyList()
            }
            val boardTitle = decoded.title.ifBlank { doc.title.ifBlank { "Pizarrón" } }
            items.map { item -> boardTitle to item }
        }
        flatNotes
            .groupBy { (_, item) -> item.authorName.ifBlank { "Amigo" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    fun pinSharedDocToHome(doc: SharedWidgetDoc) {
        scope.launch {
            val type = WidgetType.entries.find { it.id == doc.widgetType } ?: return@launch
            repository.stagePendingSharedWidget(doc)
            val manager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, receiverClassForWidgetType(type))
            if (manager.isRequestPinAppWidgetSupported) {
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
                    3000 + doc.sharedId.hashCode(),
                    callbackIntent,
                    flags
                )
                manager.requestPinAppWidget(provider, null, successCallback)
            } else {
                snackbarHostState.showSnackbar("Mantén presionado tu escritorio y elige PanOrama")
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        if (!socialState.isSignedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = colors.surface
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = colors.primary)
                        }
                        Text(
                            text = "Amigos y compartidos",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Inicia sesión con Google para agregar amigos y compartir widgets en vivo.",
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                if (isBusy) return@Button
                                isBusy = true
                                scope.launch {
                                    val res = FirebaseSocialManager.signInWithGoogle(context)
                                    isBusy = false
                                    res.onSuccess {
                                        SharedWidgetsSyncWorker.schedulePeriodic(context)
                                        FirebaseSocialManager.pullAllSharedWidgetsOnce(context)
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "No se pudo iniciar sesión")
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            )
                        ) {
                            Text(
                                if (isBusy) "Conectando..." else "Continuar con Google",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Al continuar, tu nombre, código de amigo y widgets compartidos se guardan de forma segura en Firebase. Puedes ver detalles en Ajustes > Privacidad.",
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val profile = socialState.profile
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Perfil + código de amigo
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (profile?.displayName?.firstOrNull() ?: 'P').uppercase(),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile?.displayName ?: "Usuario",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val code = profile?.friendCode.orEmpty()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.clickable {
                                                clipboard.setText(AnnotatedString(code))
                                                scope.launch { snackbarHostState.showSnackbar("Código copiado: $code") }
                                            }
                                        ) {
                                            Text(
                                                text = code,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.primary
                                            )
                                            Icon(
                                                Icons.Rounded.ContentCopy,
                                                contentDescription = "Copiar código",
                                                tint = colors.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    scope.launch {
                                                        FirebaseSocialManager.rerollFriendCode()
                                                            .onSuccess { newCode ->
                                                                snackbarHostState.showSnackbar("Nuevo código: $newCode")
                                                            }
                                                            .onFailure { err ->
                                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "No se pudo cambiar")
                                                            }
                                                    }
                                                },
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.primaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AutoAwesome,
                                                    contentDescription = "Cambiar código",
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Cambiar",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        FirebaseSocialManager.signOut(context)
                                        SharedWidgetsSyncWorker.cancelPeriodic(context)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Cerrar sesión",
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Invitaciones pendientes de widgets compartidos
                if (socialState.pendingWidgetInvites.isNotEmpty()) {
                    item {
                        Text(
                            text = "Invitaciones de widgets",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(socialState.pendingWidgetInvites, key = { it.id }) { invite ->
                        val type = WidgetType.entries.find { it.id == invite.widgetType }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = colors.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = invite.widgetTitle.ifBlank { type?.title ?: "Widget" },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "${type?.title ?: "Widget"} · de ${invite.fromName}",
                                        fontSize = 12.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                FirebaseSocialManager.respondToWidgetInvite(invite, accept = false)
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Rechazar", fontSize = 12.5.sp)
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val res = FirebaseSocialManager.respondToWidgetInvite(invite, accept = true)
                                                res.onSuccess { doc ->
                                                    if (doc != null) {
                                                        pinSharedDocToHome(doc)
                                                    }
                                                }.onFailure { err ->
                                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Error al aceptar")
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1.3f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Aceptar widget", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Solicitudes de amistad pendientes
                if (socialState.incomingFriendRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "Solicitudes de amistad",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(socialState.incomingFriendRequests, key = { it.id }) { req ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.fromName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                    Text(req.fromCode, fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch { FirebaseSocialManager.respondToFriendRequest(req.id, accept = false) }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("No", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch { FirebaseSocialManager.respondToFriendRequest(req.id, accept = true) }
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Aceptar", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Añadir amigo
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Agregar amigo",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = friendQuery,
                                    onValueChange = { friendQuery = it },
                                    label = { Text("Código (CHERRY-..., PAN-...) o correo") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                IconButton(
                                    onClick = {
                                        if (friendQuery.isBlank() || isBusy) return@IconButton
                                        isBusy = true
                                        scope.launch {
                                            val res = FirebaseSocialManager.sendFriendRequest(friendQuery)
                                            isBusy = false
                                            res.onSuccess { msg ->
                                                friendQuery = ""
                                                snackbarHostState.showSnackbar(msg)
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "No se encontró")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Enviar solicitud",
                                        tint = colors.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Lista de amigos
                item {
                    Text(
                        text = "Mis amigos (${socialState.friends.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                if (socialState.friends.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface
                        ) {
                            Text(
                                text = "Comparte tu código o agrega el de un amigo arriba.",
                                fontSize = 12.5.sp,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(socialState.friends, key = { it.uid }) { friend ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(friend.displayName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                Text(friend.friendCode, fontSize = 11.5.sp, color = colors.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Widgets compartidos activos
                if (socialState.sharedWidgets.isNotEmpty()) {
                    item {
                        Text(
                            text = "Compartidos activos",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    items(socialState.sharedWidgets, key = { it.sharedId }) { doc ->
                        val type = WidgetType.entries.find { it.id == doc.widgetType }
                        val membersLabel = doc.memberNames.values.joinToString(" · ")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = doc.title.ifBlank { type?.title ?: "Widget" },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = membersLabel,
                                        fontSize = 11.5.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { pinSharedDocToHome(doc) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.AddToHomeScreen,
                                            contentDescription = "Añadir al inicio",
                                            tint = colors.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            "Poner",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Historial de notas del pizarrón organizadas por amigo
                if (notesByFriend.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.StickyNote2,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Historial de notas por amigo",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    notesByFriend.forEach { (friendName, notePairs) ->
                        item(key = "notes_$friendName") {
                            val sortedNotes = notePairs.sortedByDescending { it.second.createdAtMs }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = friendName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "${sortedNotes.size} ${if (sortedNotes.size == 1) "nota" else "notas"}",
                                            fontSize = 11.5.sp,
                                            color = colors.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    sortedNotes.take(10).forEach { (boardTitle, noteItem) ->
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            color = colors.surfaceVariant.copy(alpha = 0.55f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = noteItem.text,
                                                    fontSize = 13.sp,
                                                    color = colors.onSurface
                                                )
                                                val dateStr = if (noteItem.createdAtMs > 0L) {
                                                    SimpleDateFormat("d MMM · HH:mm", Locale("es", "MX"))
                                                        .format(Date(noteItem.createdAtMs))
                                                } else ""
                                                Text(
                                                    text = if (dateStr.isNotBlank()) "$boardTitle · $dateStr" else boardTitle,
                                                    fontSize = 10.5.sp,
                                                    color = colors.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(10.dp)) }
            }
        }
    }
}
