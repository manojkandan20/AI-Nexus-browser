package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.IntentEngine
import com.manoj.nexus.ai.IntentPlan
import com.manoj.nexus.ai.PageInfo
import com.manoj.nexus.ai.TrustAnalyzer
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.data.Workspace
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AntLane
import com.manoj.nexus.ui.AntState
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import kotlinx.coroutines.launch

/** Specialist agents from the recommended architecture. Each is a focused instruction set. */
enum class Specialist(val label: String, val brief: String) {
    Research("Research", "You are a research agent. Compare several reliable sources and say where they disagree."),
    Shopping("Shopping", "You are a shopping agent. Compare specifications, real owner reviews, current prices and price history. Suggest alternatives and the best time to buy. Never buy anything."),
    Learning("Learning", "You are a learning agent. Find the clearest beginner-to-expert resources and propose a learning path."),
    Productivity("Productivity", "You are a productivity agent. Turn the goal into a concrete plan with tasks, owners and dates where relevant."),
    Creative("Creative", "You are a creative agent. Generate original, varied ideas and say what inspired each one."),
}

/**
 * Intent Engine (1) + Autonomous Task Agent (6) + Multi-agent team.
 * The agent plans, researches and recommends. It never buys, books or contacts anyone:
 * those steps stay with the person, who opens the sites and decides.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentScreen(state: AppState, initialGoal: String) {
    var goal by remember { mutableStateOf(initialGoal) }
    var plan by remember { mutableStateOf<IntentPlan?>(null) }
    var specialist by remember { mutableStateOf(guessSpecialist(initialGoal)) }
    var planning by remember { mutableStateOf(false) }

    fun makePlan() {
        if (goal.isBlank()) return
        planning = true
        state.ant = AntState.Foraging("Planning: ${goal.take(60)}")
        state.scope.launch {
            val result = state.ask(IntentEngine.SYSTEM + " " + specialist.brief + " " + state.twinContext(), goal)
            plan = (result as? AiResult.Success)?.let { IntentEngine.parseAiPlan(goal, it.text) } ?: IntentEngine.offlinePlan(goal)
            planning = false
            state.ant = AntState.Found("I made a ${plan?.steps?.size ?: 0}-step plan.", emptyList())
            state.announce("Plan ready with ${plan?.steps?.size ?: 0} steps")
        }
    }

    fun research() {
        val p = plan
        state.researchGoal = goal
        state.ant = AntState.Foraging("Searching the web for \"${goal.take(50)}\"…")
        state.scope.launch {
            val prompt = buildString {
                append("Goal: $goal\n")
                if (p != null) append("Plan: " + p.steps.joinToString("; ") { it.label } + "\n")
                append("Research this on the web. Give: a short recommendation first, a comparison of the top options as a Markdown list ")
                append("with prices where relevant, what reviews say, risks, and the best sites to continue on. ")
                append("If the goal involves buying or booking, stop at a recommendation and say the person should confirm and pay themselves.")
            }
            val (result, sources) = state.ai.research(specialist.brief + " " + state.twinContext(), prompt)
            when (result) {
                is AiResult.Success -> {
                    state.researchText = result.text
                    state.researchSources = sources
                    val msg = if (sources.isEmpty()) "Research done. Tap to read it." else "Found ${sources.size} useful sites. Tap to see the best ones."
                    state.ant = AntState.Found(msg, sources)
                }
                AiResult.NotConfigured -> {
                    // Without AI the ant opens the plan's searches so the person can research them.
                    val steps = (p ?: IntentEngine.offlinePlan(goal)).steps
                    steps.forEachIndexed { i, s -> s.query?.let { q -> state.browser.newTab(state.browser.searchUrl(q), background = i > 0) } }
                    state.researchText = "No AI key, so I opened ${steps.size} searches as tabs for you to look through. Save the best pages to this workspace from the assistant's Save tab."
                    state.researchSources = emptyList()
                    saveWorkspace(state, goal, p, emptyList())
                    state.ant = AntState.Found("Opened ${steps.size} searches as tabs.", emptyList())
                }
                is AiResult.Refused -> state.ant = AntState.Found(result.reason, emptyList())
                is AiResult.Failure -> state.ant = AntState.Found(result.message, emptyList())
            }
            state.announce("Research finished")
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Task agent", onBack = { state.back() })
        LazyColumn(Modifier.weight(1f).padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(goal, { goal = it }, label = { Text("Your goal") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                SectionHeader("Who should work on it")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    Specialist.entries.forEach { sp -> NexusChip(sp.label, sp == specialist, { specialist = sp }) }
                }
                Spacer(Modifier.height(Nexus.spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusPrimaryButton(if (plan == null) "Make a plan" else "Plan again", { makePlan() }, icon = Icons.Filled.AutoAwesome, enabled = goal.isNotBlank() && !planning)
                    NexusSecondaryButton("Research for me", { research() }, icon = Icons.Filled.TravelExplore, enabled = goal.isNotBlank() && state.ant !is AntState.Foraging)
                }
                Spacer(Modifier.height(Nexus.spacing.md))
                InfoBanner("Nexus researches and recommends. It never buys, books or messages anyone; you confirm and pay yourself.", icon = Icons.Filled.Gavel)
                if (!state.aiOn) {
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    InfoBanner("Without an AI key the plan is made on your phone and research opens searches as tabs.", actionLabel = "Add key", onAction = { state.open(Screen.Settings) })
                }
            }
            val p = plan
            if (p != null) {
                item {
                    SectionHeader(if (p.fromAi) "Plan" else "Plan (made on your phone)")
                    Text(p.summary, style = MaterialTheme.typography.bodyLarge)
                    p.budget?.let { Text("Budget: $it", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.sm)) }
                }
                items(p.steps.withIndex().toList(), key = { "s" + it.index }) { (i, s) ->
                    NexusListRow(
                        title = "${i + 1}. ${s.label}",
                        supporting = s.query,
                        icon = Icons.Filled.Search,
                        onClick = { s.query?.let { state.go(state.browser.searchUrl(it), newTab = true) } },
                    )
                }
                if (p.notes.isNotEmpty()) item {
                    NexusCard {
                        Text("Notes", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                        p.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.xs)) }
                    }
                }
                item {
                    Spacer(Modifier.height(Nexus.spacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusSecondaryButton("Open all as tabs", {
                            p.steps.forEachIndexed { i, s -> s.query?.let { q -> state.browser.newTab(state.browser.searchUrl(q), background = i > 0) } }
                            state.toBrowser()
                        }, icon = Icons.AutoMirrored.Filled.OpenInNew)
                        NexusSecondaryButton("Save workspace", { saveWorkspace(state, goal, p, emptyList()); state.announce("Workspace saved") }, icon = Icons.Filled.Folder)
                    }
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
        AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled && state.settings.reduceMotionOverride)
    }
}

private fun guessSpecialist(goal: String): Specialist {
    val g = goal.lowercase()
    return when {
        listOf("buy", "price", "phone", "laptop", "under ₹", "cheapest", "deal").any { g.contains(it) } -> Specialist.Shopping
        listOf("learn", "course", "understand", "study").any { g.contains(it) } -> Specialist.Learning
        listOf("idea", "design", "creative", "inspired").any { g.contains(it) } -> Specialist.Creative
        listOf("meeting", "report", "presentation", "project", "organise", "organize").any { g.contains(it) } -> Specialist.Productivity
        else -> Specialist.Research
    }
}

fun saveWorkspace(state: AppState, goal: String, plan: IntentPlan?, links: List<SavedLink>) {
    val name = goal.take(48).ifBlank { "Research" }
    val existing = state.store.workspaces.firstOrNull { it.goal == goal }
    val notes = buildString {
        plan?.let { append(it.summary); it.budget?.let { b -> append("\nBudget: $b") }; it.notes.forEach { n -> append("\n• $n") } }
    }
    state.store.upsertWorkspace(
        (existing ?: Workspace(NexusStore.newId(), name, goal, emptyList(), "", System.currentTimeMillis())).let { w ->
            w.copy(links = (w.links + links).distinctBy { it.url }, notes = if (notes.isNotBlank()) notes else w.notes)
        },
    )
}

/** What the ant brought back, plus the Research Detective across open tabs. */
@Composable
fun ResearchResultsScreen(state: AppState) {
    val task = rememberAiTask()
    val pages: List<PageInfo> = state.browser.tabs.mapNotNull { it.page }
    val conflicts = remember(pages) { TrustAnalyzer.conflicts(pages) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Research", onBack = { state.ant = AntState.Idle; state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            if (state.researchText.isNotBlank()) item {
                SectionHeader(state.researchGoal.ifBlank { "Latest research" })
                RichText(state.researchText)
                Text("AI research can be wrong or out of date. Check prices and details on the site before you decide.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.sm))
            }
            if (state.researchSources.isNotEmpty()) {
                item {
                    SectionHeader("Best sites the ant found")
                    NexusSecondaryButton("Save all to a workspace", {
                        saveWorkspace(state, state.researchGoal, null, state.researchSources.map { SavedLink(it.url, it.title) })
                        state.announce("Saved ${state.researchSources.size} sites")
                    }, icon = Icons.Filled.Folder)
                }
                items(state.researchSources, key = { it.url }) { s ->
                    NexusListRow(s.title.ifBlank { s.url }, supporting = hostOf(s.url), icon = Icons.AutoMirrored.Filled.OpenInNew, onClick = { state.go(s.url, newTab = true) })
                }
            }
            item {
                SectionHeader("Research detective")
                Text("Checks your open tabs for statements that disagree.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (pages.size < 2) EmptyState("Open two or more pages", "Then I can compare them for contradictions.")
            }
            items(conflicts) { c ->
                NexusCard(modifier = Modifier.padding(vertical = Nexus.spacing.xs)) {
                    Text("Possible conflict about ${c.topic}", style = MaterialTheme.typography.titleSmall)
                    Text("${c.a.first}: \"${c.a.second.take(220)}\"", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.xs))
                    Text("${c.b.first}: \"${c.b.second.take(220)}\"", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.xs))
                }
            }
            if (pages.size >= 2) item {
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusPrimaryButton("Compare my tabs with AI", {
                    task.run {
                        state.ask(
                            "You compare several web pages. Find where they agree, where they contradict each other, and which source seems most reliable and why. Short Markdown.",
                            pages.take(6).joinToString("\n\n=====\n\n") { "Site: ${it.host}\nTitle: ${it.title}\n${clip(it.text, 8000)}" },
                        )
                    }
                }, icon = Icons.Filled.AutoAwesome)
                AiOutput(state, task, busyLabel = "Comparing your tabs…")
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}
