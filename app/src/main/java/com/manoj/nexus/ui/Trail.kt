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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.Nexus

/**
 * The trail: the dotted path the ant leaves. It is the one pattern for "steps in order", used for what you
 * left unfinished and for what Nexus is doing. The dots are decoration; the words carry the meaning.
 */
data class TrailStop(val icon: ImageVector, val title: String, val line: String, val onClick: () -> Unit)

/** Dots down the middle of the marker column. [fromCentre] starts them at the first marker. */
@Composable
fun Modifier.trailDots(fromCentre: Boolean = false): Modifier {
    val ink = MaterialTheme.colorScheme.onSurface
    val node = Nexus.sizes.trailNode
    return drawBehind {
        val step = 10.dp.toPx()
        var y = if (fromCentre) size.height / 2f else step / 2f
        while (y < size.height) {
            drawCircle(ink, radius = 2.dp.toPx(), center = Offset(node.toPx() / 2f, y))
            y += step
        }
    }
}

/** A round marker. Amber with the ant means Nexus; an outlined icon means yours. */
@Composable
fun TrailNode(icon: ImageVector?, amber: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = if (amber) Nexus.extra.aiAccent else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (amber) Nexus.extra.onAiAccent else MaterialTheme.colorScheme.onSurface,
        border = if (amber) null else BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.size(Nexus.sizes.trailNode),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon == null) Ant(width = 28.dp, color = Nexus.extra.onAiAccent, eye = Nexus.extra.aiAccent)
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
