package com.panorama.widgets.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AppSettings

object PanoramaColors {
    val LavenderBgTop = Color(0xFFFAF6FF)
    val LavenderBgMid = Color(0xFFF1E6FF)
    val LavenderBgBottom = Color(0xFFE7D5FF)
    val CardSurface = Color(0xFFFFFCFF)
    val CardContainer = Color(0xFFEDE0FF)
    val DeepPlum = Color(0xFF2B174D)
    val MutedPlum = Color(0xFF6B538E)
    val PrimaryViolet = Color(0xFF7743DB)
    val SoftOutline = Color(0xFFD6BFFF)
}

private val PanoramaTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp)
)

@Composable
fun PanoramaTheme(
    appSettings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val mode = appSettings.themeMode
    val accent = appSettings.accentPreset
    val colorScheme = if (mode.isDark) {
        darkColorScheme(
            primary = accent.primaryDark,
            onPrimary = Color(0xFF140D20),
            primaryContainer = accent.containerDark,
            onPrimaryContainer = mode.onBackground,
            background = mode.background,
            onBackground = mode.onBackground,
            surface = mode.surface,
            onSurface = mode.onBackground,
            surfaceVariant = mode.surfaceVariant,
            onSurfaceVariant = mode.onSurfaceVariant,
            outline = mode.onSurfaceVariant.copy(alpha = 0.35f)
        )
    } else {
        lightColorScheme(
            primary = accent.primaryLight,
            onPrimary = Color.White,
            primaryContainer = accent.containerLight,
            onPrimaryContainer = mode.onBackground,
            background = mode.background,
            onBackground = mode.onBackground,
            surface = mode.surface,
            onSurface = mode.onBackground,
            surfaceVariant = mode.surfaceVariant,
            onSurfaceVariant = mode.onSurfaceVariant,
            outline = mode.onSurfaceVariant.copy(alpha = 0.35f)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PanoramaTypography,
        content = content
    )
}
