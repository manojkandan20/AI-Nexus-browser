package com.manoj.nexus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.GraphBuilder
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AppState
import kotlin.math.hypot
import kotlin.math.sqrt

/** AI Knowledge Graph (8): your browsing as a map of connected topics, with a list view for screen readers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GraphScreen(state: AppState) {
    val graph = remember(state.store.history.size) { GraphBuilder.build(state.store.history) }
    var selected by remember { mutableStateOf<String?>(null) }
    val task = rememberAiTask()
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val selColor = Nexus.extra.aiAccent
    val line = MaterialTheme.colorScheme.outline
    val label = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Knowledge universe", onBack = { state.back() })
        if (graph.nodes.size < 3) {
            EmptyState("Your map is still small", "Browse a few pages on topics you care about and they'll connect here.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                val maxW = graph.nodes.maxOf { it.weight }.toFloat()
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .semantics {
                            contentDescription = "Map of ${graph.nodes.size} topics. Main topics: " +
                                graph.nodes.sortedByDescending { it.weight }.take(5).joinToString(", ") { it.id } +
                                ". The same topics are listed below."
                        }
                        .pointerInput(graph) {
                            detectTapGestures { p ->
                                val hit = graph.nodes.minByOrNull { hypot(it.x * size.width - p.x, it.y * size.height - p.y) }
                                if (hit != null && hypot(hit.x * size.width - p.x, hit.y * size.height - p.y) < 64.dp.toPx()) {
                                    selected = hit.id; task.clear()
                                }
                            }
                        },
                ) {
                    val byId = graph.nodes.associateBy { it.id }
                    graph.edges.forEach { e ->
                        val a = byId[e.a] ?: return@forEach; val b = byId[e.b] ?: return@forEach
                        drawLine(line.copy(alpha = 0.5f), Offset(a.x * size.width, a.y * size.height), Offset(b.x * size.width, b.y * size.height), strokeWidth = (1 + e.weight).coerceAtMost(5).dp.toPx() / 2)
                    }
                    graph.nodes.forEach { n ->
                        val r = (10 + 18 * sqrt(n.weight / maxW)).dp.toPx()
                        val c = Offset(n.x * size.width, n.y * size.height)
                        val isSel = n.id == selected
                        drawCircle(if (isSel) selColor else primary, radius = r, center = c, alpha = if (isSel) 1f else 0.85f)
                        if (isSel) drawCircle(line, radius = r + 4.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
                        drawLabel(measurer, n.id, c.copy(y = c.y + r + 2.dp.toPx()), label)
                    }
                }
                Text("Tap a circle, or pick a topic below.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // 4. Unexpected connections between different areas of life, as idea starters.
                val links = remember(graph) { com.manoj.nexus.ai.Universe.unexpected(graph) }
                val areas = remember(graph) { graph.nodes.groupBy { com.manoj.nexus.ai.Universe.areaOf(it.id) } }
                SectionHeader("Areas of your life")
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Nexus.spacing.sm)) {
                    areas.entries.sortedByDescending { it.value.size }.forEach { (area, nodes) -> com.manoj.nexus.designsystem.ActionChip("${area.label} · ${nodes.size}", { selected = nodes.first().id }) }
                }
                if (links.isNotEmpty()) {
                    SectionHeader("Unexpected connections")
                    links.forEach { l ->
                        com.manoj.nexus.designsystem.NexusListRow("${l.a} + ${l.b}", supporting = l.idea, icon = androidx.compose.material.icons.Icons.Filled.Lightbulb,
                            onClick = { state.open(com.manoj.nexus.ui.Screen.Search("${l.a} for ${l.b} opportunity")) })
                    }
                    com.manoj.nexus.designsystem.NexusTextButton("Ask Nexus for product ideas from these", {
                        task.run { state.ask("You spot non-obvious opportunities. From these topic links across different areas of someone's life, suggest 3 concrete product or project ideas, each with a one-line why. ${state.twinContext()}",
                            links.joinToString("\n") { "${it.a} (${it.areaA.label}) <-> ${it.b} (${it.areaB.label})" }) }
                    })
                }
                val gaps = GraphBuilder.gaps(graph)
                if (gaps.isNotEmpty()) {
                    SectionHeader("Explore next")
                    Text("These topics have few connections yet. Filling them in rounds out your research.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        gaps.forEach { g ->
                            val neighbour = graph.edges.firstOrNull { it.a == g || it.b == g }?.let { if (it.a == g) it.b else it.a }.orEmpty()
                            ActionChip("$g $neighbour".trim(), { state.go("$g $neighbour".trim(), newTab = true) })
                        }
                    }
                }
                SectionHeader("Topics")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    graph.nodes.sortedByDescending { it.weight }.forEach { n -> NexusChip("${n.id} (${n.weight})", n.id == selected, { selected = n.id; task.clear() }) }
                }
            }
            val node = graph.nodes.firstOrNull { it.id == selected }
            if (node != null) {
                item {
                    val links = graph.edges.filter { it.a == node.id || it.b == node.id }.map { if (it.a == node.id) it.b else it.a }
                    SectionHeader(node.id.replaceFirstChar(Char::uppercase))
                    if (links.isNotEmpty()) Text("Connected to " + links.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    NexusPrimaryButton("Summarise what I learned", {
                        task.run {
                            state.ask(
                                "Write a short research summary of what the person has been reading about a topic, from page titles. Then list 3 open questions they haven't covered yet.",
                                "Topic: ${node.id}\nRelated: ${links.joinToString()}\nPages:\n" + node.pages.joinToString("\n") { "- ${it.title} (${hostOf(it.url)})" },
                            )
                        }
                    }, icon = Icons.Filled.AutoAwesome)
                    AiOutput(state, task)
                }
                items(node.pages, key = { "p" + it.url }) { p -> NexusListRow(p.title.ifBlank { p.url }, supporting = hostOf(p.url) + " · " + timeAgo(p.time), onClick = { state.go(p.url) }) }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(m: TextMeasurer, text: String, at: Offset, style: androidx.compose.ui.text.TextStyle) {
    val layout = m.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y))
}
