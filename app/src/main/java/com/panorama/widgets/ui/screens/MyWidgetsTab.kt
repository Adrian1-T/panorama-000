package com.panorama.widgets.ui.screens

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.ui.components.WidgetPreviewByType
import com.panorama.widgets.widget.PinWidgetCallbackReceiver
import com.panorama.widgets.widget.receiverClassForWidgetType

data class ActiveWidgetInstance(
    val appWidgetId: Int,
    val type: WidgetType,
    val duplicateIndex: Int,
    val duplicateTotal: Int
)

private fun sharedIdForType(state: AllWidgetsState, type: WidgetType): String = when (type) {
    WidgetType.SLEEP -> state.sleep.sharedId
    WidgetType.MEMORY_GALLERY -> state.memoryGallery.sharedId
    WidgetType.GROUP_MOOD -> state.groupMood.sharedId
    WidgetType.GROUP_NOTE -> state.groupNote.sharedId
    WidgetType.GROUP_LIST -> state.groupList.sharedId
    WidgetType.GROUP_GOAL -> state.groupGoal.sharedId
    WidgetType.GROUP_PING -> state.groupPing.sharedId
    WidgetType.GROUP_QUESTION -> state.groupQuestion.sharedId
    else -> ""
}

private fun styleForType(state: AllWidgetsState, type: WidgetType): WidgetStyleConfig = when (type) {
    WidgetType.COUNTDOWN -> state.countdown.style
    WidgetType.HABIT -> state.habit.style
    WidgetType.WATER -> state.water.style
    WidgetType.POMODORO -> state.pomodoro.style
    WidgetType.TODO -> state.todo.style
    WidgetType.DAY_SUMMARY -> state.daySummary.style
    WidgetType.DEVICE_STATUS -> state.deviceStatus.style
    WidgetType.MOOD_QUOTE -> state.moodQuote.style
    WidgetType.SLEEP -> state.sleep.style
    WidgetType.MEMORY_GALLERY -> state.memoryGallery.style
    WidgetType.GROUP_MOOD -> state.groupMood.style
    WidgetType.GROUP_NOTE -> state.groupNote.style
    WidgetType.GROUP_LIST -> state.groupList.style
    WidgetType.GROUP_GOAL -> state.groupGoal.style
    WidgetType.GROUP_PING -> state.groupPing.style
    WidgetType.GROUP_QUESTION -> state.groupQuestion.style
}

private fun instancePrimaryLabel(instance: ActiveWidgetInstance, state: AllWidgetsState): String {
    val customTitle = when (instance.type) {
        WidgetType.COUNTDOWN -> state.countdown.title.takeIf { it.isNotBlank() }
        WidgetType.HABIT -> state.habit.title.takeIf { it.isNotBlank() }
        WidgetType.TODO -> state.todo.title.takeIf { it.isNotBlank() }
        WidgetType.SLEEP -> state.sleep.title.takeIf { it.isNotBlank() }
        WidgetType.MEMORY_GALLERY -> state.memoryGallery.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_MOOD -> state.groupMood.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_NOTE -> state.groupNote.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_LIST -> state.groupList.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_GOAL -> state.groupGoal.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_PING -> state.groupPing.title.takeIf { it.isNotBlank() }
        WidgetType.GROUP_QUESTION -> state.groupQuestion.title.takeIf { it.isNotBlank() }
        else -> null
    }
    return customTitle ?: instance.type.title
}

@Composable
fun MyWidgetsTab(
    repository: WidgetsRepository,
    fallbackState: AllWidgetsState,
    onOpenHistory: (WidgetType, Int) -> Unit,
    onOpenConfig: (WidgetType, Int) -> Unit,
    onGoToCatalog: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = MaterialTheme.colorScheme

    fun readActiveInstances(): List<ActiveWidgetInstance> {
        val manager = AppWidgetManager.getInstance(context)
        return WidgetType.entries.flatMap { type ->
            val ids = manager.getAppWidgetIds(ComponentName(context, receiverClassForWidgetType(type)))
            ids.mapIndexed { idx, widgetId ->
                ActiveWidgetInstance(
                    appWidgetId = widgetId,
                    type = type,
                    duplicateIndex = idx + 1,
                    duplicateTotal = ids.size
                )
            }
        }
    }

    var activeInstances by remember { mutableStateOf(readActiveInstances()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                activeInstances = readActiveInstances()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val placedIds = remember(activeInstances) { activeInstances.map { it.appWidgetId } }
    val placedStates by remember(placedIds) {
        repository.allPlacedStatesFlow(placedIds)
    }.collectAsStateWithLifecycle(initialValue = emptyMap())

    if (activeInstances.isEmpty()) {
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
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Text(
                        text = "Sin widgets en pantalla",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Elige uno en Catálogo y añádelo a tu inicio.",
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onGoToCatalog,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Text("Ir al catálogo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize(),
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = activeInstances,
                key = { it.appWidgetId },
                span = { instance ->
                    val instanceState = placedStates[instance.appWidgetId] ?: fallbackState
                    val size = styleForType(instanceState, instance.type).sizePreset
                    GridItemSpan(if (size == WidgetSizePreset.COMPACT_2X2) 1 else 2)
                }
            ) { instance ->
                val instanceState = placedStates[instance.appWidgetId] ?: fallbackState
                val primaryTitle = instancePrimaryLabel(instance, instanceState)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onOpenHistory(instance.type, instance.appWidgetId) },
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surface,
                    shadowElevation = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WidgetPreviewByType(
                            type = instance.type,
                            state = instanceState,
                            compactPreview = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = primaryTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (sharedIdForType(instanceState, instance.type).isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = "Compartido",
                                        tint = colors.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (instance.duplicateTotal > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.primaryContainer
                                    ) {
                                        Text(
                                            text = "#${instance.duplicateIndex}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            val manager = AppWidgetManager.getInstance(context)
                                            if (manager.isRequestPinAppWidgetSupported) {
                                                val provider = ComponentName(context, receiverClassForWidgetType(instance.type))
                                                val callbackIntent = Intent(context, PinWidgetCallbackReceiver::class.java).apply {
                                                    putExtra(PinWidgetCallbackReceiver.EXTRA_WIDGET_TYPE, instance.type.id)
                                                    putExtra(PinWidgetCallbackReceiver.EXTRA_SOURCE_WIDGET_ID, instance.appWidgetId)
                                                }
                                                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                                                val successCallback = PendingIntent.getBroadcast(
                                                    context,
                                                    2000 + instance.appWidgetId,
                                                    callbackIntent,
                                                    flags
                                                )
                                                manager.requestPinAppWidget(provider, null, successCallback)
                                            }
                                        },
                                    shape = RoundedCornerShape(9.dp),
                                    color = colors.surfaceVariant
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Duplicar",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(6.dp).size(16.dp)
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onOpenConfig(instance.type, instance.appWidgetId) },
                                    shape = RoundedCornerShape(9.dp),
                                    color = colors.primaryContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Editar",
                                        tint = colors.primary,
                                        modifier = Modifier.padding(6.dp).size(16.dp)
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
