package com.manoj.nexus.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.Nexus

/**
 * The trail: the dotted path the ant leaves. It is the one pattern for "steps in order", used for what you
 * left unfinished and for what Nexus is doing. The dots are decoration; the words carry the meaning.
 */
data class TrailStop(val icon: ImageVector, val title: String, val line: String, val onClick: () -> Unit)

/** Dots down the middle of the marker column. They start at the first marker and can stop at the last one. */
@Composable
fun Modifier.trailDots(fromCentre: Boolean = false, toCentre: Boolean = false): Modifier {
    val ink = MaterialTheme.colorScheme.onSurface
    val node = Nexus.sizes.trailNode
    return drawBehind {
        val step = 10.dp.toPx()
        var y = if (fromCentre) size.height / 2f else step / 2f
        val end = if (toCentre) size.height / 2f else size.height
        while (y < end) {
            drawCircle(ink, radius = 2.dp.toPx(), center = Offset(node.toPx() / 2f, y))
            y += step
        }
    }
}

/**
 * A round marker. Amber with the ant means Nexus; an outlined icon means yours; filled means done.
 * With [number] it shows the step's number, and [current] fills it in the person's own colour.
 */
@Composable
fun TrailNode(icon: ImageVector?, amber: Boolean = false, filled: Boolean = false, number: Int? = null, current: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = when { amber -> Nexus.extra.aiAccent; filled -> scheme.onSurface; current -> scheme.primary; else -> scheme.surfaceContainer },
        contentColor = when { amber -> Nexus.extra.onAiAccent; filled -> scheme.surface; current -> scheme.onPrimary; else -> scheme.onSurface },
        border = if (amber || filled || current) null else BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.size(Nexus.sizes.trailNode),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (number != null) {
                // The digit keeps its size at large text settings; TalkBack reads the step number from the row.
                val size = with(LocalDensity.current) { 16.dp.toSp() }
                Text("$number", fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold)
            } else if (icon == null) Ant(width = 28.dp, color = Nexus.extra.onAiAccent, eye = Nexus.extra.aiAccent)
            else Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** One stop. The whole row is the target, and it grows with the text size. */
@Composable
fun TrailRow(stop: TrailStop, first: Boolean, modifier: Modifier = Modifier) {
    Surface(onClick = stop.onClick, color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.trailDots(fromCentre = first).heightIn(min = 80.dp).padding(vertical = Nexus.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrailNode(stop.icon)
            Spacer(Modifier.width(Nexus.spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(stop.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(stop.line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
