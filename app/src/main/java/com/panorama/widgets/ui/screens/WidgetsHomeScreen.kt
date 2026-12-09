package com.panorama.widgets.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.ui.components.WidgetPreviewByType

@Composable
fun WidgetsHomeScreen(
    allState: AllWidgetsState,
    onOpenConfig: (WidgetType) -> Unit,
    onOpenSettings: () -> Unit
) {
    val widgetTypes = WidgetType.entries
    val colors = MaterialTheme.colorScheme

    fun styleFor(type: WidgetType): WidgetStyleConfig = when (type) {
        WidgetType.COUNTDOWN -> allState.countdown.style
        WidgetType.HABIT -> allState.habit.style
        WidgetType.WATER -> allState.water.style
        WidgetType.POMODORO -> allState.pomodoro.style
        WidgetType.TODO -> allState.todo.style
        WidgetType.DAY_SUMMARY -> allState.daySummary.style
        WidgetType.DEVICE_STATUS -> allState.deviceStatus.style
        WidgetType.MOOD_QUOTE -> allState.moodQuote.style
        WidgetType.GROUP_MOOD -> allState.groupMood.style
        WidgetType.GROUP_NOTE -> allState.groupNote.style
        WidgetType.GROUP_LIST -> allState.groupList.style
        WidgetType.GROUP_GOAL -> allState.groupGoal.style
        WidgetType.SLEEP -> allState.sleep.style
        WidgetType.MEMORY_GALLERY -> allState.memoryGallery.style
        WidgetType.GROUP_PING -> allState.groupPing.style
        WidgetType.GROUP_QUESTION -> allState.groupQuestion.style
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PANorama",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                    Text(
                        text = "Widgets:",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = colors.surfaceVariant
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes de la app",
                            tint = colors.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "Toca un widget para personalizar foto, desvanecido, letras, forma y tamaño.",
                fontSize = 12.5.sp,
                color = colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = widgetTypes,
                    key = { it.id },
                    span = { type ->
                        val size = styleFor(type).sizePreset
                        GridItemSpan(if (size == WidgetSizePreset.COMPACT_2X2) 1 else 2)
                    }
                ) { type ->
                    val style = styleFor(type)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onOpenConfig(type) },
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
                                type = type,
                                state = allState,
                                compactPreview = true
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = type.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val bgLabel = if (style.hasCustomImage) "Foto" else style.palette.label
                                    Text(
                                        text = "$bgLabel · ${style.shape.label} · ${style.sizePreset.label}",
                                        fontSize = 11.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.primaryContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Configurar ${type.title}",
                                        tint = colors.primary,
                                        modifier = Modifier.padding(7.dp)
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
