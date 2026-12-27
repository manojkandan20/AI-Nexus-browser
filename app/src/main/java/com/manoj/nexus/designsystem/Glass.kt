package com.manoj.nexus.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Solid by default. The optional glass theme (Settings, Appearance) puts a soft colour backdrop behind the
 * app and makes panels slightly see-through. High-contrast mode always uses solid surfaces.
 *
 * The backdrop never changes while Nexus works: amber on the bar and the trail says that instead, so
 * colour has one meaning.
 */
val LocalGlass = staticCompositionLocalOf { false }
val LocalAiActive = staticCompositionLocalOf { false }

/** Counts AI requests in flight, so the theme can show that Nexus is working. */
object AiActivity {
    var running by mutableIntStateOf(0)
}

/** Panel fill: frosted when glass is on, solid otherwise. */
@Composable
fun glassFill(strong: Boolean = false): Color {
    val surface = MaterialTheme.colorScheme.surface
    if (!LocalGlass.current) return MaterialTheme.colorScheme.surfaceContainer
    val dark = surface.luminance() < 0.3f
    val base = if (dark) NexusPalette.NightSurface else Color.White
    return base.copy(alpha = if (strong) 0.92f else 0.72f)
}

/** Frosted panel: fill, a light rim along the top edge, clipped to [shape]. */
@Composable
fun Modifier.glass(shape: Shape, strong: Boolean = false): Modifier {
    val glassOn = LocalGlass.current
    val fill = glassFill(strong)
    val rim = if (MaterialTheme.colorScheme.surface.luminance() < 0.3f) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f)
    val edge = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    return this
        .clip(shape)
        .background(fill, shape)
        .then(
            if (glassOn) Modifier.border(1.dp, Brush.verticalGradient(listOf(rim, edge)), shape)
            else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        )
}

/** The colour field behind the app. Decorative, so screen readers skip it. */
@Composable
fun NexusBackdrop(modifier: Modifier = Modifier) {
    val glassOn = LocalGlass.current
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.3f
    val a = if (dark) 0.26f else 0.22f
    // The palette follows the time of day.
    val day = remember { timeOfDayPalette(dark) }
    Canvas(modifier.fillMaxSize().semantics { invisibleToUser() }) {
        drawRect(surface)
        if (!glassOn) return@Canvas
        val w = size.width; val h = size.height
        fun blob(c: Color, x: Float, y: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha), c.copy(alpha = 0f)), center = Offset(x, y), radius = r), radius = r, center = Offset(x, y))
        blob(day[0], w * 0.15f, h * 0.12f, w * 0.9f, a)
        blob(day[1], w * 0.95f, h * 0.45f, w * 0.85f, a * 0.8f)
        blob(day[2], w * 0.25f, h * 0.95f, w * 0.9f, a * 0.6f)
    }
}

enum class DayPart(val label: String) { Morning("morning"), Day("day"), Evening("evening"), Night("night") }

fun dayPart(hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): DayPart = when (hour) {
    in 5..10 -> DayPart.Morning
    in 11..16 -> DayPart.Day
    in 17..20 -> DayPart.Evening
    else -> DayPart.Night
}

/** Sunrise warmth in the morning, brand colours by day, dusk violet in the evening, deep blue at night. */
fun timeOfDayPalette(dark: Boolean, part: DayPart = dayPart()): List<Color> = when (part) {
    DayPart.Morning -> if (dark) listOf(Color(0xFFFF8A5C), Color(0xFFF06292), Color(0xFFFFB74D)) else listOf(Color(0xFFD9480F), Color(0xFFC2185B), Color(0xFFB26A00))
    DayPart.Day -> if (dark) listOf(Color(0xFF6C5CFF), Color(0xFF21B5A0), Color(0xFFE0407A)) else listOf(Color(0xFF4A3AD9), Color(0xFF006B5E), Color(0xFFC2185B))
    DayPart.Evening -> if (dark) listOf(Color(0xFF9B5CFF), Color(0xFFFF8A5C), Color(0xFFE0407A)) else listOf(Color(0xFF7B2FF7), Color(0xFFD9480F), Color(0xFFC2185B))
    DayPart.Night -> if (dark) listOf(Color(0xFF3D5AFE), Color(0xFF6C5CFF), Color(0xFF21B5A0)) else listOf(Color(0xFF3949AB), Color(0xFF4A3AD9), Color(0xFF006B5E))
}
