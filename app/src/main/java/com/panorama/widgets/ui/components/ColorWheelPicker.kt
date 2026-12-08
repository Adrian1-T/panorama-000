package com.panorama.widgets.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

val PRESET_CUSTOM_COLORS = listOf(
    Color(0xFFFFFFFF), // Blanco
    Color(0xFF111115), // Negro
    Color(0xFF281748), // Morado oscuro
    Color(0xFF7B4DFF), // Morado brillante
    Color(0xFFE7B6F7), // Lila pastel
    Color(0xFFD81B60), // Rosa fuerte
    Color(0xFFFFB3D9), // Rosa pastel
    Color(0xFFFF1744), // Rojo vivo
    Color(0xFF8E001A), // Rojo vino
    Color(0xFFFF5722), // Naranja fuerte
    Color(0xFFFFB74D), // Naranja pastel
    Color(0xFFFFC107), // Amarillo brillante
    Color(0xFFFFF1A8), // Amarillo pastel
    Color(0xFF00C853), // Verde brillante
    Color(0xFF1B5E20), // Verde oscuro
    Color(0xFFB9F6CA), // Menta pastel
    Color(0xFF00B8D4), // Turquesa
    Color(0xFF1A65B0), // Azul fuerte
    Color(0xFFA8D5FF), // Azul pastel
    Color(0xFF0D1B2A)  // Azul noche
)

/**
 * Selector de color completo: paleta de colores predefinidos + rueda de color HSV interactiva.
 */
@Composable
fun ColorWheelWithPresets(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHsv = remember(selectedColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(selectedColor.toArgb(), it) }
    }
    var hue by remember(selectedColor) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(selectedColor) { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.15f)) }
    var value by remember(selectedColor) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.25f)) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PRESET_CUSTOM_COLORS.forEach { preset ->
                val isSelected = preset.toArgb() == selectedColor.toArgb()
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(preset)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) Color(0xFF7743DB) else Color.Gray.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(preset) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HueSaturationWheel(
                hue = hue,
                saturation = sat,
                value = value,
                onPick = { newH, newS ->
                    hue = newH
                    sat = newS
                    onColorSelected(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))))
                },
                modifier = Modifier.size(118.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                    )
                    Text("Brillo", fontSize = 12.sp)
                }
                Slider(
                    value = value,
                    onValueChange = { v ->
                        value = v
                        onColorSelected(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))))
                    },
                    valueRange = 0.08f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF7743DB),
                        activeTrackColor = Color(0xFF7743DB)
                    )
                )
                Spacer(Modifier.height(2.dp))
                Text("Toca o arrastra la rueda", fontSize = 10.5.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
private fun HueSaturationWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onPick: (hue: Float, sat: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val hueColors = remember {
        listOf(
            Color.Red,
            Color.Yellow,
            Color.Green,
            Color.Cyan,
            Color.Blue,
            Color.Magenta,
            Color.Red
        )
    }

    fun updateFromOffset(pos: Offset, sizePx: Float) {
        val radius = sizePx / 2f
        val dx = pos.x - radius
        val dy = pos.y - radius
        val dist = hypot(dx, dy).coerceAtMost(radius)
        val angleRad = atan2(dy, dx)
        val deg = ((angleRad * 180f / PI.toFloat()) + 360f) % 360f
        val sat = (dist / radius).coerceIn(0f, 1f)
        onPick(deg, sat)
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    updateFromOffset(pos, size.width.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateFromOffset(change.position, size.width.toFloat())
                }
            }
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            brush = Brush.sweepGradient(colors = hueColors, center = center),
            radius = radius,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        if (value < 1f) {
            drawCircle(
                color = Color.Black.copy(alpha = (1f - value) * 0.7f),
                radius = radius,
                center = center
            )
        }

        val angleRad = hue * (PI.toFloat() / 180f)
        val markerDist = saturation * radius
        val marker = Offset(
            center.x + cos(angleRad) * markerDist,
            center.y + sin(angleRad) * markerDist
        )
        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = marker,
            style = Stroke(width = 2.5.dp.toPx())
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.6f),
            radius = 9.5.dp.toPx(),
            center = marker,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
