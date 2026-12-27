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
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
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

/** Leg rhythm from the frame clock, so the ant keeps walking even when the system animation scale is low. */
@Composable
private fun rememberStride(speed: Float = 14f, running: Boolean = true): Float {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, speed) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { t -> if (last != 0L) phase = (phase + (t - last) / 1e9f * speed) % 6.2832f; last = t }
    }
    return phase
}

/**
 * The ant on the home page. It wanders back and forth over its own lane above the speech bubble,
 * gives a tip each time you tap it, and runs off to work when you start a task.
 * With Reduce motion on (Settings, Accessibility) it stands still and the task starts at once.
 */
@Composable
fun AntGreeting(greeting: String, leaving: Boolean, onLeft: () -> Unit, modifier: Modifier = Modifier, still: Boolean = false) {
    var tip by remember { mutableIntStateOf(0) }
    val message = if (tip == 0) "$greeting! I'm Nexus. ${TIPS[0]}" else TIPS[tip % TIPS.size]
    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Show another tip") { tip++ }
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Nexus the ant says: $message"
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(56.dp)) {
            val laneDp = (maxWidth - 72.dp).value.coerceAtLeast(0f)
            var x by remember { mutableFloatStateOf(0f) }
            var target by remember { mutableFloatStateOf(laneDp * 0.6f) }
            var pausedUntil by remember { mutableLongStateOf(0L) }
            val moving = !still && (leaving || System.nanoTime() >= pausedUntil || x != target)
            val stride = rememberStride(if (leaving) 26f else 14f, running = !still)
            LaunchedEffect(still, leaving, laneDp) {
                if (still) { if (leaving) onLeft(); return@LaunchedEffect }
                var last = 0L
                val rnd = kotlin.random.Random(System.nanoTime())
                while (true) {
                    withFrameNanos { t ->
                        val dt = if (last == 0L) 0f else (t - last) / 1e9f; last = t
                        if (leaving) target = laneDp + 120f
                        if (t < pausedUntil && !leaving) return@withFrameNanos
                        val speed = if (leaving) 420f else 70f // dp per second
                        val d = target - x
                        if (kotlin.math.abs(d) <= speed * dt) {
                            x = target
                            if (!leaving) { pausedUntil = t + (600 + rnd.nextInt(1600)) * 1_000_000L; target = rnd.nextFloat() * laneDp }
                        } else x += kotlin.math.sign(d) * speed * dt
                    }
                    if (leaving && x >= laneDp + 110f) { onLeft(); x = 0f; target = laneDp * 0.5f; break }
                }
            }
            val facingRight = target >= x
            Box(Modifier.offset(x = x.dp, y = if (moving && !still) (kotlin.math.sin(stride * 2) * 1.5f).dp else 0.dp)) {
                Ant(walkPhase = if (still) 0f else stride, facingRight = facingRight, holdingLeaf = false, width = 64.dp, height = 48.dp)
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = Nexus.radii.xs, topEnd = Nexus.radii.lg, bottomEnd = Nexus.radii.lg, bottomStart = Nexus.radii.lg),
            color = com.manoj.nexus.designsystem.glassFill(strong = true),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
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

/**
 * While Nexus researches, the ant runs here and there across the whole screen, turning toward
 * where it's going. When it finds results it carries a leaf to the corner and waits; tap it to see them.
 * It never takes touches except on itself, so the page underneath keeps working.
 * The progress is also given in words (the lane and TalkBack), so nothing depends on seeing it move.
 */
@Composable
fun RoamingAnt(state: AntState, onOpenResults: () -> Unit, still: Boolean) {
    if (state is AntState.Idle || still) return
    val found = state is AntState.Found
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = (maxWidth - 56.dp).value; val h = (maxHeight - 200.dp).value
        var x by remember { mutableFloatStateOf(w * 0.5f) }
        var y by remember { mutableFloatStateOf(h * 0.5f) }
        var tx by remember { mutableFloatStateOf(w * 0.2f) }
        var ty by remember { mutableFloatStateOf(h * 0.3f) }
        var heading by remember { mutableFloatStateOf(0f) }
        val stride = rememberStride(if (found) 10f else 24f)
        LaunchedEffect(found, w, h) {
            val rnd = kotlin.random.Random(System.nanoTime())
            var last = 0L
            if (found) { tx = w - 8f; ty = h + 40f }
            while (true) {
                withFrameNanos { t ->
                    val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.05f); last = t
                    val dx = tx - x; val dy = ty - y
                    val dist = kotlin.math.hypot(dx, dy)
                    val speed = if (found) 140f else 240f
                    if (dist < speed * dt + 1f) {
                        x = tx; y = ty
                        if (!found) {
                            // Pick the next spot: mostly short dashes, sometimes across the screen, like a busy ant.
                            val far = rnd.nextFloat() < 0.3f
                            tx = (if (far) rnd.nextFloat() * w else (x + (rnd.nextFloat() - 0.5f) * 220f)).coerceIn(0f, w)
                            ty = (if (far) 60f + rnd.nextFloat() * (h - 60f) else (y + (rnd.nextFloat() - 0.5f) * 220f)).coerceIn(60f, h)
                        }
                    } else {
                        x += dx / dist * speed * dt; y += dy / dist * speed * dt
                        // Turn smoothly toward the direction of travel.
                        val want = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat()
                        var diff = ((want - heading + 540f) % 360f) - 180f
                        heading += diff.coerceIn(-540f * dt, 540f * dt)
                    }
                }
            }
        }
        val atRest = found && kotlin.math.hypot(tx - x, ty - y) < 2f
        Box(
            Modifier
                .offset(x = x.dp, y = y.dp)
                .size(56.dp)
                .graphicsLayer { rotationZ = if (atRest) 0f else heading }
                .semantics { if (!found) invisibleToUser() }
                .then(if (found) Modifier.clickable(role = Role.Button, onClickLabel = "See the sites the ant found", onClick = onOpenResults) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Ant(walkPhase = if (atRest) 0f else stride, facingRight = true, holdingLeaf = found, width = 52.dp, height = 40.dp)
        }
    }
}
