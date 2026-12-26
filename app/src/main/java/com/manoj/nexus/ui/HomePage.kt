package com.manoj.nexus.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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

/** The adaptive home page (feature 14 of the experiments): it changes with the mode and the mood. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomePage(state: AppState) {
    val s = state.settings
    val sp = Nexus.spacing
    var goal by remember { mutableStateOf("") }
    val focus = s.mood == Mood.Focus

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.gutter, vertical = sp.lg)
            .readingWidth(),
    ) {
        Text(greeting(), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text("Don't just browse. Achieve.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(sp.lg))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(sp.sm)) {
            NexusMode.entries.forEach { m -> NexusChip(m.label, selected = s.mode == m, onClick = { s.mode = m }) }
        }
        Text(s.mode.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.xs))

        // Intent engine entry point
        Spacer(Modifier.height(sp.xl))
        NexusCard {
            Text("What do you want to achieve?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(sp.sm))
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                label = { Text("Describe your goal") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (goal.isNotBlank()) state.open(Screen.Agent(goal)) }),
                shape = RoundedCornerShape(Nexus.radii.md),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(sp.md))
            NexusPrimaryButton("Plan it with Nexus", { state.open(Screen.Agent(goal)) }, icon = Icons.Filled.AutoAwesome, enabled = goal.isNotBlank())
            if (!focus) {
                Spacer(Modifier.height(sp.md))
                Text("Try", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(sp.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    EXAMPLES.forEach { e -> ActionChip(e, { goal = e }) }
                }
            }
        }

        if (!state.aiOn && !focus) {
            Spacer(Modifier.height(sp.md))
            InfoBanner(
                "AI features are running on your phone only. Add an AI key in Settings for full plans, summaries and research.",
                actionLabel = "Settings",
                onAction = { state.open(Screen.Settings) },
            )
        }

        if (s.ambientSuggestions && !focus) Briefing(state)

        SectionHeader("Tools for ${s.mode.label}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.sm), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
            toolsFor(s.mode).forEach { (label, icon, screen) -> ActionChip(label, { state.open(screen) }, icon = icon) }
        }

        val top = remember(state.store.history.size) {
            state.store.history.take(500).groupBy { hostOf(it.url) }.filterKeys { it.isNotBlank() }
                .entries.sortedByDescending { it.value.size }.take(6).map { it.key to it.value.first().url }
        }
        if (top.isNotEmpty() && !focus) {
            SectionHeader("Your frequent sites")
            top.forEach { (host, url) -> NexusListRow(title = host, icon = Icons.Filled.History, onClick = { state.go(url) }) }
        }
        Spacer(Modifier.height(sp.xxl))
    }
}

private data class Tool(val label: String, val icon: ImageVector, val screen: Screen)

private fun toolsFor(mode: NexusMode): List<Tool> {
    val all = mapOf(
        "agent" to Tool("Task agent", Icons.Filled.TravelExplore, Screen.Agent()),
        "graph" to Tool("Knowledge map", Icons.Filled.AccountTree, Screen.Graph),
        "time" to Tool("Time travel", Icons.Filled.Timeline, Screen.TimeTravel),
        "work" to Tool("Workspaces", Icons.Filled.Folder, Screen.Workspaces),
        "sim" to Tool("Future simulator", Icons.Filled.Science, Screen.Simulator),
        "shop" to Tool("Price watch", Icons.Filled.ShoppingCart, Screen.Shopping),
        "twin" to Tool("My memory", Icons.Filled.Psychology, Screen.Twin),
        "marks" to Tool("Bookmarks", Icons.Filled.Bookmarks, Screen.Bookmarks),
        "clip" to Tool("Smart clipboard", Icons.Filled.ContentPaste, Screen.Clipboard),
        "learn" to Tool("Learning companion", Icons.Filled.School, Screen.Learn),
        "ideas" to Tool("Idea studio", Icons.Filled.Lightbulb, Screen.Agent("Give me fresh ideas inspired by what I've been browsing")),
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
    SectionHeader("Your briefing")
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
