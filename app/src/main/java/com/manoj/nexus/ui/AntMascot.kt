package com.manoj.nexus.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.Nexus
import kotlin.math.sin

/**
 * Nexus the ant: the face of the AI agent.
 *
 * While research runs it forages back and forth along its own lane above the toolbar,
 * so it never covers the page. When it finds sites it stops, holds up a leaf and says how many.
 * With reduced motion on it stands still and only the words change. TalkBack hears every
 * update through a polite live region, and the found state is a button that opens the results.
 */
@Composable
fun AntLane(state: AntState, onOpenResults: () -> Unit, modifier: Modifier = Modifier, showAnt: Boolean = true) {
    if (state is AntState.Idle) return
    val reduced = Nexus.motion.reduced
    val message = when (state) {
        is AntState.Foraging -> state.message
        is AntState.Found -> state.message
        AntState.Idle -> ""
    }
    val found = state is AntState.Found
    Surface(
        color = com.manoj.nexus.designsystem.glassFill(),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Nexus ant. $message" + if (found) ". Double tap to see the sites." else ""
            }
            .then(if (found) Modifier.clickable(role = Role.Button, onClickLabel = "See the sites", onClick = onOpenResults) else Modifier),
    ) {
        Column(Modifier.padding(horizontal = Nexus.spacing.lg, vertical = Nexus.spacing.xs)) {
            Text(
                message,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (showAnt) BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp)) {
                val lane = maxWidth - 40.dp
                if (found || reduced) {
                    Box(Modifier.offset(x = if (found) lane else 0.dp)) { Ant(walkPhase = 0f, facingRight = true, holdingLeaf = found) }
                } else {
                    val t = rememberInfiniteTransition(label = "forage")
                    val pos by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse), label = "pos")
                    val phase by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(420, easing = LinearEasing)), label = "legs")
                    // Direction flips at each end of the lane.
                    val cycle by t.animateFloat(0f, 2f, infiniteRepeatable(tween(6400, easing = LinearEasing)), label = "cycle")
                    Box(Modifier.offset(x = lane * pos)) { Ant(walkPhase = phase, facingRight = cycle < 1f, holdingLeaf = false) }
                }
            }
        }
    }
}

/** An original ant drawn with simple shapes, in theme colours so it works in light, dark and high contrast. */
@Composable
fun Ant(walkPhase: Float, facingRight: Boolean, holdingLeaf: Boolean, modifier: Modifier = Modifier, width: Dp = 40.dp, height: Dp = 32.dp) {
    val body = MaterialTheme.colorScheme.primary
    val leg = MaterialTheme.colorScheme.onSurface
    val leaf = Nexus.extra.success
    Canvas(modifier.size(width, height)) {
        val flip = if (facingRight) 1f else -1f
        drawAnt(body, leg, leaf, walkPhase, flip, holdingLeaf)
    }
}

private fun DrawScope.drawAnt(body: Color, leg: Color, leaf: Color, phase: Float, flip: Float, holdingLeaf: Boolean) {
    val w = size.width; val h = size.height
    val cx = w / 2; val cy = h * 0.55f
    fun x(v: Float) = cx + v * flip * w / 40f
    fun y(v: Float) = cy + v * h / 32f
    val stroke = maxOf(1.6.dp.toPx(), w / 25f)
    // legs: three pairs swinging in opposite phase
    for (i in 0..2) {
        val baseX = x(-4f + i * 4f)
        val swing = sin(phase + i * 2.1f) * 3f
        drawLine(leg, Offset(baseX, y(0f)), Offset(baseX + swing * flip, y(8f)), stroke, StrokeCap.Round)
        drawLine(leg, Offset(baseX, y(0f)), Offset(baseX - swing * flip, y(-7f)), stroke, StrokeCap.Round)
    }
    // abdomen, thorax, head
    drawOval(body, Offset(x(-14f) - (if (flip < 0) 12f * w / 40f else 0f), y(-5f)), Size(12f * w / 40f, 10f * h / 32f))
    drawOval(body, Offset(minOf(x(-3f), x(3f)), y(-3f)), Size(6f * w / 40f, 6f * h / 32f))
    drawCircle(body, radius = 4f * w / 40f, center = Offset(x(8f), y(-3f)))
    // antennae
    drawLine(leg, Offset(x(10f), y(-6f)), Offset(x(15f), y(-12f) + sin(phase) * 1.5f), stroke, StrokeCap.Round)
    drawLine(leg, Offset(x(9f), y(-6f)), Offset(x(12f), y(-13f) - sin(phase) * 1.5f), stroke, StrokeCap.Round)
    // eye
    drawCircle(Color.White, radius = 1.2f * w / 40f, center = Offset(x(9.5f), y(-4f)))
    if (holdingLeaf) {
        rotate(if (flip > 0) -30f else 30f, pivot = Offset(x(15f), y(-9f))) {
            drawOval(leaf, Offset(x(13f) - 4f, y(-14f)), Size(8f * w / 40f, 5f * h / 32f))
        }
    }
}

private val TIPS = listOf(
    "Tell me a goal and I'll forage the web for you.",
    "Tap Nexus on any page and I'll summarise it or check if it's trustworthy.",
    "Long-press an image and I'll describe it for you.",
    "Everything we collect is in Menu, under Library.",
    "Type a goal right in the address bar, like \"best phone under ₹30,000\".",
)

/**
 * The ant on the home page. It greets you, gives a tip each time you tap it, and walks off
 * to work when you start a task. Reduced motion: it stands still and the task starts at once.
 */
@Composable
fun AntGreeting(greeting: String, leaving: Boolean, onLeft: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = Nexus.motion.reduced
    var tip by remember { mutableIntStateOf(0) }
    val message = if (tip == 0) "$greeting! I'm Nexus. ${TIPS[0]}" else TIPS[tip % TIPS.size]
    val walk = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (leaving) {
            if (!reduced) walk.animateTo(1f, tween(750, easing = LinearEasing))
            onLeft()
            walk.snapTo(0f)
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Show another tip") { tip++ }
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Nexus the ant says: $message"
            },
        verticalAlignment = Alignment.Bottom,
    ) {
        BoxWithConstraints(Modifier.size(84.dp, 64.dp)) {
            val idle = rememberInfiniteTransition(label = "idle")
            val bob by idle.animateFloat(0f, if (reduced) 0f else 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "bob")
            val legs by idle.animateFloat(0f, if (reduced) 0f else 6.283f, infiniteRepeatable(tween(420, easing = LinearEasing)), label = "legs")
            val travel = 300.dp * walk.value
            Box(Modifier.offset(x = travel, y = (-3).dp * bob)) {
                Ant(walkPhase = if (leaving) legs else bob * 0.6f, facingRight = true, holdingLeaf = false, width = 80.dp, height = 60.dp)
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = Nexus.radii.lg, topEnd = Nexus.radii.lg, bottomEnd = Nexus.radii.lg, bottomStart = Nexus.radii.xs),
            color = com.manoj.nexus.designsystem.glassFill(strong = true),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = Nexus.spacing.md),
        ) {
            Text(
                if (leaving) "On my way! I'll be back with what I find." else message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(Nexus.spacing.md),
            )
        }
    }
}
