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
import androidx.compose.runtime.compositionLocalOf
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
import com.panorama.widgets.data.GroupGoalConfig
import com.panorama.widgets.data.GroupListConfig
import com.panorama.widgets.data.GroupListMode
import com.panorama.widgets.data.GroupMoodConfig
import com.panorama.widgets.data.GroupMoodMemberEntry
import com.panorama.widgets.data.GroupNoteConfig
import com.panorama.widgets.data.GroupPingConfig
import com.panorama.widgets.data.GroupQuestionConfig
import com.panorama.widgets.data.HabitConfig
import com.panorama.widgets.data.MemoryGalleryConfig
import com.panorama.widgets.data.MoodQuoteConfig
import com.panorama.widgets.data.PingEffectType
import com.panorama.widgets.data.PomodoroConfig
import com.panorama.widgets.data.SleepConfig
import com.panorama.widgets.data.TodoConfig
import com.panorama.widgets.data.WaterConfig
import com.panorama.widgets.data.WidgetPalette
import com.panorama.widgets.data.WidgetShape
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.social.FirebaseSocialManager
import com.panorama.widgets.widget.WidgetBitmapHelper
import java.io.File

/**
 * Colores efectivos para previsualizar widgets en el Catálogo según el tema y color de la app.
 */
data class CatalogPreviewPalette(
    val surfaceColor: Color,
    val surfaceVariantColor: Color,
    val accentColor: Color,
    val onSurfaceColor: Color,
    val mutedColor: Color,
    val onAccentColor: Color
)

val LocalCatalogPreviewPalette = compositionLocalOf<CatalogPreviewPalette?> { null }

@Composable
private fun WidgetStyleConfig.resolvedPreviewPalette(): CatalogPreviewPalette {
    LocalCatalogPreviewPalette.current?.let { return it }
    val p = palette
    return CatalogPreviewPalette(
        surfaceColor = p.surfaceColor,
        surfaceVariantColor = p.surfaceVariantColor,
        accentColor = p.accentColor,
        onSurfaceColor = p.onSurfaceColor,
        mutedColor = p.mutedColor,
        onAccentColor = p.onAccentColor
    )
}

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
    val catalogOverride = LocalCatalogPreviewPalette.current
    val basePalette = style.palette
    val resolvedSurface = catalogOverride?.surfaceColor ?: basePalette.surfaceColor
    val resolvedOnSurface = catalogOverride?.onSurfaceColor ?: basePalette.onSurfaceColor
    val resolvedAccent = catalogOverride?.accentColor ?: basePalette.accentColor
    val resolvedMuted = catalogOverride?.mutedColor ?: basePalette.mutedColor

    val cornerRadius = style.shape.cornerDp.dp
    val isBento = (catalogOverride == null && basePalette == WidgetPalette.OLED_BENTO) || style.shape == WidgetShape.BENTO_CRISP
    val borderWidth = if (style.shape == WidgetShape.BENTO_CRISP) 2.5.dp else if (isBento) 2.dp else 1.dp
    val borderColor = if (style.shape == WidgetShape.BENTO_CRISP) resolvedOnSurface.copy(alpha = 0.75f)
    else if (catalogOverride == null && basePalette == WidgetPalette.OLED_BENTO) resolvedAccent.copy(alpha = 0.5f)
    else resolvedOnSurface.copy(alpha = 0.10f)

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
    val textColor = if (catalogOverride != null && !style.hasCustomImage) resolvedOnSurface else style.effectiveTextColor()
    val mutedColor = if (catalogOverride != null && !style.hasCustomImage) resolvedMuted else style.effectiveMutedColor()
    val accentColor = if (catalogOverride != null && !style.hasCustomImage) resolvedAccent else style.effectiveAccentColor()
    val solidBg = if (style.hasCustomImage && style.useFadeOverlay) style.resolvedFadeColor() else resolvedSurface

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
        WidgetType.GROUP_MOOD -> GroupMoodPreview(state.groupMood, compactPreview)
        WidgetType.GROUP_NOTE -> GroupNotePreview(state.groupNote, compactPreview)
        WidgetType.GROUP_LIST -> GroupListPreview(state.groupList, compactPreview)
        WidgetType.GROUP_GOAL -> GroupGoalPreview(state.groupGoal, compactPreview)
        WidgetType.SLEEP -> SleepPreview(state.sleep, compactPreview)
        WidgetType.MEMORY_GALLERY -> MemoryGalleryPreview(state.memoryGallery, compactPreview)
        WidgetType.GROUP_PING -> GroupPingPreview(state.groupPing, compactPreview)
        WidgetType.GROUP_QUESTION -> GroupQuestionPreview(state.groupQuestion, compactPreview)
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
                                        else style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f)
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
                    .background(if (config.isTodayDone) style.resolvedPreviewPalette().surfaceVariantColor else accentColor)
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (config.isTodayDone) "Completado ✓" else "Marcar hoy",
                    color = if (config.isTodayDone) style.resolvedPreviewPalette().onSurfaceColor else style.resolvedPreviewPalette().onAccentColor,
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
                        .background(style.resolvedPreviewPalette().surfaceVariantColor)
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(config.minusLabel(), color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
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
                        .background(style.resolvedPreviewPalette().surfaceVariantColor)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("↺", color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.82f))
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
                            color = style.resolvedPreviewPalette().onSurfaceColor,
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
                            .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("↻", color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = (if (ev.done) "✓ " else "") + ev.title,
                                color = style.resolvedPreviewPalette().onSurfaceColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textDecoration = if (ev.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (ev.place.isNotBlank()) {
                                Text(
                                    text = ev.place,
                                    color = style.resolvedPreviewPalette().mutedColor,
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
    val btDevice = if (config.showBluetooth) metrics.bluetoothDevices.firstOrNull() else null
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (metrics.isCharging) "Batería ⚡" else "Batería", color = mutedColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${metrics.batteryPercent}%", color = textColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Spacer(modifier = Modifier.height(4.dp))
                ProgressPill(fraction = metrics.batteryPercent / 100f, style = style, accentColor = accentColor)
            }
            if (config.showBluetooth) {
                Column(modifier = Modifier.weight(1f)) {
                    val btName = btDevice?.name?.let { "🎧 $it" } ?: "🎧 Audífonos"
                    val btVal = when {
                        btDevice == null -> "--%"
                        btDevice.batteryPercent >= 0 -> "${btDevice.batteryPercent}%"
                        else -> "On"
                    }
                    val btFrac = if (btDevice != null && btDevice.batteryPercent >= 0) btDevice.batteryPercent / 100f else 0.15f
                    Text(btName, color = mutedColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(btVal, color = accentColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Spacer(modifier = Modifier.height(4.dp))
                    ProgressPill(fraction = btFrac, style = style, accentColor = accentColor)
                }
            }
            if (config.showStorage) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Espacio", color = mutedColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${metrics.freeStorageGb} GB", color = textColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Spacer(modifier = Modifier.height(4.dp))
                    val freeFrac = if (metrics.totalStorageGb > 0) (metrics.freeStorageGb.toFloat() / metrics.totalStorageGb.toFloat()).coerceIn(0.05f, 1f) else 0.65f
                    ProgressPill(fraction = freeFrac, style = style, accentColor = accentColor)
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
                                else style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f)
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
private fun GroupMoodPreview(config: GroupMoodConfig, compactPreview: Boolean) {
    val style = config.style
    val shown = if (config.entries.isNotEmpty()) {
        config.entries.take(3)
    } else {
        listOf(
            GroupMoodMemberEntry("local", "Tú", config.myMoodId, config.myStatusText),
            GroupMoodMemberEntry("demo1", "Sofía", "cute_05", "Tomando café"),
            GroupMoodMemberEntry("demo2", "Mateo", "cute_12", "Estudiando")
        )
    }
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.title.ifBlank { "Ánimo del grupo" },
                    color = textColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${shown.size} amigos",
                    color = accentColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            shown.forEach { entry ->
                val moodItem = CuteMoodCatalog.resolve(entry.moodId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(moodItem.drawableRes),
                        contentDescription = moodItem.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(22.dp).clip(CircleShape)
                    )
                    Text(
                        text = entry.name.substringBefore(" "),
                        color = style.resolvedPreviewPalette().onSurfaceColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.statusText.ifBlank { moodItem.label },
                        color = mutedColor,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupNotePreview(config: GroupNoteConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.title.ifBlank { "Pizarrón" },
                    color = mutedColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = config.authorName.ifBlank { "Tú" }.substringBefore(" "),
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                    .padding(8.dp)
            ) {
                Text(
                    text = config.currentText.ifBlank { "Escribe una nota..." },
                    color = textColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (config.history.isNotEmpty()) "${config.history.size} notas por amigo" else "Pizarrón grupal",
                color = mutedColor,
                fontSize = 9.5.sp
            )
        }
    }
}

@Composable
private fun GroupListPreview(config: GroupListConfig, compactPreview: Boolean) {
    val style = config.style
    val icon = if (config.mode == GroupListMode.SHOPPING) "🛒 " else "👥 "
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$icon${config.title}",
                    color = textColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${config.doneCount}/${config.items.size}",
                    color = accentColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            config.items.take(3).forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (item.done) accentColor else style.resolvedPreviewPalette().surfaceColor)
                    )
                    Text(
                        text = item.text,
                        color = style.resolvedPreviewPalette().onSurfaceColor,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.addedByName.isNotBlank()) {
                        Text(
                            text = item.addedByName.substringBefore(" "),
                            color = mutedColor,
                            fontSize = 9.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupGoalPreview(config: GroupGoalConfig, compactPreview: Boolean) {
    val style = config.style
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${config.emoji} ${config.title}",
                    color = mutedColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${config.percent}%",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Column {
                Text(
                    text = "${config.totalProgress} / ${config.targetValue} ${config.unit}",
                    color = textColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                ProgressPill(fraction = config.progressFraction, style = style, accentColor = accentColor)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f))
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("-${config.stepAmount}", color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+${config.stepAmount}", color = style.resolvedPreviewPalette().onAccentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SleepPreview(config: SleepConfig, compactPreview: Boolean) {
    val style = config.style
    val uid = FirebaseSocialManager.currentUid() ?: "local"
    val latest = config.latestFor(uid)
    val goalMin = (config.goalHours * 60f).coerceAtLeast(240f)
    val progress = ((latest?.netSleepMinutes ?: 440) / goalMin).coerceIn(0f, 1f)
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🌙 ${config.title}", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                if (latest?.isLateNight == true) {
                    Text("Desvelo", color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column {
                Text(
                    text = when {
                        config.isSleepingNow -> "Durmiendo..."
                        latest != null -> latest.formattedDuration()
                        else -> "7h 20m"
                    },
                    color = textColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = latest?.formattedWindow() ?: "23:40 → 07:35 · 1 pausa",
                    color = mutedColor,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                ProgressPill(fraction = progress, style = style, accentColor = accentColor)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (config.isSleepingNow) "☀️ Despertar" else "🌙 Dormir", color = style.resolvedPreviewPalette().onAccentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MemoryGalleryPreview(config: MemoryGalleryConfig, compactPreview: Boolean) {
    val style = config.style
    val photo = config.activePhoto
    val bmp = remember(photo?.id, photo?.localImagePath, photo?.imageBase64) {
        if (photo != null) WidgetBitmapHelper.decodePolaroidBitmap(photo.localImagePath, photo.imageBase64)?.asImageBitmap()
        else null
    }
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { _, _, _ ->
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFFFCF7),
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text("📷 Polaroid", color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = photo?.caption?.ifBlank { config.title } ?: "Tus recuerdos",
                    color = Color(0xFF2B211E),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = photo?.dateLabel?.ifBlank { "Hoy" } ?: "08 Dic 2026",
                    color = Color(0xFF7D6B63),
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun GroupPingPreview(config: GroupPingConfig, compactPreview: Boolean) {
    val style = config.style
    val eff = PingEffectType.fromId(config.selectedEffectId)
    val myUid = FirebaseSocialManager.currentUid().orEmpty()
    val members = config.memberNames.entries.filter { it.key != myUid }.map { it.value }.ifEmpty { listOf("Ana", "Luis", "Sofi") }
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                members.take(3).forEach { name ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.9f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text((name.firstOrNull() ?: 'A').uppercase(), color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(name.substringBefore(" "), color = mutedColor, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
            Box(
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(accentColor).padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text("${eff.emoji} ${eff.label}", color = style.resolvedPreviewPalette().onAccentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GroupQuestionPreview(config: GroupQuestionConfig, compactPreview: Boolean) {
    val style = config.style
    val today = config.todayQuestion()
    WidgetStyledPreviewBox(style = style, compactPreview = compactPreview) { textColor, mutedColor, accentColor ->
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "💬 ${today.question}",
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (today.answers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f)).padding(8.dp)
                ) {
                    Text("Ana: Espresso ☕ · Luis: Todo chill", color = mutedColor, fontSize = 10.5.sp, maxLines = 1)
                }
            } else {
                today.answers.take(2).forEach { ans ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.85f)).padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${ans.name.substringBefore(" ")}:", color = accentColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Text(ans.answer, color = style.resolvedPreviewPalette().onSurfaceColor, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            .background(style.resolvedPreviewPalette().surfaceVariantColor.copy(alpha = 0.8f))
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
