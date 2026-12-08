package com.panorama.widgets.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SakuraMark(
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val c = center
        val r = size.minDimension * 0.27f
        val petalColor = lerp(accentColor, if (isDark) Color.White else accentColor, if (isDark) 0.22f else 0f)
        for (i in 0 until 5) {
            val angle = (i * 72f - 90f) * (PI / 180f)
            drawCircle(
                color = petalColor,
                radius = r,
                center = Offset(
                    c.x + cos(angle).toFloat() * r * 0.92f,
                    c.y + sin(angle).toFloat() * r * 0.92f
                )
            )
        }
        drawCircle(
            color = lerp(accentColor, Color.White, 0.78f),
            radius = r * 0.45f,
            center = c
        )
    }
}

@Composable
fun PanOramaWordmark(
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    baseColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = baseColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                )
            ) {
                append("Pan")
            }
            withStyle(
                SpanStyle(
                    color = primaryColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp
                )
            ) {
                append("O")
            }
            withStyle(
                SpanStyle(
                    color = baseColor.copy(alpha = 0.78f),
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 0.4.sp
                )
            ) {
                append("rama")
            }
        },
        fontSize = fontSize,
        modifier = modifier
    )
}
