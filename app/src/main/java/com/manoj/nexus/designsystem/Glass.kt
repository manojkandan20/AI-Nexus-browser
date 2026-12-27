package com.manoj.nexus.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
 * Glass theme.
 *
 * A soft colour backdrop sits behind the whole app, and panels (toolbar, address bar, cards, sheets)
 * are frosted glass: the surface colour at about 72% opacity with a light top-edge border.
 * Opacity was chosen so text stays readable on the brightest part of the backdrop
 * (worst case: body text 14.7:1 light, 11.6:1 dark; secondary text 8:1; see docs/DESIGN_SYSTEM.md).
 * High-contrast mode always switches glass off and uses solid surfaces.
 *
 * While an AI feature is working, the backdrop and accent shift to the AI palette (teal and violet),
 * so the person can see at a glance that Nexus is busy. Reduced motion makes the change instant.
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
    val base = if (dark) Color(0xFF1E1C28) else Color.White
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
    val ai = LocalAiActive.current
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.3f
    val ms = LocalMotion.current.duration(LocalMotion.current.long)
    val a = if (dark) 0.26f else 0.22f
    // Normal palette: brand indigo with teal and rose. AI palette: teal, cyan and violet.
    val c1 by animateColorAsState(if (ai) (if (dark) Color(0xFF21B5A0) else Color(0xFF006B5E)) else (if (dark) Color(0xFF6C5CFF) else Color(0xFF4A3AD9)), tween(ms), label = "c1")
    val c2 by animateColorAsState(if (ai) (if (dark) Color(0xFF9B5CFF) else Color(0xFF7B2FF7)) else (if (dark) Color(0xFF21B5A0) else Color(0xFF006B5E)), tween(ms), label = "c2")
    val c3 by animateColorAsState(if (ai) (if (dark) Color(0xFF22C3E6) else Color(0xFF00A3C4)) else (if (dark) Color(0xFFE0407A) else Color(0xFFC2185B)), tween(ms), label = "c3")
    Canvas(modifier.fillMaxSize().semantics { invisibleToUser() }) {
        drawRect(surface)
        if (!glassOn) return@Canvas
        val w = size.width; val h = size.height
        fun blob(c: Color, x: Float, y: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha), c.copy(alpha = 0f)), center = Offset(x, y), radius = r), radius = r, center = Offset(x, y))
        blob(c1, w * 0.15f, h * 0.12f, w * 0.9f, a)
        blob(c2, w * 0.95f, h * 0.45f, w * 0.85f, a * (if (ai) 1f else 0.8f))
        blob(c3, w * 0.25f, h * 0.95f, w * 0.9f, a * (if (ai) 0.9f else 0.6f))
    }
}
