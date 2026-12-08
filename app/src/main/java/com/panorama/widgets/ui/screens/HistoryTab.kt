package com.panorama.widgets.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.CuteMoodCatalog
import com.panorama.widgets.data.WaterConfig
import com.panorama.widgets.data.WaterDisplayUnit
import com.panorama.widgets.data.history.DailyHistoryEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class HistoryCategory(val label: String) {
    HABIT("Hábito"),
    WATER("Agua"),
    MOOD("Ánimo")
}

@Composable
fun HistoryTab(
    historyEntries: List<DailyHistoryEntity>,
    firstInstallEpochDay: Long,
    waterConfig: WaterConfig
) {
    val colors = MaterialTheme.colorScheme
    val locale = remember { Locale("es", "MX") }
    val today = remember { LocalDate.now() }
    val firstDate = remember(firstInstallEpochDay) {
        LocalDate.ofEpochDay(firstInstallEpochDay).coerceAtMost(today)
    }
    val minMonth = remember(firstDate) { YearMonth.from(firstDate) }
    val maxMonth = remember(today) { YearMonth.from(today) }

    var selectedCategory by remember { mutableStateOf(HistoryCategory.HABIT) }
    var visibleMonth by remember { mutableStateOf(maxMonth) }
    var selectedDate by remember { mutableStateOf(today) }

    val historyByDay = remember(historyEntries) {
        historyEntries.associateBy { it.dateEpochDay }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Selector minimalista de categoría y mes compacto en línea
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HistoryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primary,
                            selectedLabelColor = colors.onPrimary
                        )
                    )
                }
            }

            // Mes compacto y discreto
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    IconButton(
                        onClick = { if (visibleMonth > minMonth) visibleMonth = visibleMonth.minusMonths(1) },
                        enabled = visibleMonth > minMonth,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Mes anterior",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    val shortMonth = visibleMonth.month.getDisplayName(TextStyle.SHORT, locale)
                        .replace(".", "")
                        .replaceFirstChar { it.titlecase(locale) }
                    Text(
                        text = "$shortMonth ${visibleMonth.year % 100}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    IconButton(
                        onClick = { if (visibleMonth < maxMonth) visibleMonth = visibleMonth.plusMonths(1) },
                        enabled = visibleMonth < maxMonth,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Mes siguiente",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Lienzo visual personalizado según categoría
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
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
                                            when (selectedCategory) {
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
        }

        // Mini estadística discreta del mes / racha según categoría
        val activeMonthDates = remember(visibleMonth, firstDate, today) {
            (1..visibleMonth.lengthOfMonth())
                .map { visibleMonth.atDay(it) }
                .filter { !it.isBefore(firstDate) && !it.isAfter(today) }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (selectedCategory) {
                    HistoryCategory.HABIT -> {
                        val todayDone = historyByDay[today.toEpochDay()]?.habitCompleted == true
                        var cursor = if (todayDone) today else today.minusDays(1)
                        var streak = 0
                        while (!cursor.isBefore(firstDate) &&
                            historyByDay[cursor.toEpochDay()]?.habitCompleted == true
                        ) {
                            streak++
                            cursor = cursor.minusDays(1)
                        }
                        val doneInMonth = activeMonthDates.count {
                            historyByDay[it.toEpochDay()]?.habitCompleted == true
                        }
                        Text(
                            text = "Racha: ${streak}d",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.primary
                        )
                        Text(
                            text = "Este mes: $doneInMonth/${activeMonthDates.size} d",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                    }

                    HistoryCategory.WATER -> {
                        val monthMls = activeMonthDates.map { historyByDay[it.toEpochDay()]?.waterMl ?: 0 }
                        val avgMl = if (monthMls.isEmpty()) 0 else monthMls.sum() / monthMls.size
                        val goalDays = monthMls.count { it >= waterConfig.goalMl }
                        val avgLabel = if (waterConfig.displayUnit == WaterDisplayUnit.GLASSES) {
                            val avgGlasses = avgMl / waterConfig.stepMl.coerceAtLeast(50)
                            if (avgGlasses == 1) "1 vaso" else "$avgGlasses vasos"
                        } else {
                            "$avgMl ml"
                        }
                        Text(
                            text = "Promedio: $avgLabel",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.primary
                        )
                        Text(
                            text = "Meta cumplida: $goalDays d",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                    }

                    HistoryCategory.MOOD -> {
                        val counts = activeMonthDates
                            .mapNotNull { CuteMoodCatalog.resolveOrNull(historyByDay[it.toEpochDay()]?.moodEmoji)?.id }
                            .groupingBy { it }
                            .eachCount()
                        val top = counts.maxByOrNull { it.value }
                        Text(
                            text = "Más frecuente",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant
                        )
                        if (top != null) {
                            val item = CuteMoodCatalog.resolve(top.key)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    painter = painterResource(item.drawableRes),
                                    contentDescription = item.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(20.dp).clip(CircleShape)
                                )
                                Text(
                                    text = "${item.label} (${top.value}d)",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                            }
                        } else {
                            Text(
                                text = "Sin registros",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Tarjeta minimalista del día seleccionado
        val selectedRecord = historyByDay[selectedDate.toEpochDay()]
        val dateLabel = selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
            .replaceFirstChar { it.titlecase(locale) }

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
                    text = dateLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )

                // Fila hábito con mini flor de cerezo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hábito", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val done = selectedRecord?.habitCompleted == true
                        CherryBlossomIcon(
                            filled = done,
                            accentColor = colors.primary,
                            mutedColor = colors.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (done) "Completado" else "Sin marcar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }
                }

                // Fila agua
                val waterMl = selectedRecord?.waterMl ?: 0
                val glasses = waterMl / waterConfig.stepMl.coerceAtLeast(50)
                val waterStr = if (waterConfig.displayUnit == WaterDisplayUnit.GLASSES) {
                    "$glasses vasos ($waterMl ml)"
                } else {
                    "$waterMl ml ($glasses vasos)"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Agua", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    Text(waterStr, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                }

                // Fila ánimo con sticker kawaii real
                val moodItem = CuteMoodCatalog.resolveOrNull(selectedRecord?.moodEmoji)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ánimo", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    if (moodItem != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                painter = painterResource(moodItem.drawableRes),
                                contentDescription = moodItem.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(22.dp).clip(CircleShape)
                            )
                            Text(
                                text = moodItem.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                        }
                    } else {
                        Text("—", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant)
                    }
                }
            }
        }

        val startFormatted = firstDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
        Text(
            text = "Desde el $startFormatted",
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(12.dp))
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
            // Sello de flor de cerezo con el color principal del tema elegido por el usuario
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                CherryBlossomIcon(
                    filled = true,
                    accentColor = accentColor,
                    mutedColor = mutedText,
                    modifier = Modifier.fillMaxSize(0.84f)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(surfaceTint.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayNum.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedText
                )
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
            val leftCtrl = Offset(
                c.x + cosA * (outerR * 0.58f) + perpX * (outerR * 0.44f),
                c.y + sinA * (outerR * 0.58f) + perpY * (outerR * 0.44f)
            )
            val rightCtrl = Offset(
                c.x + cosA * (outerR * 0.58f) - perpX * (outerR * 0.44f),
                c.y + sinA * (outerR * 0.58f) - perpY * (outerR * 0.44f)
            )
            val leftTip = Offset(
                tip.x + perpX * (outerR * 0.16f),
                tip.y + perpY * (outerR * 0.16f)
            )
            val rightTip = Offset(
                tip.x - perpX * (outerR * 0.16f),
                tip.y - perpY * (outerR * 0.16f)
            )

            val path = Path().apply {
                moveTo(c.x, c.y)
                quadraticTo(leftCtrl.x, leftCtrl.y, leftTip.x, leftTip.y)
                lineTo(notch.x, notch.y)
                lineTo(rightTip.x, rightTip.y)
                quadraticTo(rightCtrl.x, rightCtrl.y, c.x, c.y)
                close()
            }
            if (filled) {
                drawPath(path = path, color = petalColor)
            } else {
                drawPath(path = path, color = petalColor, style = Stroke(width = 1.6.dp.toPx()))
            }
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
        waterConfig.displayUnit == WaterDisplayUnit.GLASSES -> {
            val g = waterMl / waterConfig.stepMl.coerceAtLeast(50)
            "${g}v"
        }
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
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) ringColor else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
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
                moveTo(topInset, topY)
                lineTo(w - topInset, topY)
                lineTo(w - botInset, botY)
                lineTo(botInset, botY)
                close()
            }

            // Fondo del vasito
            drawPath(path = glassPath, color = surfaceColor.copy(alpha = 0.7f))

            // Nivel de agua proporcional dentro del vaso
            if (fillFraction > 0f) {
                val waterTopY = botY - (botY - topY) * fillFraction.coerceAtLeast(0.14f)
                clipPath(glassPath) {
                    val waterPath = Path().apply {
                        moveTo(0f, waterTopY)
                        quadraticTo(w * 0.28f, waterTopY - 2.dp.toPx(), w * 0.5f, waterTopY)
                        quadraticTo(w * 0.72f, waterTopY + 2.dp.toPx(), w, waterTopY)
                        lineTo(w, botY)
                        lineTo(0f, botY)
                        close()
                    }
                    drawPath(
                        path = waterPath,
                        color = lerp(waterLight, waterDeep, fillFraction)
                    )
                }
            }

            // Contorno limpio del vasito
            drawPath(
                path = glassPath,
                color = if (fillFraction >= 1f) accentColor else mutedColor.copy(alpha = 0.55f),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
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
            .border(
                width = if (isSelected) 2.5.dp else 0.dp,
                color = if (isSelected) ringColor else Color.Transparent,
                shape = CircleShape
            )
            .padding(if (isSelected) 2.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        if (moodItem != null) {
            Image(
                painter = painterResource(moodItem.drawableRes),
                contentDescription = moodItem.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(emptyBg.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayNum.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }
        }
    }
}

private fun LocalDate.coerceAtMost(other: LocalDate): LocalDate =
    if (this.isAfter(other)) other else this
