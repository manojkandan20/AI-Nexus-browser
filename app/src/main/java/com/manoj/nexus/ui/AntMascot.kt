package com.manoj.nexus.ui

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.Nexus
import kotlin.math.sin

/**
 * Nexus the ant: the face of the AI agent.
 *
 * While research runs it walks back and forth along its own lane above the bar, and nowhere else,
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
                    Box(Modifier.offset(x = if (found) lane else 0.dp)) { Ant(holdingLeaf = found) }
                } else {
                    val t = rememberInfiniteTransition(label = "forage")
                    val pos by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse), label = "pos")
                    val phase by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(420, easing = LinearEasing)), label = "legs")
                    // Direction flips at each end of the lane.
                    val cycle by t.animateFloat(0f, 2f, infiniteRepeatable(tween(6400, easing = LinearEasing)), label = "cycle")
                    Box(Modifier.offset(x = lane * pos)) { Ant(walkPhase = phase, facingRight = cycle < 1f) }
                }
            }
        }
    }
}

/** An original ant drawn with simple shapes, in theme colours so it works in light, dark and high contrast. Decorative. */
@Composable
fun Ant(
    modifier: Modifier = Modifier,
    width: Dp = 40.dp,
    walkPhase: Float = 0f,
    facingRight: Boolean = true,
    holdingLeaf: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    eye: Color = Nexus.extra.aiAccent,
) {
    Canvas(modifier.size(width, width * (55f / 92f)).graphicsLayer { scaleX = if (facingRight) 1f else -1f }) {
        drawAnt(color, eye, walkPhase, holdingLeaf)
    }
}

/** Drawn on a 92 by 55 grid, facing right. */
private fun DrawScope.drawAnt(body: Color, eye: Color, phase: Float, holdingLeaf: Boolean) {
    val u = size.width / 92f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(a: Offset, b: Offset) = drawLine(body, a, b, 3.6f * u, StrokeCap.Round)
    // Three legs, each with a knee, stepping in turn.
    listOf(Triple(37f, 28f, 25f), Triple(42f, 43f, 39f), Triple(47f, 56f, 60f)).forEachIndexed { i, (hip, knee, foot) ->
        val swing = sin(phase + i * 2.1f) * 4f
        line(p(hip, 33f), p(knee + swing * 0.5f, 41f))
        line(p(knee + swing * 0.5f, 41f), p(foot + swing, 51f))
    }
    // Antennae
    line(p(66f, 17f), p(69f, 9f)); line(p(69f, 9f), p(76f, 5f))
    line(p(61f, 16f), p(62f, 8f)); line(p(62f, 8f), p(66f, 2f))
    // Abdomen, thorax, head, eye
    drawOval(body, p(3f, 16f), Size(32f * u, 24f * u))
    drawOval(body, p(33.5f, 22f), Size(17f * u, 14f * u))
    drawOval(body, p(50.5f, 14.5f), Size(23f * u, 21f * u))
    drawCircle(eye, 3f * u, p(66f, 23f))
    if (holdingLeaf) rotate(-30f, pivot = p(80f, 24f)) { drawOval(eye, p(74f, 18f), Size(16f * u, 10f * u)) }
}
