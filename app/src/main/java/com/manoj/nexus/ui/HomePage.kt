package com.manoj.nexus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.JourneyBuilder
import com.manoj.nexus.ai.PriceExtractor
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.readingWidth
import com.manoj.nexus.ui.screens.timeAgo

/**
 * Home (new tab). One question, your sites, and the trail of what you left unfinished, leading down to the
 * ant and the bar where you type. Everything else lives in Tasks, Library and More.
 * Focus mood shows only the question and the bar.
 */
@Composable
fun HomePage(state: AppState) {
    val s = state.settings
    val focus = s.mood == Mood.Focus
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val viewport = maxHeight
        // The column is at least as tall as the screen, so the ant always stands on the bar.
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .readingWidth()
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(Nexus.spacing.lg))
            Text(
                "What do you want to get done?",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (!focus) {
                val sites = topSites(state)
                if (sites.isNotEmpty()) {
                    Spacer(Modifier.height(Nexus.spacing.lg))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        sites.forEach { (host, url) -> SiteTile(host, Modifier.weight(1f)) { state.go(url) } }
                        // Keeps tiles the same width when there are fewer than four.
                        repeat(4 - sites.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                val unfinished = unfinishedStops(state)
                val stops = unfinished.ifEmpty { firstStops(state) }
                Text(
                    if (unfinished.isEmpty()) "Try one of these" else "Pick up your trail",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Nexus.spacing.xl, bottom = Nexus.spacing.xs).semantics { heading() },
                )
                stops.forEachIndexed { i, stop -> TrailRow(stop, first = i == 0) }
            }
            if (!state.aiOn) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Nexus is using only this phone. Add a key for full AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                NexusTextButton("Add key", { state.open(Screen.Settings) })
            }
            if (s.mascotEnabled) {
                Box(Modifier.weight(1f).heightIn(min = Nexus.spacing.xl).width(Nexus.sizes.trailNode).then(if (focus || !state.aiOn) Modifier else Modifier.trailDots()))
                Ant(width = 76.dp)
            } else Spacer(Modifier.height(Nexus.spacing.xl))
        }
    }
}

/** Your four most used places: bookmarks first, then the sites you open most. */
@Composable
private fun topSites(state: AppState): List<Pair<String, String>> = remember(state.store.history.size, state.store.bookmarks.size) {
    (state.store.bookmarks.map { hostOf(it.url) to it.url } +
        state.store.history.take(500).groupBy { hostOf(it.url) }.filterKeys { it.isNotBlank() }
            .entries.sortedByDescending { it.value.size }.map { it.key to it.value.first().url })
        .distinctBy { it.first }.filter { it.first.isNotBlank() }.take(4)
}

/** What you left unfinished, most useful first. At most four, so the list stays readable. */
@Composable
private fun unfinishedStops(state: AppState): List<TrailStop> {
    val store = state.store
    val journey = remember(store.history.size) {
        JourneyBuilder.journeys(store.history.take(300)).firstOrNull { it.sessionId != state.browser.sessionId && it.pages.size >= 2 }
    }
    return buildList {
        if (state.focusEndsAt > System.currentTimeMillis()) {
            add(TrailStop(Icons.Filled.CenterFocusStrong, state.focusObjective, "Focus session running") { state.open(Screen.Focus) })
        }
        state.life.goals.filter { !it.archived }.take(2).forEach { g ->
            val next = g.checklist.firstOrNull { !it.done }?.text
            val line = when {
                g.checklist.isEmpty() -> "Started ${timeAgo(g.createdAt)}"
                next == null -> "All ${g.checklist.size} steps done"
                else -> "${g.checklist.count { it.done }} of ${g.checklist.size} steps done. Next: $next"
            }
            add(TrailStop(Icons.Filled.Flag, g.title, line) { state.open(Screen.GoalDetail(g.id)) })
        }
        state.life.watches.firstOrNull { it.lastChange.isNotBlank() }?.let { w ->
            add(TrailStop(Icons.Filled.NotificationsActive, w.title, "Changed: ${w.lastChange.take(90)}") { state.open(Screen.Watches) })
        }
        if (state.settings.ambientSuggestions) {
            store.prices.groupBy { it.url }.values.firstOrNull { it.size > 1 && it[0].price < it[1].price }?.let { (now, before) ->
                val line = "Price down from ${PriceExtractor.format(before.price, before.currency)} to ${PriceExtractor.format(now.price, now.currency)}"
                add(TrailStop(Icons.AutoMirrored.Filled.TrendingDown, now.title.ifBlank { hostOf(now.url) }, line) { state.go(now.url, newTab = true) })
            }
            store.workspaces.firstOrNull { !it.done }?.let { w ->
                add(TrailStop(Icons.Filled.Folder, w.name, "Workspace with ${pages(w.links.size)}") { state.open(Screen.WorkspaceDetail(w.id)) })
            }
            if (store.lastSession.isNotEmpty() && state.browser.tabs.all { it.isHome }) {
                add(TrailStop(Icons.Filled.Restore, "Open your last tabs", "${pages(store.lastSession.size)} from last time") { state.browser.openAll(store.lastSession.toList()) })
            }
        }
        if (journey != null) add(TrailStop(Icons.Filled.Route, journey.topic, "${pages(journey.pages.size)}, ${timeAgo(journey.start)}") { state.open(Screen.Replay(journey.sessionId)) })
    }.take(4)
}

private fun pages(n: Int) = if (n == 1) "1 page" else "$n pages"

/** First visit: three real things to try, each doing something different. */
private fun firstStops(state: AppState): List<TrailStop> {
    fun stop(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, line: String) = TrailStop(icon, text, line) { submit(state, text) }
    return listOf(
        stop(Icons.Filled.Route, "Plan a three-day family trip under ₹20,000", "Nexus makes a plan and you check it"),
        stop(Icons.Filled.Search, "How does UPI work?", "A question gets an answer"),
        stop(Icons.Filled.School, "Learn the basics of AI agents", "Nexus finds a path to follow"),
    )
}

@Composable
private fun SiteTile(host: String, modifier: Modifier, onClick: () -> Unit) {
    val name = host.removePrefix("www.").substringBefore('.')
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(Nexus.radii.lg),
        modifier = modifier.semantics { contentDescription = "Open $host"; role = Role.Button },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = Nexus.spacing.xs)) {
            Surface(
                shape = RoundedCornerShape(Nexus.radii.lg),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(52.dp),
            ) { Box(contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge) } }
            Spacer(Modifier.height(Nexus.spacing.xs))
            Text(name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
