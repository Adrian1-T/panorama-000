package com.panorama.widgets.data

import androidx.annotation.DrawableRes
import com.panorama.widgets.R

data class CuteMoodItem(
    val id: String,
    val label: String,
    @DrawableRes val drawableRes: Int
)

object CuteMoodCatalog {
    val all: List<CuteMoodItem> = listOf(
        CuteMoodItem("cute_01", "Enamorado", R.drawable.mood_cute_01),
        CuteMoodItem("cute_02", "Guiño", R.drawable.mood_cute_02),
        CuteMoodItem("cute_03", "Molesto", R.drawable.mood_cute_03),
        CuteMoodItem("cute_04", "Risa", R.drawable.mood_cute_04),
        CuteMoodItem("cute_05", "Sorprendido", R.drawable.mood_cute_05),
        CuteMoodItem("cute_06", "Agotado", R.drawable.mood_cute_06),
        CuteMoodItem("cute_07", "Feliz", R.drawable.mood_cute_07),
        CuteMoodItem("cute_08", "Suerte", R.drawable.mood_cute_08),
        CuteMoodItem("cute_09", "Juguetón", R.drawable.mood_cute_09),
        CuteMoodItem("cute_10", "Enojado", R.drawable.mood_cute_10),
        CuteMoodItem("cute_11", "Furioso", R.drawable.mood_cute_11),
        CuteMoodItem("cute_12", "Tímido", R.drawable.mood_cute_12),
        CuteMoodItem("cute_13", "Ilusionado", R.drawable.mood_cute_13),
        CuteMoodItem("cute_14", "Con sueño", R.drawable.mood_cute_14),
        CuteMoodItem("cute_15", "Triste", R.drawable.mood_cute_15),
        CuteMoodItem("cute_16", "Aburrido", R.drawable.mood_cute_16),
        CuteMoodItem("cute_17", "Tierno", R.drawable.mood_cute_17),
        CuteMoodItem("cute_18", "Llorando", R.drawable.mood_cute_18),
        CuteMoodItem("cute_19", "Indignado", R.drawable.mood_cute_19),
        CuteMoodItem("cute_20", "Motivado", R.drawable.mood_cute_20),
        CuteMoodItem("cute_21", "A gusto", R.drawable.mood_cute_21),
        CuteMoodItem("cute_22", "Estresado", R.drawable.mood_cute_22),
        CuteMoodItem("cute_23", "Pícaro", R.drawable.mood_cute_23),
        CuteMoodItem("cute_24", "Sin energía", R.drawable.mood_cute_24),
        CuteMoodItem("cute_25", "Contento", R.drawable.mood_cute_25)
    )

    val defaultSelectedIds: List<String> = listOf(
        "cute_01", "cute_25", "cute_14", "cute_18", "cute_10"
    )

    private val byId: Map<String, CuteMoodItem> = all.associateBy { it.id }

    private val legacyEmojiMap: Map<String, String> = mapOf(
        "😄" to "cute_25",
        "😐" to "cute_16",
        "😴" to "cute_14",
        "😤" to "cute_10",
        "🥰" to "cute_01",
        "😎" to "cute_23",
        "🤩" to "cute_13",
        "😢" to "cute_18",
        "🔥" to "cute_08",
        "☕" to "cute_21"
    )

    fun normalizeId(raw: String?): String {
        if (raw.isNullOrBlank()) return "cute_25"
        val trimmed = raw.trim()
        if (byId.containsKey(trimmed)) return trimmed
        return legacyEmojiMap[trimmed] ?: "cute_25"
    }

    fun resolveOrNull(raw: String?): CuteMoodItem? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        return byId[trimmed] ?: legacyEmojiMap[trimmed]?.let { byId[it] }
    }

    fun resolve(raw: String?): CuteMoodItem =
        resolveOrNull(raw) ?: byId.getValue("cute_25")
}
