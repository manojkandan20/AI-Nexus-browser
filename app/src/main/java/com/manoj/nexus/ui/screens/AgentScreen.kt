package com.manoj.nexus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.AgentTask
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
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.glassFill
import com.manoj.nexus.ui.AntState
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import com.manoj.nexus.ui.TrailNode
import com.manoj.nexus.ui.trailDots
import kotlinx.coroutines.ensureActive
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
 * Give Nexus a task. Three moments, one screen: say it, check the plan, follow the trail.
 *
 * Without a connected AI, Nexus makes the plan on the phone and walks through it with you: it opens each search,
 * keeps your place and moves on when you say so. With one, it can also do the research itself.
 * It never signs in, buys, books or messages anyone.
 */
@Composable
fun AgentScreen(state: AppState, initialGoal: String) {
    val saved = state.task
    var goal by remember { mutableStateOf(initialGoal) }
    // Coming from the bar or a page: the person already said what they want, so go straight to the plan.
    val fresh = remember { initialGoal.isNotBlank() && saved?.goal != initialGoal && state.agentJob == null }
    var plan by remember { mutableStateOf(if (fresh && !state.aiOn) IntentEngine.offlinePlan(initialGoal) else null) }
    var planning by remember { mutableStateOf(fresh && state.aiOn) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun makePlan(text: String) {
        val g = text.trim()
        if (g.isEmpty()) return
        goal = g
        if (!state.aiOn) { plan = IntentEngine.offlinePlan(g); state.announce("Plan ready with ${plan?.steps?.size} steps"); return }
        planning = true
        state.scope.launch {
            val result = state.ask(IntentEngine.SYSTEM + " " + guessSpecialist(g).brief + " " + state.twinContext(), g)
            plan = (result as? AiResult.Success)?.let { IntentEngine.parseAiPlan(g, it.text) }?.takeIf { it.steps.isNotEmpty() } ?: IntentEngine.offlinePlan(g)
            planning = false
            state.announce("Plan ready with ${plan?.steps?.size} steps")
        }
    }

    fun research(p: IntentPlan) {
        problem = null
        state.researchGoal = p.goal
        state.ant = AntState.Foraging("Researching: ${p.goal.take(60)}")
        state.agentJob = state.scope.launch {
            val prompt = buildString {
                append("Goal: ${p.goal}\n")
                append("Plan: " + p.steps.joinToString("; ") { it.label } + "\n")
                append("Research this on the web. Give: a short recommendation first, a comparison of the top options as a Markdown list ")
                append("with prices where relevant, what reviews say, risks, and the best sites to continue on. ")
                append("If the goal involves buying or booking, stop at a recommendation and say the person should confirm and pay themselves.")
            }
            val (result, sources) = state.ai.research(guessSpecialist(p.goal).brief + " " + state.twinContext(), prompt)
            ensureActive()  // Stopped while the answer was on its way: drop it.
            state.agentJob = null
            when (result) {
                is AiResult.Success -> {
                    state.researchText = result.text
                    state.researchSources = sources
                    // Still watching: show the result. Browsing elsewhere: say so above the bar instead.
                    if (state.screen is Screen.Agent) { state.ant = AntState.Idle; state.open(Screen.Research) }
                    else state.ant = AntState.Found(if (sources.isEmpty()) "Research done. Tap to read it." else "Research done, from ${sources.size} sites. Tap to read it.", sources)
                    state.announce("Research finished")
                }
                else -> {
                    val why = when (result) { is AiResult.Failure -> result.message; is AiResult.Refused -> result.reason; else -> "No AI is connected." }
                    problem = why
                    state.ant = if (state.screen is Screen.Agent) AntState.Idle else AntState.Found("Research didn't finish. $why", emptyList())
                    state.announce("Research didn't finish")
                }
            }
        }
    }

    fun follow(p: IntentPlan) { state.saveTask(AgentTask.of(p)); state.openStep(0) }

    LaunchedEffect(Unit) { if (fresh && state.aiOn) makePlan(initialGoal) }

    val p = plan
    when {
        state.agentJob != null -> WorkingView(state)
        planning -> PlanningView(state, goal)
        p != null -> PlanView(state, p, problem, onChange = { plan = it }, onRewrite = { plan = null; problem = null }, onFollow = { follow(p) }, onResearch = { research(p) })
        saved != null && saved.goal == goal -> FollowView(state, saved)
        else -> AskView(state, goal, onPlan = { makePlan(it) })
    }
}

/** The shared frame: a title, a scrolling middle, and the main actions in reach at the bottom. */
@Composable
private fun TaskFrame(state: AppState, title: String, actions: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        NexusTopBar(title, onBack = { state.back() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Nexus.spacing.gutter)) {
            content()
            Spacer(Modifier.height(Nexus.spacing.xl))
        }
        Surface(
            color = glassFill(strong = true),
            shape = RoundedCornerShape(topStart = Nexus.radii.xl, topEnd = Nexus.radii.xl),
            border = if (state.settings.highContrast) BorderStroke(2.dp, MaterialTheme.colorScheme.outline) else null,
        ) {
            Column(
                Modifier.navigationBarsPadding().fillMaxWidth().padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
            ) { actions() }
        }
    }
}

/** Amber, because pressing it hands the work to Nexus. */
@Composable
private fun NexusAction(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Nexus.extra.aiAccent, contentColor = Nexus.extra.onAiAccent),
        modifier = Modifier.fillMaxWidth().heightIn(min = Nexus.sizes.action),
    ) { Text(text) }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
private fun AskView(state: AppState, goal: String, onPlan: (String) -> Unit) {
    var text by remember { mutableStateOf(goal) }
    TaskFrame(state, "Give Nexus a task", actions = {
        NexusPrimaryButton("Make a plan", { onPlan(text) }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
    }) {
        Quiet("Say what you want to get done. You check the plan before anything starts.")
        OutlinedTextField(text, { text = it }, label = { Text("Your task") }, minLines = 2, modifier = Modifier.fillMaxWidth().padding(top = Nexus.spacing.md))
        state.task?.let { t ->
            SectionHeader("Carry on")
            NexusListRow(t.goal, supporting = t.status, icon = Icons.Filled.Checklist, onClick = { state.back(); state.open(Screen.Agent(t.goal)) })
        }
        SectionHeader("Try one of these")
        listOf("Plan a three-day family trip under ₹20,000", "Find the best phone under ₹20,000", "Prepare for a design interview").forEach { e ->
            NexusListRow(e, onClick = { onPlan(e) })
        }
    }
}

@Composable
private fun PlanningView(state: AppState, goal: String) {
    TaskFrame(state, "Making a plan", actions = { NexusSecondaryButton("Back", { state.back() }, Modifier.fillMaxWidth()) }) {
        Quiet(goal)
        Spacer(Modifier.height(Nexus.spacing.xl))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            TrailNode(null, amber = true)
            Spacer(Modifier.width(Nexus.spacing.lg))
            Text("Nexus is working out the steps", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Before anything starts: the steps, and exactly what Nexus will and won't do. */
@Composable
private fun PlanView(
    state: AppState, plan: IntentPlan, problem: String?,
    onChange: (IntentPlan) -> Unit, onRewrite: () -> Unit, onFollow: () -> Unit, onResearch: () -> Unit,
) {
    TaskFrame(state, "Check the plan", actions = {
        if (state.aiOn) {
            NexusAction(if (problem == null) "Let Nexus research it" else "Try the research again", onResearch)
            NexusSecondaryButton("Do it step by step myself", onFollow, Modifier.fillMaxWidth())
        } else NexusAction("Start", onFollow)
        NexusTextButton("Change the task", onRewrite, Modifier.fillMaxWidth())
    }) {
        if (problem != null) InfoBanner(problem, icon = Icons.Filled.ErrorOutline, modifier = Modifier.padding(bottom = Nexus.spacing.md))
        Quiet(plan.goal)
        plan.budget?.let { Text("Budget: $it", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Nexus.spacing.xs)) }
        SectionHeader("Steps")
        plan.steps.forEachIndexed { i, s ->
            StepRow(number = i + 1, total = plan.steps.size, title = s.label, line = s.query?.let { "Search: $it" } ?: "", mark = StepMark.Next) {
                if (plan.steps.size > 1) NexusIconButton(Icons.Filled.Close, "Remove step ${i + 1}, ${s.label}", {
                    onChange(plan.copy(steps = plan.steps.filterIndexed { n, _ -> n != i })); state.announce("Step removed")
                })
            }
        }
        if (plan.fromAi && plan.notes.isNotEmpty()) {
            SectionHeader("Good to know")
            plan.notes.forEach { Quiet(it, Modifier.padding(bottom = Nexus.spacing.sm)) }
        }
        SectionHeader("For this task Nexus")
        NexusListRow(
            "Can", icon = Icons.Filled.Check,
            supporting = if (state.aiOn) "Search the web and read what it finds, or open each search for you" else "Open each search for you and keep your place",
        )
        if (state.aiOn) NexusListRow("Sends", icon = Icons.Filled.Upload, supporting = "Your task and this plan to ${state.ai.name}, plus your saved preferences if they are on")
        NexusListRow("Never", icon = Icons.Filled.Block, supporting = "Signs in, books, pays or messages anyone")
        val t = state.task
        if (t != null && !t.finished && t.goal != plan.goal) Quiet("Going step by step replaces the plan you have open: ${t.goal}", Modifier.padding(top = Nexus.spacing.md))
    }
}

/** Research is running. One honest stage, because the app can't see inside it. */
@Composable
private fun WorkingView(state: AppState) {
    TaskFrame(state, "Nexus is researching", actions = {
        NexusSecondaryButton("Keep browsing", { state.toBrowser() }, Modifier.fillMaxWidth())
        NexusTextButton("Stop", { state.stopAgent() }, Modifier.fillMaxWidth())
    }) {
        Quiet(state.researchGoal)
        SectionHeader("Progress")
        StepRow(1, 3, "You checked the plan", "", StepMark.Done)
        StepRow(2, 3, "Searching and reading sites", "This can take a minute or two. You can keep browsing, and a message shows above the bar when it's done.", StepMark.Nexus)
        StepRow(3, 3, "Your turn", "Read what it found, open the sites and decide", StepMark.You)
    }
}

/** The trail: where you are in the plan, with one clear next thing to do. */
@Composable
private fun FollowView(state: AppState, task: AgentTask) {
    var confirmEnd by remember { mutableStateOf(false) }
    TaskFrame(state, if (task.finished) "All done" else "Your plan", actions = {
        if (task.finished) {
            NexusPrimaryButton("Finish", { state.saveTask(null); state.toBrowser(); state.browser.goHome() }, Modifier.fillMaxWidth())
            NexusSecondaryButton("Save it as a workspace", {
                saveWorkspace(state, task.goal, null, state.browser.currentLinks())
                state.announce("Workspace saved with your open pages")
            }, Modifier.fillMaxWidth())
        } else {
            val on = task.current
            NexusPrimaryButton("Open step ${on + 1}", { state.openStep(on) }, Modifier.fillMaxWidth())
            NexusSecondaryButton("Mark step ${on + 1} as done", {
                val after = task.mark(on, true); state.saveTask(after); state.announce(after.status)
            }, Modifier.fillMaxWidth())
            NexusTextButton("End this plan", { confirmEnd = true }, Modifier.fillMaxWidth())
        }
    }) {
        Quiet(task.goal)
        Text(
            task.status,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = Nexus.spacing.sm, bottom = Nexus.spacing.sm),
        )
        task.steps.forEachIndexed { i, s ->
            val mark = when { s.done -> StepMark.Done; i == task.current -> StepMark.Now; else -> StepMark.Next }
            StepRow(i + 1, task.steps.size, s.label, if (s.done) "Done" else "Search: ${s.query}", mark, onClick = { state.openStep(i) }) {
                if (s.done) NexusTextButton("Undo", { state.saveTask(task.mark(i, false)); state.announce("Step ${i + 1} is open again") })
            }
        }
        if (task.finished) Quiet("Finish clears this plan. Save it first if you want to keep the pages you have open.", Modifier.padding(top = Nexus.spacing.md))
    }
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("End this plan?") },
        text = { Text("Your place in the plan is lost. Your tabs stay open.") },
        confirmButton = { NexusTextButton("End plan", { confirmEnd = false; state.saveTask(null); state.back() }) },
        dismissButton = { NexusTextButton("Keep it", { confirmEnd = false }) },
    )
}

private enum class StepMark(val spoken: String) { Done("Done"), Now("Now"), Next("Coming up"), Nexus("Nexus is on this now"), You("Your step") }

/** One step on the trail. The marker, the words and TalkBack all say its state, so colour is never the only sign. */
@Composable
private fun StepRow(number: Int, total: Int, title: String, line: String, mark: StepMark, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open this step", onClick = onClick) else Modifier)
                .trailDots(fromCentre = number == 1, toCentre = number == total)
                .heightIn(min = 72.dp)
                .padding(vertical = Nexus.spacing.sm)
                .semantics(mergeDescendants = true) { stateDescription = "Step $number of $total. ${mark.spoken}" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (mark) {
                StepMark.Done -> TrailNode(Icons.Filled.Check, filled = true)
                StepMark.Nexus -> TrailNode(null, amber = true)
                StepMark.You -> TrailNode(Icons.Filled.Person)
                StepMark.Now -> TrailNode(null, number = number, current = true)
                StepMark.Next -> TrailNode(null, number = number)
            }
            Spacer(Modifier.width(Nexus.spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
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
