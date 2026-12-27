package com.manoj.nexus.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.NexusIconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.manoj.nexus.ai.PriceExtractor
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusMode
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.readingWidth
import java.util.Calendar

private val EXAMPLES = listOf(
    "Plan a three-day family trip under ₹20,000",
    "Find the best smartphone under ₹30,000",
    "Prepare for a lead UX designer interview",
    "Learn the basics of AI agents",
)

/**
 * Home (new tab). Information architecture, top to bottom, one job per block:
 *   1. Greeting and the current mode (tap to change)
 *   2. The goal box: the one primary action
 *   3. Continue: things you left unfinished (only when there are some)
 *   4. Shortcuts: your most visited sites
 *   5. For this mode: four tools, each with one line on what it does
 * Focus mood hides 3 to 5.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomePage(state: AppState) {
    val s = state.settings
    val sp = Nexus.spacing
    var goal by remember { mutableStateOf("") }
    val focus = s.mood == Mood.Focus
    var leaving by remember { mutableStateOf(false) }
    val antOn = s.mascotEnabled && !focus
    // With the ant shown, it walks off first, then the task opens.
    fun go() { if (goal.isNotBlank()) { if (antOn) leaving = true else state.open(Screen.Agent(goal.trim())) } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.gutter, vertical = sp.lg)
            .readingWidth(),
    ) {
        // 1. Greeting + mode
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text("Don't just browse. Achieve.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                onClick = { state.showModePicker = true },
                shape = RoundedCornerShape(Nexus.radii.pill),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .heightIn(min = Nexus.sizes.touchTarget)
                    .semantics { contentDescription = "${s.mode.label} mode. Change mode and mood" },
            ) {
                Row(Modifier.padding(horizontal = sp.md), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.mode.label, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
        }

        // 2. The ant greets you and walks off when you start a task
        if (antOn) {
            Spacer(Modifier.height(sp.lg))
            AntGreeting(
                greeting = greeting(),
                leaving = leaving,
                onLeft = { leaving = false; state.open(Screen.Agent(goal.trim())) },
            )
        }

        // 3. Goal box
        Spacer(Modifier.height(if (antOn) sp.sm else sp.xl))
        NexusCard {
            Text("What do you want to achieve?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(sp.sm))
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                placeholder = { Text("Describe a goal, like planning a trip") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go() }),
                trailingIcon = { NexusIconButton(Icons.AutoMirrored.Filled.Send, "Plan it with Nexus", { go() }, enabled = goal.isNotBlank(), tint = MaterialTheme.colorScheme.primary) },
                shape = RoundedCornerShape(Nexus.radii.md),
                modifier = Modifier.fillMaxWidth(),
            )
            if (goal.isBlank() && !focus) {
                Spacer(Modifier.height(sp.sm))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    EXAMPLES.take(2).forEach { e -> ActionChip(e, { goal = e }) }
                }
            }
            if (!state.aiOn) {
                Spacer(Modifier.height(sp.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Running on your phone only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    com.manoj.nexus.designsystem.NexusTextButton("Add AI key", { state.open(Screen.Settings) })
                }
            }
        }

        if (!focus) {
            // 3. Continue
            if (s.ambientSuggestions) Briefing(state)

            // 4. Shortcuts
            val top = remember(state.store.history.size, state.store.bookmarks.size) {
                (state.store.bookmarks.map { hostOf(it.url) to it.url } +
                    state.store.history.take(500).groupBy { hostOf(it.url) }.filterKeys { it.isNotBlank() }
                        .entries.sortedByDescending { it.value.size }.map { it.key to it.value.first().url })
                    .distinctBy { it.first }.filter { it.first.isNotBlank() }.take(8)
            }
            if (top.isNotEmpty()) {
                SectionHeader("Shortcuts")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.sm), maxItemsInEachRow = 4) {
                    top.forEach { (host, url) -> ShortcutTile(host) { state.go(url) } }
                }
            }

            // 5. Tools for the mode
            SectionHeader("For ${s.mode.label.lowercase()}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.sm), maxItemsInEachRow = 2) {
                toolsFor(s.mode).take(4).forEach { t -> ToolCard(t, Modifier.weight(1f)) { state.open(t.screen) } }
            }
        }
        Spacer(Modifier.height(sp.xxl))
    }
}

@Composable
private fun ShortcutTile(host: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(Nexus.radii.md), modifier = Modifier.width(76.dp).semantics { contentDescription = "Open $host" }) {
        Column(Modifier.padding(vertical = Nexus.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(Nexus.radii.pill), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(Nexus.sizes.touchTarget)) {
                Box(contentAlignment = Alignment.Center) { Text(host.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
            }
            Spacer(Modifier.height(Nexus.spacing.xs))
            Text(host.substringBefore('.'), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ToolCard(tool: Tool, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(Nexus.radii.lg), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.heightIn(min = 104.dp)) {
        Column(Modifier.padding(Nexus.spacing.md)) {
            Icon(tool.icon, contentDescription = null, tint = Nexus.extra.aiAccent)
            Spacer(Modifier.height(Nexus.spacing.sm))
            Text(tool.label, style = MaterialTheme.typography.titleSmall)
            Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private data class Tool(val label: String, val icon: ImageVector, val screen: Screen, val description: String = "")

private fun toolsFor(mode: NexusMode): List<Tool> {
    val all = mapOf(
        "agent" to Tool("Task agent", Icons.Filled.TravelExplore, Screen.Agent(), "Plans and researches a goal"),
        "graph" to Tool("Knowledge map", Icons.Filled.AccountTree, Screen.Graph, "How your topics connect"),
        "time" to Tool("Time travel", Icons.Filled.Timeline, Screen.TimeTravel, "Find and restore past research"),
        "work" to Tool("Workspaces", Icons.Filled.Folder, Screen.Workspaces, "Research saved by topic"),
        "sim" to Tool("Future simulator", Icons.Filled.Science, Screen.Simulator, "Compare options over time"),
        "shop" to Tool("Price watch", Icons.Filled.ShoppingCart, Screen.Shopping, "Track product prices"),
        "twin" to Tool("My memory", Icons.Filled.Psychology, Screen.Twin, "What Nexus remembers"),
        "marks" to Tool("Bookmarks", Icons.Filled.Bookmarks, Screen.Bookmarks, "Pages you saved"),
        "clip" to Tool("Clipboard", Icons.Filled.ContentPaste, Screen.Clipboard, "Snippets and links"),
        "learn" to Tool("Learning companion", Icons.Filled.School, Screen.Learn, "Quizzes from any page"),
        "ideas" to Tool("Idea studio", Icons.Filled.Lightbulb, Screen.Agent("Give me fresh ideas inspired by what I've been browsing"), "Ideas from your browsing"),
    )
    val keys = when (mode) {
        NexusMode.Explore -> listOf("agent", "graph", "time", "shop", "marks")
        NexusMode.Work -> listOf("work", "agent", "sim", "time", "clip")
        NexusMode.Personal -> listOf("twin", "marks", "clip", "time", "shop")
        NexusMode.Learn -> listOf("learn", "graph", "agent", "time")
        NexusMode.Creative -> listOf("ideas", "graph", "clip", "work")
    }
    return keys.mapNotNull { all[it] }
}

/** Ambient intelligence: a short daily briefing built only from what is on the phone. */
@Composable
private fun Briefing(state: AppState) {
    val store = state.store
    val items = remember(store.workspaces.size, store.prices.size, store.lastSession.size) {
        buildList {
            if (store.lastSession.isNotEmpty() && state.browser.tabs.all { it.isHome }) {
                add(Triple("Restore ${store.lastSession.size} tabs from last time", Icons.Filled.Restore) { state.browser.openAll(store.lastSession.toList()) })
            }
            store.workspaces.filter { !it.done }.take(2).forEach { w ->
                add(Triple("Resume \"${w.name}\"", Icons.Filled.Folder) { state.open(Screen.WorkspaceDetail(w.id)) })
            }
            store.prices.groupBy { it.url }.values.mapNotNull { recs ->
                if (recs.size < 2) null else {
                    val now = recs[0]; val before = recs[1]
                    if (now.price < before.price) now to before else null
                }
            }.take(2).forEach { (now, before) ->
                add(Triple("Price dropped: ${now.title.take(40)} (${PriceExtractor.format(before.price, now.currency)} to ${PriceExtractor.format(now.price, now.currency)})", Icons.AutoMirrored.Filled.TrendingDown) { state.go(now.url, newTab = true) })
            }
        }
    }
    if (items.isEmpty()) return
    SectionHeader("Continue")
    NexusCard {
        items.forEach { (label, icon, action) ->
            NexusListRow(title = label, icon = icon, onClick = action, trailing = {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            })
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}
