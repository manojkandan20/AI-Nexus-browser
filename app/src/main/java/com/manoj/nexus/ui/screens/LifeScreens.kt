package com.manoj.nexus.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.Handoff
import com.manoj.nexus.ai.IntentNavigator
import com.manoj.nexus.ai.WhatIfLab
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.BudgetLine
import com.manoj.nexus.data.CheckItem
import com.manoj.nexus.data.Goal
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.designsystem.*
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen

/* -------------------------------------------------------------------------------------------------
 * Information architecture of the AI Life Workspace. One source of truth, used by the home page,
 * the menu and the All modules hub, so a module is always found under the same name and group.
 * ----------------------------------------------------------------------------------------------- */

data class Module(val title: String, val line: String, val icon: ImageVector, val screen: Screen)
data class ModuleGroup(val title: String, val modules: List<Module>)

val MODULE_GROUPS = listOf(
    ModuleGroup("Achieve", listOf(
        Module("Goal manager", "Goals that last across sessions, with progress", Icons.Filled.Flag, Screen.Goals),
        Module("Skills", "Teach a workflow once, run it again", Icons.Filled.AccountTree, Screen.Skills),
        Module("Focus guardian", "Stay on one objective, park distractions", Icons.Filled.CenterFocusStrong, Screen.Focus),
    )),
    ModuleGroup("Research", listOf(
        Module("Research investigator", "Plan, sources, evidence, contradictions, report", Icons.Filled.TravelExplore, Screen.Investigator()),
        Module("Nexus Search", "Answers first, with sources and lenses", Icons.Filled.Search, Screen.Search("")),
        Module("Visual canvas", "Images, notes and links understood together", Icons.Filled.Dashboard, Screen.Canvases),
        Module("Change intelligence", "Watch pages and learn what changed", Icons.Filled.NotificationsActive, Screen.Watches),
    )),
    ModuleGroup("Decide", listOf(
        Module("Decision lab", "What-if scenarios with sliders", Icons.Filled.Science, Screen.DecisionLab(0)),
        Module("Future simulator", "Cost of owning something over years", Icons.Filled.Timeline, Screen.DecisionLab(1)),
        Module("Confidence meter", "How far to trust an answer, and why", Icons.Filled.Speed, Screen.DecisionLab(2)),
    )),
    ModuleGroup("Know", listOf(
        Module("Opportunity radar", "Jobs, grants, events and trends for your goals", Icons.Filled.Radar, Screen.Radar),
        Module("Knowledge universe", "Your topics and how they connect", Icons.Filled.Hub, Screen.Graph),
        Module("Time machine", "Research journeys you can replay", Icons.Filled.History, Screen.Journeys),
        Module("Learning journey", "Paths, quizzes and knowledge gaps", Icons.Filled.School, Screen.Paths),
        Module("Digital twin", "What Nexus knows about you, on your terms", Icons.Filled.Person, Screen.Twin),
    )),
    ModuleGroup("Together", listOf(
        Module("Collaboration room", "Notes, votes, actions and decisions", Icons.Filled.Groups, Screen.Rooms),
        Module("Continue on another device", "Hand a task over to another phone or tablet", Icons.Filled.Devices, Screen.Handoff()),
    )),
    ModuleGroup("Comfort", listOf(
        Module("Accessibility companion", "Reading, density and guidance that fit you", Icons.Filled.AccessibilityNew, Screen.Access),
        Module("Smart form navigator", "Understand a form before you fill it", Icons.AutoMirrored.Filled.Assignment, Screen.FormGuide),
        Module("Adaptive page", "Reshape the page for your goal", Icons.Filled.AutoFixHigh, Screen.Reader()),
    )),
)

/** The eight flagship modules on the home page, in the order of the product vision. */
val FLAGSHIP: List<Module> by lazy {
    val all = MODULE_GROUPS.flatMap { it.modules }.associateBy { it.title }
    listOf("Goal manager", "Research investigator", "Knowledge universe", "Decision lab", "Opportunity radar", "Digital twin", "Collaboration room", "Time machine").mapNotNull { all[it] }
}

@Composable
fun ModulesScreen(state: AppState) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("All modules", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item { Text("Beyond browsing. From intent to achievement.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            MODULE_GROUPS.forEach { g ->
                item { SectionHeader(g.title) }
                items(g.modules, key = { g.title + it.title }) { m -> NexusListRow(m.title, supporting = m.line, icon = m.icon, onClick = { state.open(m.screen) }) }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 1. AI Intent Navigator: goals
// ------------------------------------------------------------------------------------------------

/** Creates a goal workspace from a sentence, using the template that fits it. Returns its id. */
fun createGoal(state: AppState, title: String): Long {
    val t = IntentNavigator.template(title)
    val now = System.currentTimeMillis()
    val g = Goal(NexusStore.newId(), title.trim().replaceFirstChar { it.uppercase() }, t.category.label, t.sections,
        t.checklist.map { CheckItem(it) }, t.budgetLines.map { BudgetLine(it) }, "", emptyList(), now, now)
    state.life.saveGoal(g)
    return g.id
}

@Composable
fun GoalsScreen(state: AppState) {
    var newGoal by remember { mutableStateOf("") }
    val goals = state.life.goals
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Goal manager", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Say what you want to achieve. Nexus builds a workspace that stays with you across sessions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Nexus.spacing.sm))
                OutlinedTextField(newGoal, { newGoal = it }, label = { Text("I want to…") }, placeholder = { Text("start a vegetarian restaurant in Chennai") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusPrimaryButton("Create goal workspace", { val id = createGoal(state, newGoal); newGoal = ""; state.open(Screen.GoalDetail(id)) }, icon = Icons.Filled.Flag, enabled = newGoal.isNotBlank())
            }
            val active = goals.filter { !it.archived }
            val done = goals.filter { it.archived }
            if (active.isEmpty()) item { EmptyState("No goals yet", "Try \"Find a senior UX role in Bangalore\" or \"Plan a trip to Goa\".") }
            if (active.isNotEmpty()) item { SectionHeader("Active goals") }
            items(active, key = { it.id }) { g -> GoalRow(state, g) }
            if (done.isNotEmpty()) item { SectionHeader("Achieved") }
            items(done, key = { it.id }) { g -> GoalRow(state, g) }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

@Composable
fun GoalRow(state: AppState, g: Goal) {
    NexusCard(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs), onClick = { state.open(Screen.GoalDetail(g.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${g.area} · ${g.checklist.count { it.done }} of ${g.checklist.size} steps · ${timeAgo(g.lastActive)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${g.progress}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(Nexus.spacing.sm))
        LinearProgressIndicator(progress = { g.progress / 100f }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "${g.progress} percent done" })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalDetailScreen(state: AppState, id: Long) {
    val g = state.life.goals.firstOrNull { it.id == id }
    if (g == null) { EmptyState("Goal not found", "It may have been deleted."); return }
    var tab by remember(id) { mutableIntStateOf(0) }
    var notes by remember(id) { mutableStateOf(g.notes) }
    var newStep by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val task = rememberAiTask()
    fun save(update: Goal) = state.life.saveGoal(update.copy(notes = notes, lastActive = System.currentTimeMillis()))
    val tabs = listOf("Overview", "Checklist", "Research", "Budget", "Notes")

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar(g.title, onBack = { save(g); state.back() }) {
            NexusIconButton(Icons.Filled.Devices, "Continue on another device", { save(g); state.open(Screen.Handoff()) ; state.pendingHandoffGoal = g.id })
            NexusIconButton(Icons.Filled.Delete, "Delete goal", { confirmDelete = true })
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = Nexus.spacing.gutter, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
            tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            when (tab) {
                0 -> item {
                    Spacer(Modifier.height(Nexus.spacing.md))
                    ScoreMeter("Progress", g.progress, words = { "${g.checklist.count { it.done }} of ${g.checklist.size} steps" })
                    val next = g.checklist.firstOrNull { !it.done }
                    if (next != null) InfoBanner("Next step: ${next.text}", icon = Icons.Filled.Flag, actionLabel = "Mark done", onAction = {
                        save(g.copy(checklist = g.checklist.map { if (it === next) it.copy(done = true) else it }))
                        state.announce("Done: ${next.text}")
                    }) else if (g.checklist.isNotEmpty()) InfoBanner("Every step is done. Nice work!", icon = Icons.Filled.Celebration)
                    SectionHeader("Workspace")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        g.sections.forEach { s -> ActionChip(s, { save(g); state.open(Screen.Search("${g.title}: $s")) }) }
                    }
                    SectionHeader("Move it forward")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusSecondaryButton("Plan with the agent", { save(g); state.open(Screen.Agent(g.title)) }, icon = Icons.Filled.AutoAwesome)
                        NexusSecondaryButton("Investigate", { save(g); state.open(Screen.Investigator(g.title)) }, icon = Icons.Filled.TravelExplore)
                        NexusSecondaryButton("What-if lab", { save(g); state.open(Screen.DecisionLab(0)) }, icon = Icons.Filled.Science)
                        NexusSecondaryButton("Find opportunities", { save(g); state.life.addInterest(g.title); state.open(Screen.Radar) }, icon = Icons.Filled.Radar)
                    }
                    SectionHeader("Suggest the next steps")
                    NexusTextButton("Ask Nexus for a step-by-step plan", {
                        task.run {
                            state.ask("You are a planning coach inside a browser. Give 5 to 8 concrete next steps as a Markdown checklist, each under 12 words. ${state.twinContext()}",
                                "Goal: ${g.title}\nDone so far: ${g.checklist.filter { it.done }.joinToString { it.text }}\nStill open: ${g.checklist.filter { !it.done }.joinToString { it.text }}\nNotes: $notes")
                        }
                    })
                    AiOutput(state, task, busyLabel = "Planning…")
                    val ai = task.result as? com.manoj.nexus.ai.AiResult.Success
                    if (ai != null) NexusTextButton("Add these steps to the checklist", {
                        val steps = ai.text.lines().map { it.trim().removePrefix("- [ ]").removePrefix("-").removePrefix("*").trim() }.filter { it.length in 3..120 }
                        save(g.copy(checklist = g.checklist + steps.filter { s -> g.checklist.none { it.text.equals(s, true) } }.map { CheckItem(it) }))
                        state.announce("Added ${steps.size} steps")
                    })
                }
                1 -> {
                    items(g.checklist.size) { i ->
                        val c = g.checklist[i]
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = Nexus.sizes.touchTarget)) {
                            Checkbox(c.done, { d -> save(g.copy(checklist = g.checklist.toMutableList().also { it[i] = c.copy(done = d) })) })
                            Text(c.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            NexusIconButton(Icons.Filled.Close, "Remove ${c.text}", { save(g.copy(checklist = g.checklist.toMutableList().also { it.removeAt(i) })) })
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(newStep, { newStep = it }, label = { Text("Add a step") }, singleLine = true, modifier = Modifier.weight(1f))
                            NexusIconButton(Icons.Filled.Add, "Add step", { save(g.copy(checklist = g.checklist + CheckItem(newStep.trim()))); newStep = "" }, enabled = newStep.isNotBlank())
                        }
                    }
                }
                2 -> {
                    item {
                        Spacer(Modifier.height(Nexus.spacing.sm))
                        NexusSecondaryButton("Add my open tabs", { save(g.copy(links = (g.links + state.browser.currentLinks()).distinctBy { it.url })); state.announce("Tabs added") }, icon = Icons.Filled.Add)
                        if (g.links.isNotEmpty()) NexusTextButton("Open all ${g.links.size} pages", { save(g); state.browser.openAll(g.links); state.toBrowser() })
                        if (g.links.isEmpty()) EmptyState("No pages yet", "Research a section from the Overview, then add your open tabs here.")
                    }
                    items(g.links, key = { it.url }) { l ->
                        NexusListRow(l.title.ifBlank { l.url }, supporting = hostOf(l.url), icon = Icons.Filled.Language, onClick = { save(g); state.go(l.url, newTab = true) },
                            trailing = { NexusIconButton(Icons.Filled.Close, "Remove ${l.title}", { save(g.copy(links = g.links - l)) }) })
                    }
                }
                3 -> item {
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    g.budget.forEachIndexed { i, b ->
                        var v by remember(id, i) { mutableStateOf(if (b.amount == 0.0) "" else b.amount.toLong().toString()) }
                        OutlinedTextField(v, { s -> v = s.filter(Char::isDigit); save(g.copy(budget = g.budget.toMutableList().also { it[i] = b.copy(amount = v.toDoubleOrNull() ?: 0.0) })) },
                            label = { Text(b.label) }, prefix = { Text("₹") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    }
                    var line by remember { mutableStateOf("") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(line, { line = it }, label = { Text("Add a budget line") }, singleLine = true, modifier = Modifier.weight(1f))
                        NexusIconButton(Icons.Filled.Add, "Add budget line", { save(g.copy(budget = g.budget + BudgetLine(line.trim()))); line = "" }, enabled = line.isNotBlank())
                    }
                    val total = g.budget.sumOf { it.amount }
                    SectionHeader("Total")
                    Text(WhatIfLab.money(total), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (total > 0) NexusTextButton("Test it in the what-if lab", { save(g); state.whatIfInvestment = total; state.open(Screen.DecisionLab(0)) })
                }
                else -> item {
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    OutlinedTextField(notes, { notes = it }, minLines = 8, label = { Text("Decisions, ideas, contacts") }, modifier = Modifier.fillMaxWidth())
                    NexusTextButton("Save notes", { save(g); state.announce("Notes saved") })
                    ToggleRow("Achieved", g.archived, { save(g.copy(archived = it)) }, supporting = "Moves the goal to Achieved and off your home page.")
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this goal?") },
        text = { Text("\"${g.title}\", its checklist, budget and notes will be deleted. Pages stay in your history.") },
        confirmButton = { NexusTextButton("Delete", { state.life.deleteGoal(g); confirmDelete = false; state.back() }) },
        dismissButton = { NexusTextButton("Cancel", { confirmDelete = false }) },
    )
}

// ------------------------------------------------------------------------------------------------
// 20. Cross-device continuity
// ------------------------------------------------------------------------------------------------

fun goalHandoff(g: Goal): String = Handoff.encode(buildList {
    add("type" to "goal"); add("title" to g.title); add("area" to g.area)
    add("sections" to g.sections.joinToString("|"))
    add("checklist" to g.checklist.joinToString("|") { (if (it.done) "x:" else "o:") + it.text.replace("|", "/") })
    add("budget" to g.budget.joinToString("|") { it.label.replace("|", "/") + "=" + it.amount.toLong() })
    add("notes" to g.notes)
    g.links.forEach { add("link" to it.url + " " + it.title) }
})

fun importHandoff(state: AppState, text: String): Goal? {
    val f = Handoff.decode(text) ?: return null
    fun one(k: String) = f.firstOrNull { it.first == k }?.second ?: ""
    if (one("type") != "goal") return null
    val now = System.currentTimeMillis()
    val g = Goal(
        NexusStore.newId(), one("title").ifBlank { "Imported goal" }, one("area"), one("sections").split('|').filter { it.isNotBlank() },
        one("checklist").split('|').filter { it.length > 2 }.map { CheckItem(it.substring(2), it.startsWith("x:")) },
        one("budget").split('|').filter { '=' in it }.map { BudgetLine(it.substringBefore('='), it.substringAfter('=').toDoubleOrNull() ?: 0.0) },
        one("notes"),
        f.filter { it.first == "link" }.map { SavedLink(it.second.substringBefore(' '), it.second.substringAfter(' ', "")) }.filter { it.url.startsWith("http") },
        now, now,
    )
    state.life.saveGoal(g)
    return g
}

@Composable
fun HandoffScreen(state: AppState, incoming: String) {
    var pasted by remember { mutableStateOf(incoming) }
    var message by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(state.pendingHandoffGoal) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Continue on another device", onBack = { state.pendingHandoffGoal = null; state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                InfoBanner("Hand-off moves the whole task (checklist, budget, notes and pages), not just tabs. It goes through an app you choose, like Messages or email. Nothing is uploaded by Nexus.")
                SectionHeader("Send a goal")
            }
            items(state.life.goals.filter { !it.archived }, key = { it.id }) { g ->
                NexusListRow(g.title, supporting = "${g.progress}% · ${g.links.size} pages", icon = if (chosen == g.id) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked, onClick = { chosen = g.id })
            }
            item {
                val g = state.life.goals.firstOrNull { it.id == chosen }
                NexusPrimaryButton("Share \"${g?.title?.take(24) ?: "a goal"}\"", {
                    val text = "Continue this in AI Nexus: share it to the app, or paste it into Continue on another device.\n\n" + goalHandoff(g!!)
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send the task").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }, icon = Icons.Filled.Share, enabled = g != null)
                if (state.life.goals.isEmpty()) Text("Create a goal first in the Goal manager.", style = MaterialTheme.typography.bodySmall)
                SectionHeader("Receive a task")
                OutlinedTextField(pasted, { pasted = it }, label = { Text("Paste what you were sent") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                NexusSecondaryButton("Import", {
                    val g = importHandoff(state, pasted)
                    message = if (g == null) "That doesn't look like a Nexus hand-off." else "Imported \"${g.title}\"."
                    state.announce(message)
                    if (g != null) state.open(Screen.GoalDetail(g.id))
                }, icon = Icons.Filled.Download, enabled = pasted.isNotBlank())
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.sm).semantics { liveRegion = LiveRegionMode.Polite })
                Text("Live sync across signed-in devices needs a Nexus account and server, which this version doesn't have yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.lg))
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}
