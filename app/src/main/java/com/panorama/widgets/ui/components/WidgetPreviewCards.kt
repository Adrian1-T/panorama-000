package com.panorama.widgets.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.CountdownConfig
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.DaySummaryConfig
import com.panorama.widgets.data.DeviceMetricsHelper
import com.panorama.widgets.data.DeviceStatusConfig
import com.panorama.widgets.data.HabitConfig
import com.panorama.widgets.data.MoodQuoteConfig
import com.panorama.widgets.data.PomodoroConfig
import com.panorama.widgets.data.TodoConfig
import com.panorama.widgets.data.WaterConfig
import com.panorama.widgets.data.WidgetPalette
import com.panorama.widgets.data.WidgetShape
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import java.io.File

/**
 * Contenedor compartido de vista previa:
 * - Formas bien diferenciadas (Bento 6dp con borde, Suave 18dp, Esponjoso 34dp, Cápsula 48dp).
 * - Tamaños bien diferenciados (2x2 cuadrado, 4x1 barra delgada, 4x2 tarjeta amplia).
 * - Imagen posicionada en el lateral derecho (horizontal) o parte inferior (2x2) con desvanecido corto.
 */
@Composable
fun WidgetStyledPreviewBox(
    style: WidgetStyleConfig,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false,
    content: @Composable (textColor: Color, mutedColor: Color, accentColor: Color) -> Unit
) {
    val palette = style.palette
    val cornerRadius = style.shape.cornerDp.dp
    val isBento = palette == WidgetPalette.OLED_BENTO || style.shape == WidgetShape.BENTO_CRISP
    val borderWidth = if (style.shape == WidgetShape.BENTO_CRISP) 2.5.dp else if (isBento) 2.dp else 1.dp
    val borderColor = if (style.shape == WidgetShape.BENTO_CRISP) palette.onSurfaceColor.copy(alpha = 0.75f)
    else if (palette == WidgetPalette.OLED_BENTO) palette.accentColor.copy(alpha = 0.5f)
    else palette.onSurfaceColor.copy(alpha = 0.10f)

    val sizeMod = when {
        compactPreview && style.sizePreset == WidgetSizePreset.COMPACT_2X2 ->
            modifier.size(width = 148.dp, height = 148.dp)
        compactPreview && style.sizePreset == WidgetSizePreset.WIDE_4X1 ->
            modifier.fillMaxWidth().height(80.dp)
        compactPreview ->
            modifier.fillMaxWidth().height(164.dp)
        style.sizePreset == WidgetSizePreset.COMPACT_2X2 ->
            modifier.size(width = 160.dp, height = 160.dp)
        style.sizePreset == WidgetSizePreset.WIDE_4X1 ->
            modifier.fillMaxWidth().height(86.dp)
        else ->
            modifier.fillMaxWidth().height(192.dp)
    }

    val imageBitmap = remember(style.backgroundImagePath) {
        style.backgroundImagePath?.let { path ->
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(path)?.asImageBitmap() else null
        }
    }

    val isHorizontalFade = style.sizePreset != WidgetSizePreset.COMPACT_2X2
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val solidBg = if (style.hasCustomImage && style.useFadeOverlay) style.resolvedFadeColor() else palette.surfaceColor

    Surface(
        modifier = sizeMod.border(borderWidth, borderColor, RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        color = solidBg,
        shadowElevation = if (isBento) 3.dp else 8.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (imageBitmap != null) {
                if (style.useFadeOverlay) {
                    if (isHorizontalFade) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.70f)
                                .align(Alignment.CenterEnd)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to solidBg,
                                        0.34f to solidBg,
                                        0.48f to solidBg.copy(alpha = 0.84f),
                                        0.62f to solidBg.copy(alpha = 0.42f),
                                        0.78f to Color.Transparent
                                    )
                                )
                        )
                    } else {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.70f)
                                .align(Alignment.BottomCenter)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to solidBg,
                                        0.34f to solidBg,
                                        0.48f to solidBg.copy(alpha = 0.84f),
                                        0.62f to solidBg.copy(alpha = 0.42f),
                                        0.78f to Color.Transparent
                                    )
                                )
                        )
                    }
                } else {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (style.shape == WidgetShape.CAPSULE) 20.dp else 14.dp, vertical = 12.dp)
            ) {
                content(textColor, mutedColor, accentColor)
            }
        }
    }
}

@Composable
fun WidgetPreviewByType(
    type: WidgetType,
    state: AllWidgetsState,
    compactPreview: Boolean = false
) {
    when (type) {
        WidgetType.COUNTDOWN -> CountdownPreview(state.countdown, compactPreview)
        WidgetType.HABIT -> HabitPreview(state.habit, compactPreview)
        WidgetType.WATER -> WaterPreview(state.water, compactPreview)
        WidgetType.POMODORO -> PomodoroPreview(state.pomodoro, compactPreview)
        WidgetType.TODO -> TodoPreview(state.todo, compactPreview)
        WidgetType.DAY_SUMMARY -> DaySummaryPreview(state.daySummary, compactPreview)
        WidgetType.DEVICE_STATUS -> DeviceStatusPreview(state.deviceStatus, compactPreview)
        WidgetType.MOOD_QUOTE -> MoodQuotePreview(state.moodQuote, compactPreview)
    }
}

@Composable
private fun CountdownPreview(config: CountdownConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        val hasLateralPhoto = style.hasCustomImage && style.useFadeOverlay && style.sizePreset != WidgetSizePreset.COMPACT_2X2
        if (hasLateralPhoto) {
            // Todo el texto importante agrupado a la izquierda para dejar libre la imagen a la derecha
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.54f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${config.emoji} ${config.title.ifBlank { "Mi evento" }}",
                    color = textColor,
                    fontSize = if (style.sizePreset == WidgetSizePreset.WIDE_4X1) 13.sp else 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = config.formattedDays(),
                    color = accentColor,
                    fontSize = if (style.sizePreset == WidgetSizePreset.WIDE_4X1) 24.sp else 34.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = config.formattedDate(),
                    color = mutedColor,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        } else if (style.sizePreset == WidgetSizePreset.WIDE_4X1) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = config.emoji, fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = config.title.ifBlank { "Mi evento" },
                            color = textColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(text = config.formattedDate(), color = mutedColor, fontSize = 11.sp)
                    }
                }
                Text(
                    text = config.formattedDays(),
                    color = accentColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${config.emoji} ${config.title.ifBlank { "Mi evento" }}",
                    color = mutedColor,
                    fontSize = style.sizePreset.titleTextSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Column {
                    Text(
                        text = config.formattedDays(),
                        color = accentColor,
                        fontSize = style.sizePreset.daysTextSp.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(text = config.formattedDate(), color = mutedColor, fontSize = 11.sp)
                }
                ProgressPill(fraction = config.progressFraction(), style = style, accentColor = accentColor)
            }
        }
    }
}

@Composable
private fun HabitPreview(config: HabitConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, _, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${config.emoji} ${config.title}",
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${config.currentStreak}d",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            val bits = config.historyBooleans()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (colIdx in 0..6) {
                            val done = bits[rowIdx * 7 + colIdx]
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (done) accentColor
                                        else style.palette.surfaceVariantColor.copy(alpha = 0.85f)
                                    )
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (config.isTodayDone) style.palette.surfaceVariantColor else accentColor)
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (config.isTodayDone) "Completado ✓" else "Marcar hoy",
                    color = if (config.isTodayDone) style.palette.onSurfaceColor else style.palette.onAccentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WaterPreview(config: WaterConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Agua", color = mutedColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${config.percent}%", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column {
                Text(config.formattedValue(), color = textColor, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(config.formattedGoal(), color = mutedColor, fontSize = 10.5.sp)
            }
            ProgressPill(fraction = config.progressFraction, style = style, accentColor = accentColor)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.palette.surfaceVariantColor)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(config.minusLabel(), color = style.palette.onSurfaceColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(config.plusLabel(), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PomodoroPreview(config: PomodoroConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Enfoque", color = mutedColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${config.completedSessions}/${config.targetSessions}", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                text = config.formattedTime(),
                color = textColor,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (config.isRunning) "Pausar" else "Iniciar",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.palette.surfaceVariantColor)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("↺", color = style.palette.onSurfaceColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TodoPreview(config: TodoConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, _, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(config.title, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text("${config.doneCount}/${config.items.size}", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                config.items.take(3).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.palette.surfaceVariantColor.copy(alpha = 0.82f))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (item.done) accentColor else Color.Transparent)
                                .border(1.5.dp, accentColor, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.done) Text("✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.text,
                            color = style.palette.onSurfaceColor,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySummaryPreview(config: DaySummaryConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, _ ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(config.weatherEmoji, fontSize = 24.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(config.temperature, color = textColor, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text(config.displayDescription(), color = mutedColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (config.useLiveWeather) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.palette.surfaceVariantColor.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("↻", color = style.palette.onSurfaceColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val visibleEvents = config.events.take(2)
                if (visibleEvents.isEmpty()) {
                    Text(
                        text = "Sin citas agregadas",
                        color = mutedColor,
                        fontSize = 11.sp
                    )
                } else {
                    visibleEvents.forEach { ev ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.palette.surfaceVariantColor.copy(alpha = 0.85f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = (if (ev.done) "✓ " else "") + ev.title,
                                color = style.palette.onSurfaceColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textDecoration = if (ev.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (ev.place.isNotBlank()) {
                                Text(
                                    text = ev.place,
                                    color = style.palette.mutedColor,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusPreview(config: DeviceStatusConfig, compactPreview: Boolean) {
    val context = LocalContext.current
    val metrics = remember { DeviceMetricsHelper.read(context) }
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Batería", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("${metrics.batteryPercent}%", color = textColor, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(4.dp))
                ProgressPill(fraction = metrics.batteryPercent / 100f, style = style, accentColor = accentColor)
            }
            if (config.showStorage) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Espacio", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("${metrics.freeStorageGb} GB", color = textColor, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    ProgressPill(fraction = 0.65f, style = style, accentColor = accentColor)
                }
            }
        }
    }
}

@Composable
private fun MoodQuotePreview(config: MoodQuoteConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, _, accentColor ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "“${config.activeQuote}”",
                color = textColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val selectedId = CuteMoodCatalog.normalizeId(config.selectedMood)
                config.moods.take(5).forEach { rawMood ->
                    val moodItem = CuteMoodCatalog.resolve(rawMood)
                    val selected = moodItem.id == selectedId
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) accentColor
                                else style.palette.surfaceVariantColor.copy(alpha = 0.85f)
                            )
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(moodItem.drawableRes),
                            contentDescription = moodItem.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressPill(fraction: Float, style: WidgetStyleConfig, accentColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(style.palette.surfaceVariantColor.copy(alpha = 0.8f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(accentColor)
        )
    }
}
