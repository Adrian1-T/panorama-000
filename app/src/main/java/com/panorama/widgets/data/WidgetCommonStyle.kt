package com.panorama.widgets.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

enum class WidgetPalette(
    val id: String,
    val label: String,
    val surfaceColor: Color,
    val surfaceVariantColor: Color,
    val accentColor: Color,
    val onSurfaceColor: Color,
    val mutedColor: Color,
    val onAccentColor: Color
) {
    LAVENDER(
        id = "lavender",
        label = "Cerezo",
        surfaceColor = Color(0xFFF6EEFF),
        surfaceVariantColor = Color(0xFFE7D6FF),
        accentColor = Color(0xFF7B4DFF),
        onSurfaceColor = Color(0xFF281748),
        mutedColor = Color(0xFF6B538F),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    BAKERY(
        id = "bakery",
        label = "Miga",
        surfaceColor = Color(0xFFFFFAF2),
        surfaceVariantColor = Color(0xFFF3E5D4),
        accentColor = Color(0xFFC45D35),
        onSurfaceColor = Color(0xFF362419),
        mutedColor = Color(0xFF7C604E),
        onAccentColor = Color(0xFFFFFAF5)
    ),
    OCEAN(
        id = "ocean",
        label = "Océano",
        surfaceColor = Color(0xFFF2F7FF),
        surfaceVariantColor = Color(0xFFDCE9FF),
        accentColor = Color(0xFF1A65B0),
        onSurfaceColor = Color(0xFF132238),
        mutedColor = Color(0xFF536987),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    SAGE(
        id = "sage",
        label = "Salvia",
        surfaceColor = Color(0xFFF3FBF4),
        surfaceVariantColor = Color(0xFFDCEEE0),
        accentColor = Color(0xFF2A6B3D),
        onSurfaceColor = Color(0xFF15291B),
        mutedColor = Color(0xFF4F6B57),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    OLED_BENTO(
        id = "oled_bento",
        label = "Bento OLED",
        surfaceColor = Color(0xFF0A0A0D),
        surfaceVariantColor = Color(0xFF1D1D24),
        accentColor = Color(0xFFB794F4),
        onSurfaceColor = Color(0xFFF7F5FC),
        mutedColor = Color(0xFFA099B2),
        onAccentColor = Color(0xFF180D2B)
    ),
    SUNSET_ORANGE(
        id = "sunset_orange",
        label = "Naranja",
        surfaceColor = Color(0xFFFFF3E6),
        surfaceVariantColor = Color(0xFFFFDFC2),
        accentColor = Color(0xFFFF5722),
        onSurfaceColor = Color(0xFF3E1806),
        mutedColor = Color(0xFF8C4A2B),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    CRIMSON_RED(
        id = "crimson_red",
        label = "Rojo",
        surfaceColor = Color(0xFFFFEBEE),
        surfaceVariantColor = Color(0xFFFFCDD2),
        accentColor = Color(0xFFD32F2F),
        onSurfaceColor = Color(0xFF420A0A),
        mutedColor = Color(0xFF8E2B2B),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    ROSE_PASTEL(
        id = "rose_pastel",
        label = "Rosa",
        surfaceColor = Color(0xFFFFECF4),
        surfaceVariantColor = Color(0xFFFFD1E6),
        accentColor = Color(0xFFD81B60),
        onSurfaceColor = Color(0xFF4A0A24),
        mutedColor = Color(0xFF8F3F5E),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    GOLD_BRIGHT(
        id = "gold_bright",
        label = "Dorado",
        surfaceColor = Color(0xFFFFF9E2),
        surfaceVariantColor = Color(0xFFFFECB3),
        accentColor = Color(0xFFE69500),
        onSurfaceColor = Color(0xFF3D2800),
        mutedColor = Color(0xFF805D1A),
        onAccentColor = Color(0xFFFFFFFF)
    ),
    MIDNIGHT_DARK(
        id = "midnight_dark",
        label = "Noche",
        surfaceColor = Color(0xFF0D1B2A),
        surfaceVariantColor = Color(0xFF1B2E45),
        accentColor = Color(0xFF38BDF8),
        onSurfaceColor = Color(0xFFF0F7FF),
        mutedColor = Color(0xFF93B0CC),
        onAccentColor = Color(0xFF041D33)
    ),
    DARK_CHERRY(
        id = "dark_cherry",
        label = "Vino",
        surfaceColor = Color(0xFF2B0914),
        surfaceVariantColor = Color(0xFF4A1224),
        accentColor = Color(0xFFFF6B9D),
        onSurfaceColor = Color(0xFFFFEDF3),
        mutedColor = Color(0xFFD69CB0),
        onAccentColor = Color(0xFF2B0914)
    );

    companion object {
        fun fromId(id: String?): WidgetPalette = entries.find { it.id == id } ?: LAVENDER
    }
}

enum class WidgetShape(
    val id: String,
    val label: String,
    val cornerDp: Int
) {
    BENTO_CRISP("bento", "Bento", 6),
    ROUNDED("rounded", "Suave", 18),
    PILL_SOFT("soft", "Esponjoso", 34),
    CAPSULE("capsule", "Cápsula", 48);

    companion object {
        fun fromId(id: String?): WidgetShape = entries.find { it.id == id } ?: PILL_SOFT
    }
}

enum class WidgetSizePreset(
    val id: String,
    val label: String,
    val daysTextSp: Int,
    val titleTextSp: Int
) {
    COMPACT_2X2("2x2", "2×2", 28, 12),
    WIDE_4X1("4x1", "4×1", 24, 13),
    LARGE_4X2("4x2", "4×2", 44, 16);

    companion object {
        fun fromId(id: String?): WidgetSizePreset = entries.find { it.id == id } ?: COMPACT_2X2
    }
}

enum class FadeColorOption(
    val id: String,
    val label: String,
    val color: Color
) {
    AUTO("auto", "Auto", Color.Transparent),
    LILAC_SOFT("lilac", "Lila", Color(0xFFE7B6F7)),
    ROSE_SOFT("rose", "Rosa", Color(0xFFFFC1DE)),
    PEACH_ORANGE("peach", "Durazno", Color(0xFFFFCBA4)),
    ORANGE_BRIGHT("orange", "Naranja", Color(0xFFFF6D3B)),
    RED_BOLD("red", "Rojo", Color(0xFFD92B3A)),
    CREAM("cream", "Crema", Color(0xFFFFF5E8)),
    SKY("sky", "Cielo", Color(0xFFD4E6FF)),
    MINT("mint", "Menta", Color(0xFFD2F2DC)),
    DARK_PLUM("plum", "Morado", Color(0xFF2C1647)),
    OBSIDIAN("obsidian", "Negro", Color(0xFF111015)),
    CUSTOM("custom", "Rueda", Color(0xFFE7B6F7));

    companion object {
        fun fromId(id: String?): FadeColorOption = entries.find { it.id == id } ?: LILAC_SOFT
    }
}

data class WidgetStyleConfig(
    val palette: WidgetPalette = WidgetPalette.LAVENDER,
    val shape: WidgetShape = WidgetShape.PILL_SOFT,
    val sizePreset: WidgetSizePreset = WidgetSizePreset.COMPACT_2X2,
    val backgroundImagePath: String? = null,
    val useFadeOverlay: Boolean = true,
    val fadeColorOption: FadeColorOption = FadeColorOption.LILAC_SOFT,
    val customFadeColorArgb: Long = 0xFFE7B6F7L,
    val autoContrastText: Boolean = true,
    val customTextColorArgb: Long = 0xFF281748L
) {
    val hasCustomImage: Boolean
        get() = !backgroundImagePath.isNullOrBlank()

    fun resolvedFadeColor(): Color = when (fadeColorOption) {
        FadeColorOption.AUTO -> palette.surfaceColor
        FadeColorOption.CUSTOM -> Color(customFadeColorArgb.toInt())
        else -> fadeColorOption.color
    }

    /**
     * Calcula el color de letra ideal:
     * - Si autoContrastText está activo, combina con el fondo (blanco sobre oscuro,
     *   o un tono fuerte del mismo color sobre fondos claros como rosa claro -> rosa fuerte).
     * - Si está desactivado, usa el color elegido por el usuario en la rueda/predefinidos.
     */
    fun effectiveTextColor(): Color {
        if (!autoContrastText) return Color(customTextColorArgb.toInt())

        val refBg = when {
            hasCustomImage && useFadeOverlay -> resolvedFadeColor()
            hasCustomImage && !useFadeOverlay -> Color(0xFF1A1622) // sobre foto directa sin velo
            else -> palette.surfaceColor
        }
        return harmoniousContrastColor(refBg)
    }

    fun effectiveMutedColor(): Color {
        val primary = effectiveTextColor()
        return primary.copy(alpha = 0.72f)
    }

    fun effectiveAccentColor(): Color {
        if (!autoContrastText) return Color(customTextColorArgb.toInt())
        val refBg = when {
            hasCustomImage && useFadeOverlay -> resolvedFadeColor()
            hasCustomImage -> Color(0xFF1A1622)
            else -> palette.surfaceColor
        }
        return if (refBg.luminance() < 0.35f) {
            Color.White
        } else {
            harmoniousAccentColor(refBg, palette.accentColor)
        }
    }
}

fun harmoniousContrastColor(bg: Color): Color {
    val lum = bg.luminance()
    if (lum < 0.36f) return Color(0xFFFAF7FF)

    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(bg.toArgb(), hsv)
    // Si tiene saturación (ej. rosa claro, lila, menta), oscurecer y saturar para un tono fuerte que combine
    return if (hsv[1] > 0.12f) {
        val strongHsv = floatArrayOf(
            hsv[0],
            (hsv[1] * 1.45f).coerceIn(0.45f, 0.92f),
            0.28f
        )
        Color(android.graphics.Color.HSVToColor(strongHsv))
    } else {
        Color(0xFF1B1626)
    }
}

fun harmoniousAccentColor(bg: Color, fallback: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(bg.toArgb(), hsv)
    return if (hsv[1] > 0.12f) {
        val accentHsv = floatArrayOf(
            hsv[0],
            (hsv[1] * 1.6f).coerceIn(0.60f, 0.95f),
            0.44f
        )
        Color(android.graphics.Color.HSVToColor(accentHsv))
    } else {
        fallback
    }
}

enum class AppThemeMode(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color
) {
    SYSTEM("system", "Sistema", false, Color(0xFFF6F2FC), Color(0xFFFFFFFF), Color(0xFFEDE6F8), Color(0xFF2B174D), Color(0xFF6B538E)),
    LAVENDER_LIGHT("lavender_light", "Lavanda", false, Color(0xFFF6F2FC), Color(0xFFFFFFFF), Color(0xFFEDE6F8), Color(0xFF2B174D), Color(0xFF6B538E)),
    WARM_CREAM("warm_cream", "Crema", false, Color(0xFFFBF5EC), Color(0xFFFFFCF7), Color(0xFFF2E6D6), Color(0xFF362419), Color(0xFF7C604E)),
    SAKURA_LIGHT("sakura_light", "Sakura", false, Color(0xFFFFF2F7), Color(0xFFFFFFFF), Color(0xFFFFE1EE), Color(0xFF421024), Color(0xFF8C4865)),
    DARK_PLUM("dark_plum", "Morado Oscuro", true, Color(0xFF13101B), Color(0xFF1F1A2B), Color(0xFF2D263D), Color(0xFFF4EFFC), Color(0xFFBDB1D4)),
    OLED_BLACK("oled_black", "Negro OLED", true, Color(0xFF000000), Color(0xFF101014), Color(0xFF1C1C22), Color(0xFFF7F7FA), Color(0xFFA0A0B0)),
    MIDNIGHT_BLUE("midnight_blue", "Medianoche", true, Color(0xFF091220), Color(0xFF122036), Color(0xFF1D314F), Color(0xFFF0F6FF), Color(0xFF9FB6D4));

    fun effectiveMode(systemDark: Boolean): AppThemeMode = if (this == SYSTEM) {
        if (systemDark) DARK_PLUM else LAVENDER_LIGHT
    } else {
        this
    }

    fun resolvedIsDark(systemDark: Boolean): Boolean = effectiveMode(systemDark).isDark

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.find { it.id == id } ?: SYSTEM
    }
}

enum class AppAccentPreset(
    val id: String,
    val label: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val containerLight: Color,
    val containerDark: Color
) {
    LAVENDER("lavender", "Cerezo", Color(0xFF7743DB), Color(0xFFC5A3FF), Color(0xFFEDE0FF), Color(0xFF3E266B)),
    SAKURA("sakura", "Rosa", Color(0xFFD81B60), Color(0xFFFF8AB8), Color(0xFFFFDCEB), Color(0xFF5E1635)),
    BAKERY("bakery", "Naranja", Color(0xFFFF5722), Color(0xFFFF8A65), Color(0xFFFFE0D6), Color(0xFF5C2111)),
    CRIMSON("crimson", "Rojo", Color(0xFFD32F2F), Color(0xFFFF6B6B), Color(0xFFFFDAD9), Color(0xFF5E1414)),
    AMBER("amber", "Dorado", Color(0xFFD97706), Color(0xFFFFCA64), Color(0xFFFFF0CC), Color(0xFF543805)),
    OCEAN("ocean", "Azul", Color(0xFF1A65B0), Color(0xFF8EC5FF), Color(0xFFD6E7FF), Color(0xFF163D69)),
    SAGE("sage", "Verde", Color(0xFF2A6B3D), Color(0xFF8DD8A0), Color(0xFFD4EEDB), Color(0xFF174525)),
    TEAL("teal", "Turquesa", Color(0xFF00897B), Color(0xFF64FFDA), Color(0xFFD0F5EE), Color(0xFF09423B)),
    SYSTEM("system", "Sistema", Color(0xFF7743DB), Color(0xFFC5A3FF), Color(0xFFEDE0FF), Color(0xFF3E266B));

    companion object {
        fun fromId(id: String?): AppAccentPreset = entries.find { it.id == id } ?: LAVENDER
    }
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPreset: AppAccentPreset = AppAccentPreset.LAVENDER,
    val showSplashCherry: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val syncLauncherIconWithTheme: Boolean = false
)
