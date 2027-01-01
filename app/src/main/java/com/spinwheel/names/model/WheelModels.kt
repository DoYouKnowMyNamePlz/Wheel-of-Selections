package com.spinwheel.names.model

import androidx.compose.ui.graphics.Color

/** Maximum number of times a single name may appear on the wheel. */
const val MAX_REPEATS = 20

/** Vivid palette inspired by the reference wheel image. */
val WHEEL_COLORS: List<Int> = listOf(
    0xFFFEF209.toInt(), // yellow
    0xFF79C009.toInt(), // lime
    0xFF129940.toInt(), // green
    0xFF169A8B.toInt(), // teal
    0xFF1F5FA8.toInt(), // ocean blue
    0xFF221E7F.toInt(), // indigo
    0xFF6B1D8F.toInt(), // purple
    0xFFE6001C.toInt(), // red
    0xFFEA4E1A.toInt(), // vermilion
    0xFFFC8008.toInt(), // orange
    0xFFFFBA09.toInt(), // amber
    0xFFE84393.toInt(), // pink
    0xFF00A8CC.toInt(), // cyan
    0xFF8E44AD.toInt(), // violet
    0xFF2ECC71.toInt(), // emerald
    0xFFC0392B.toInt(), // brick
)

data class WheelEntry(
    val name: String,
    val color: Int,
    val count: Int = 1,
)

data class SavedWheel(
    val id: String,
    val title: String,
    val entries: List<WheelEntry>,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class SpinSegment(
    val name: String,
    val color: Int,
)

/**
 * Expands each entry into [WheelEntry.count] slices by repeating the entry order once per round,
 * so repeats are evenly spread instead of grouped together.
 * For example, James x3, Jeff x3, Fred x3 produces exactly:
 * James, Jeff, Fred, James, Jeff, Fred, James, Jeff, Fred.
 * All copies of a name share that name's color.
 */
fun List<WheelEntry>.toSegments(): List<SpinSegment> {
    val valid = mapNotNull { entry ->
        val name = entry.name.trim()
        if (name.isEmpty()) null else Triple(name, entry.color, entry.count.coerceIn(1, MAX_REPEATS))
    }
    if (valid.isEmpty()) return emptyList()

    val maxCount = valid.maxOf { it.third }
    val segments = mutableListOf<SpinSegment>()
    for (round in 0 until maxCount) {
        for ((name, color, count) in valid) {
            if (round < count) segments.add(SpinSegment(name, color))
        }
    }
    return segments
}

fun List<WheelEntry>.totalSlices(): Int = sumOf { it.count.coerceIn(1, MAX_REPEATS) }

/** Picks black text on bright slices (like the yellow slice in the reference) and white elsewhere. */
fun readableTextColor(argb: Int): Color {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    val luminance = 0.299 * r + 0.587 * g + 0.114 * b
    return if (luminance > 175) Color(0xFF1A1A1A) else Color.White
}

/** Returns the first palette color not currently used by another name. */
fun nextUnusedColor(entries: List<WheelEntry>): Int {
    val used = entries.map { it.color }.toSet()
    return WHEEL_COLORS.firstOrNull { it !in used }
        ?: WHEEL_COLORS[entries.size % WHEEL_COLORS.size]
}
