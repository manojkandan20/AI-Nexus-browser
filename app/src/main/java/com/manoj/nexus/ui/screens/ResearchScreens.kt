package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.ChangeIntel
import com.manoj.nexus.ai.ClaimKind
import com.manoj.nexus.ai.ConfidenceMeter
import com.manoj.nexus.ai.FormField
import com.manoj.nexus.ai.FormNavigator
import com.manoj.nexus.ai.Investigator
import com.manoj.nexus.ai.JourneyBuilder
import com.manoj.nexus.ai.OpportunityKind
import com.manoj.nexus.ai.OpportunityRadar
import com.manoj.nexus.ai.Source
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.TrustAnalyzer
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.browser.PageScripts
import com.manoj.nexus.data.CheckItem
import com.manoj.nexus.data.FormDraft
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.data.Watch
import com.manoj.nexus.designsystem.*
import com.manoj.nexus.ui.AntLane
import com.manoj.nexus.ui.AntState
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

// ------------------------------------------------------------------------------------------------
// 9. AI Research Investigator
// ------------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestigatorScreen(state: AppState, initial: String) {
    var question by remember { mutableStateOf(initial) }
    val plan = remember(question) { Investigator.plan(question.ifBlank { "your topic" }) }
    var report by remember { mutableStateOf<AiResult?>(null) }
    var sources by remember { mutableStateOf<List<Source>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val open = state.browser.tabs.mapNotNull { it.page }.filter { it.text.length > 200 }

    fun run() {
        if (question.isBlank() || busy) return
        if (!state.aiOn) { report = AiResult.NotConfigured; return }
        busy = true; AiActivity.running++
        state.ant = AntState.Foraging("Investigating \"${question.take(40)}\"…")
        state.scope.launch {
            try {
                val (r, s) = state.ai.research(
                    "You are a professional research analyst working inside a browser. Investigate thoroughly with web search. " +
                        "Answer in Markdown with these headings exactly: Research plan, Sources, Evidence, Contradictions, Missing information, Report, Conclusions. " +
                        "In Evidence, label each point as Fact, Opinion, Advertising or Unverified. Cite sources by site name. " +
                        "Say plainly when evidence is weak. ${state.twinContext()}",
                    "Question: $question\nSub-questions to cover:\n" + plan.subQuestions.joinToString("\n") { "- $it" },
                )
                report = r; sources = s
                state.ant = if (r is AiResult.Success) AntState.Found("Investigation done with ${s.size} sources.", s) else AntState.Idle
                if (r is AiResult.Success) { state.researchGoal = question; state.researchText = r.text; state.researchSources = s }
            } finally { busy = false; AiActivity.running-- }
        }
    }

    // Coming from the home box with a question, the investigation starts straight away.
    LaunchedEffect(initial) { if (initial.isNotBlank() && state.aiOn) run() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Research investigator", onBack = { state.back() })
        LazyColumn(Modifier.weight(1f).padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(question, { question = it; report = null }, label = { Text("What should I investigate?") }, placeholder = { Text("The best AI browser innovations") }, modifier = Modifier.fillMaxWidth())
                SectionHeader("1. Research plan")
                plan.subQuestions.forEachIndexed { i, q -> Text("${i + 1}. $q", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                Spacer(Modifier.height(Nexus.spacing.md))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusPrimaryButton("Investigate with AI", { run() }, icon = Icons.Filled.TravelExplore, enabled = question.isNotBlank() && !busy)
                    NexusSecondaryButton("Open a search for each question", {
                        plan.subQuestions.forEach { state.browser.newTab(state.browser.searchUrl(it), background = true) }
                        state.announce("Opened ${plan.subQuestions.size} searches as tabs. Open a few results, then come back to analyse them.")
                    }, icon = Icons.AutoMirrored.Filled.OpenInNew)
                }
                if (busy) Row(Modifier.padding(vertical = Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(Nexus.sizes.icon)); Spacer(Modifier.width(Nexus.spacing.sm)); Text("Collecting and comparing sources…")
                }
            }
            when (val r = report) {
                is AiResult.Success -> item {
                    SectionHeader("Report")
                    RichText(r.text)
                    if (sources.isNotEmpty()) {
                        SectionHeader("Sources · ${sources.size}")
                        sources.forEachIndexed { i, s -> NexusListRow("${i + 1}. ${s.title}", supporting = hostOf(s.url), icon = Icons.Filled.Language, onClick = { state.go(s.url, newTab = true) }) }
                    }
                    SectionHeader("Confidence")
                    ConfidenceCard(ConfidenceMeter.assess(question, r.text, sources.map { it.url }, sources.map { it.title }, Calendar.getInstance().get(Calendar.YEAR)))
                    ClaimBreakdown(Investigator.claims(listOf("Report" to r.text), 12))
                    SaveAsGoal(state, question, sources.map { SavedLink(it.url, it.title) }, r.text.take(4000))
                }
                null -> {}
                else -> item { AiOutputFor(state, r) }
            }
            item {
                SectionHeader("Analyse my open tabs · ${open.size}")
                if (open.isEmpty()) Text("Open some pages, then come back. This works without AI.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    val claims = remember(open.size) { Investigator.claims(open.map { it.host to it.text }, 4) }
                    val conflicts = remember(open.size) { TrustAnalyzer.conflicts(open) }
                    val clashes = remember(open.size) { ConfidenceMeter.numberClashes(open.map { it.text.take(8000) }) }
                    val gaps = remember(open.size, question) { Investigator.gaps(plan, open.joinToString(" ") { it.text }) }
                    ClaimBreakdown(claims)
                    Text("Contradictions", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() })
                    if (conflicts.isEmpty() && clashes.isEmpty()) Text("No clear disagreements found.", style = MaterialTheme.typography.bodyMedium)
                    conflicts.forEach { c -> Text("• ${c.topic}: ${hostOf(c.a.first)} says \"${c.a.second.take(90)}\", ${hostOf(c.b.first)} says \"${c.b.second.take(90)}\"", style = MaterialTheme.typography.bodyMedium) }
                    clashes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Missing information", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() })
                    if (gaps.isEmpty()) Text("Every planned question has some coverage.", style = MaterialTheme.typography.bodyMedium)
                    gaps.forEach { g -> Row(verticalAlignment = Alignment.CenterVertically) { Text("• $g", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)); NexusTextButton("Search", { state.go(g, newTab = true) }) } }
                    SaveAsGoal(state, question.ifBlank { "Research" }, open.map { SavedLink(it.url, it.title) }, "")
                }
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
        AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled && state.settings.reduceMotionOverride)
    }
}

@Composable
private fun AiOutputFor(state: AppState, r: AiResult) {
    val task = rememberAiTask()
    LaunchedEffect(r) { task.show(r) }
    AiOutput(state, task)
}

@Composable
private fun ClaimBreakdown(claims: List<com.manoj.nexus.ai.Claim>) {
    if (claims.isEmpty()) return
    Text("Facts, opinions and claims", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() })
    val counts = claims.groupingBy { it.kind }.eachCount()
    Text(ClaimKind.entries.joinToString(" · ") { "${it.label} ${counts[it] ?: 0}" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    claims.take(10).forEach { c ->
        Row(Modifier.padding(vertical = 3.dp).semantics(mergeDescendants = true) {}) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(Nexus.radii.sm), color = when (c.kind) {
                ClaimKind.Fact -> MaterialTheme.colorScheme.primaryContainer
                ClaimKind.Opinion -> MaterialTheme.colorScheme.secondaryContainer
                ClaimKind.Advert -> MaterialTheme.colorScheme.errorContainer
                ClaimKind.Unverified -> MaterialTheme.colorScheme.surfaceVariant
            }) { Text(c.kind.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
            Spacer(Modifier.width(Nexus.spacing.sm))
            Text(c.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun SaveAsGoal(state: AppState, title: String, links: List<SavedLink>, notes: String) {
    NexusTextButton("Save to a goal workspace", {
        val existing = state.life.goals.firstOrNull { it.title.equals(title, true) }
        val id = existing?.id ?: createGoal(state, title)
        val g = state.life.goals.first { it.id == id }
        state.life.saveGoal(g.copy(links = (g.links + links).distinctBy { it.url }, notes = listOf(g.notes, notes).filter { it.isNotBlank() }.joinToString("\n\n"), lastActive = System.currentTimeMillis()))
        state.announce("Saved to \"${g.title}\"")
        state.open(Screen.GoalDetail(id))
    })
}

// ------------------------------------------------------------------------------------------------
// 3. Digital Time Machine and 10. Browsing Replay
// ------------------------------------------------------------------------------------------------

@Composable
fun JourneysScreen(state: AppState) {
    var q by remember { mutableStateOf("") }
    val all = remember(state.store.history.size) { JourneyBuilder.journeys(state.store.history.toList()) }
    val shown = remember(q, all) { if (q.isBlank()) all else JourneyBuilder.search(state.store.history.toList(), q, System.currentTimeMillis()) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Time machine", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.History, "Page versions", { state.open(Screen.TimeTravel) })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(q, { q = it }, label = { Text("Ask your past research") }, placeholder = { Text("restaurant equipment three months ago") }, singleLine = true, leadingIcon = { Icon(Icons.Filled.Search, null) }, modifier = Modifier.fillMaxWidth())
                Text("Each journey is one research session: what you wanted, what you looked at, and what you kept. Tap one to replay it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Nexus.spacing.sm))
                if (shown.isEmpty()) EmptyState(if (q.isBlank()) "No journeys yet" else "Nothing matched", if (q.isBlank()) "Browse for a while and your research journeys appear here." else "Try fewer words, or a different time like \"last month\".")
            }
            items(shown.take(80), key = { it.sessionId }) { j ->
                NexusListRow(j.topic.replaceFirstChar { it.uppercase() }, supporting = "${dateTime(j.start)} · ${j.pages.size} pages · ${minutes(j.end - j.start)}", icon = Icons.Filled.Route, onClick = { state.open(Screen.Replay(j.sessionId)) })
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

private fun minutes(ms: Long) = (ms / 60_000).let { if (it < 1) "under a minute" else "$it min" }
private fun dateTime(ms: Long) = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(ms))

@Composable
fun ReplayScreen(state: AppState, sessionId: Long) {
    val j = remember(sessionId) { JourneyBuilder.journeys(state.store.history.filter { it.sessionId == sessionId }).firstOrNull() }
    if (j == null) { EmptyState("Journey not found", "Its history may have been cleared."); return }
    val kept = remember(sessionId) {
        (state.store.bookmarks.map { it.url } + state.life.goals.flatMap { g -> g.links.map { it.url } } + state.store.workspaces.flatMap { w -> w.links.map { it.url } }).toSet()
    }
    val open = remember(sessionId) {
        state.life.goals.filter { g -> j.keywords.any { k -> g.title.lowercase().contains(k) } }.flatMap { g -> g.checklist.filter { !it.done }.map { "${g.title}: ${it.text}" } }.take(6)
    }
    val replay = remember(sessionId) { JourneyBuilder.replay(j, kept, open) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Replay", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text(dateTime(j.start), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StoryStep("You wanted", replay.wanted, Icons.Filled.Flag)
                StoryStep("You explored", replay.explored.take(8).joinToString(", ").ifBlank { "—" }, Icons.Filled.Explore)
                Text("You kept", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() })
                if (replay.shortlisted.isEmpty()) Text("Nothing stood out in this session.", style = MaterialTheme.typography.bodyMedium)
            }
            items(replay.shortlisted, key = { "k" + it.url }) { s -> NexusListRow(s.title, supporting = "${hostOf(s.url)} · ${s.seconds / 60} min ${s.seconds % 60} s", icon = Icons.Filled.Star, onClick = { state.go(s.url, newTab = true) }) }
            item { Text("You moved on from", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() }) }
            items(replay.rejected.take(12), key = { "r" + it.first.url }) { (s, why) -> NexusListRow(s.title, supporting = why, icon = Icons.Filled.DoNotDisturbOn, onClick = { state.go(s.url, newTab = true) }) }
            item {
                Text("Still open", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Nexus.spacing.md).semantics { heading() })
                if (replay.incomplete.isEmpty()) Text("No unfinished steps linked to this journey.", style = MaterialTheme.typography.bodyMedium)
                replay.incomplete.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                Spacer(Modifier.height(Nexus.spacing.md))
                NexusPrimaryButton("Resume: reopen kept pages", { state.browser.openAll(replay.shortlisted.ifEmpty { j.pages.takeLast(5).map { com.manoj.nexus.ai.ReplayStep(it.title, it.url, 0) } }.map { SavedLink(it.url, it.title) }); state.toBrowser() }, icon = Icons.Filled.Restore)
                SaveAsGoal(state, replay.wanted.replaceFirstChar { it.uppercase() }, replay.shortlisted.map { SavedLink(it.url, it.title) }, "Replayed from ${dateTime(j.start)}")
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

@Composable
private fun StoryStep(label: String, text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.padding(top = Nexus.spacing.md).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Nexus.spacing.sm))
        Column {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 8. AI Opportunity Radar
// ------------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarScreen(state: AppState) {
    var add by remember { mutableStateOf("") }
    var kinds by remember { mutableStateOf(OpportunityKind.entries.toSet()) }
    val task = rememberAiTask()
    val interests = (state.life.interests + state.life.goals.filter { !it.archived }.map { it.title } +
        listOf(state.life.twin.work, state.life.twin.learning).filter { it.isNotBlank() }).distinctBy { it.lowercase() }
    val ops = remember(interests, kinds) { OpportunityRadar.scan(interests, kinds) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Opportunity radar", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("The radar watches the interests and goals you choose, and only looks when you open it or tap Scan.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SectionHeader("What to watch")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    state.life.interests.forEach { i -> InputChip(selected = true, onClick = { state.life.removeInterest(i) }, label = { Text(i) }, trailingIcon = { Icon(Icons.Filled.Close, "Stop watching $i", Modifier.size(16.dp)) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(add, { add = it }, label = { Text("Add an interest") }, placeholder = { Text("AI in healthcare") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Add interest", { state.life.addInterest(add); add = "" }, enabled = add.isNotBlank())
                }
                SectionHeader("Kinds")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    OpportunityKind.entries.forEach { k -> NexusChip(k.label, k in kinds, { kinds = if (k in kinds) kinds - k else kinds + k }) }
                }
                Spacer(Modifier.height(Nexus.spacing.md))
                NexusPrimaryButton("Scan now with AI", {
                    task.run {
                        state.ai.research(
                            "You are an opportunity scout. Find current, real opportunities (with dates and the organisation) for each interest. Group by interest. For each: what it is, deadline or date, why it fits, and the source. Only list things you found in search results. ${state.twinContext()}",
                            "Interests: ${interests.joinToString("; ")}\nKinds: ${kinds.joinToString { it.label }}\nThe person is in India.",
                        ).first
                    }
                }, icon = Icons.Filled.Radar, enabled = interests.isNotEmpty())
                AiOutput(state, task, busyLabel = "Scanning…")
                if (interests.isEmpty()) EmptyState("Nothing to watch yet", "Add an interest or create a goal, and the radar suggests where to look.")
                else SectionHeader("Where to look · ${ops.size}")
            }
            items(ops, key = { it.interest + it.kind }) { o ->
                NexusListRow("${o.kind.label}: ${o.interest}", supporting = o.why, icon = Icons.Filled.Radar, onClick = { state.open(Screen.Search(o.query)) })
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 15. Website Change Intelligence
// ------------------------------------------------------------------------------------------------

/** Reads a page's text without showing it, for watches. Scripts don't run, so it's the server's HTML text. */
suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
    runCatching {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AINexus/0.5")
        c.inputStream.bufferedReader().use { it.readText().take(800_000) }.let(::htmlToText)
    }.getOrNull()
}

fun htmlToText(html: String): String = html
    .replace(Regex("(?is)<(script|style|noscript|svg)[^>]*>.*?</\\1>"), " ")
    .replace(Regex("(?i)<br\\s*/?>|</(p|div|li|h[1-6]|tr)>"), "\n")
    .replace(Regex("<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&#8377;", "₹")
    .lines().map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotBlank() }.joinToString("\n")

/** Checks one watch and stores what changed. Returns the report, or null if the page couldn't be read. */
suspend fun checkWatch(state: AppState, w: Watch): com.manoj.nexus.ai.ChangeReport? {
    val now = fetchText(w.url) ?: return null
    val r = ChangeIntel.compare(w.lastText, now, w.focus)
    state.life.saveWatch(w.copy(lastText = now, lastChecked = System.currentTimeMillis(),
        lastChange = if (r.changed) "${r.headline}. ${r.why} ${r.action}" else w.lastChange, lastChangeKind = if (r.changed) r.kind else w.lastChangeKind))
    return r
}

@Composable
fun WatchesScreen(state: AppState) {
    val page = state.browser.active?.page
    var focus by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<Map<Long, com.manoj.nexus.ai.ChangeReport>>(emptyMap()) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Change intelligence", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Refresh, "Check all now", {
                checking = true
                state.scope.launch {
                    val out = mutableMapOf<Long, com.manoj.nexus.ai.ChangeReport>()
                    state.life.watches.toList().forEach { w -> checkWatch(state, w)?.let { out[w.id] = it } }
                    latest = out; checking = false
                    val n = out.values.count { it.changed }
                    state.announce(if (n == 0) "No changes" else "$n page${if (n == 1) "" else "s"} changed")
                }
            }, enabled = !checking && state.life.watches.isNotEmpty())
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Watch a price, a job post, a policy or an announcement. When it changes, Nexus explains what changed, why it matters and what you might do.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (page != null && state.life.watches.none { it.url == page.url }) {
                    SectionHeader("Watch this page")
                    Text(page.title, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(focus, { focus = it }, label = { Text("Only watch the part about… (optional)") }, placeholder = { Text("price, salary, refund") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    NexusPrimaryButton("Start watching", {
                        val w = Watch(NexusStore.newId(), page.url, page.title, focus.trim(), "", 0)
                        state.life.saveWatch(w); focus = ""
                        state.scope.launch { checkWatch(state, w) }
                        state.announce("Watching ${page.title}")
                    }, icon = Icons.Filled.NotificationsActive)
                }
                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.sm))
                SectionHeader("Watching · ${state.life.watches.size}")
                if (state.life.watches.isEmpty()) EmptyState("Nothing watched yet", "Open a page, then come here and tap Start watching.")
            }
            items(state.life.watches, key = { it.id }) { w ->
                val r = latest[w.id]
                NexusCard(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs), onClick = { state.go(w.url, newTab = true) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(w.title.ifBlank { w.url }, style = MaterialTheme.typography.titleSmall)
                            Text(hostOf(w.url) + (if (w.focus.isNotBlank()) " · ${w.focus}" else "") + " · checked ${if (w.lastChecked == 0L) "not yet" else timeAgo(w.lastChecked)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NexusIconButton(Icons.Filled.Delete, "Stop watching ${w.title}", { state.life.deleteWatch(w) })
                    }
                    if (r != null && r.changed) {
                        Text(r.headline, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
                        Text("${r.why} ${r.action}", style = MaterialTheme.typography.bodyMedium)
                        r.added.take(3).forEach { Text("+ $it", style = MaterialTheme.typography.bodySmall, color = Nexus.extra.success) }
                        r.removed.take(3).forEach { Text("− $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    } else if (r != null) Text("No change since last check.", style = MaterialTheme.typography.bodySmall)
                    else if (w.lastChange.isNotBlank()) Text("Last change: ${w.lastChange}", style = MaterialTheme.typography.bodySmall)
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 14. AI Smart Form Navigator
// ------------------------------------------------------------------------------------------------

@Composable
fun FormGuideScreen(state: AppState) {
    val tab = state.browser.active
    var fields by remember { mutableStateOf<List<FormField>?>(null) }
    var stepIndex by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf(false) }
    val url = tab?.url.orEmpty()
    val answers = remember(url) { mutableStateMapOf<String, String>().also { m -> state.life.drafts.firstOrNull { it.url == url }?.values?.let { m.putAll(it) } } }
    val task = rememberAiTask()
    LaunchedEffect(url) {
        if (tab == null || tab.isHome) { fields = emptyList(); return@LaunchedEffect }
        state.browser.runJs(PageScripts.FORM_FIELDS) { raw ->
            val text = runCatching { org.json.JSONTokener(raw).nextValue() as? String ?: "" }.getOrDefault("")
            fields = FormNavigator.parse(text)
        }
    }
    fun saveProgress(g: com.manoj.nexus.ai.FormGuide) {
        val safe = answers.filterKeys { k -> g.sensitive.none { it.id == k } }.filterValues { it.isNotBlank() }
        state.life.saveDraft(FormDraft(url, safe, System.currentTimeMillis()))
    }
    fun put(id: String, v: String) = state.browser.runJs(PageScripts.fillField(id, v))

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Smart form navigator", onBack = { state.back() })
        val fs = fields
        when {
            fs == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            fs.isEmpty() -> EmptyState("No form on this page", "Open a page with a form, like an application or sign-up page, then open the navigator from Nexus or the menu.")
            else -> {
                val g = remember(fs) { FormNavigator.guide(fs) }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
                    item {
                        NexusCard(Modifier.fillMaxWidth()) {
                            Text("${fs.size} fields in ${g.steps.size} steps · about ${g.minutes} min", style = MaterialTheme.typography.titleSmall)
                            if (g.documents.isNotEmpty()) Text("Keep ready: ${g.documents.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                            if (g.missingRequired.isNotEmpty()) Text("${g.missingRequired.size} required fields are still empty.", style = MaterialTheme.typography.bodyMedium)
                            if (g.sensitive.isNotEmpty()) Text("You type ${g.sensitive.size} private fields (like passwords or ID numbers) yourself. Nexus never reads or saves them.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(Nexus.spacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.xs)) {
                            g.steps.forEachIndexed { i, s -> NexusChip("${i + 1}. ${s.title}", !preview && i == stepIndex, { preview = false; stepIndex = i }) }
                        }
                    }
                    if (!preview) {
                        val step = g.steps.getOrNull(stepIndex)
                        if (step != null) {
                            item { SectionHeader("Step ${stepIndex + 1} of ${g.steps.size}: ${step.title}") }
                            items(step.fields, key = { it.id }) { f ->
                                val sensitive = f in g.sensitive
                                Column(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.sm)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(f.label.ifBlank { f.id } + if (f.required) " *" else "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        NexusIconButton(Icons.Filled.Visibility, "Show ${f.label} on the page", { state.browser.runJs(PageScripts.highlightField(f.id)) })
                                    }
                                    Text(FormNavigator.explain(f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (sensitive) Text("Private: type this on the page yourself.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    else if (f.type == "file") Text("Choose the file on the page.", style = MaterialTheme.typography.bodySmall)
                                    else if (f.type == "checkbox") Text("Read the box's text on the page and tick it yourself if it's true for you.", style = MaterialTheme.typography.bodySmall)
                                    else {
                                        OutlinedTextField(answers[f.id] ?: f.value, { answers[f.id] = it }, singleLine = f.type != "textarea", label = { Text("Your answer") }, modifier = Modifier.fillMaxWidth())
                                        NexusTextButton("Put in the page", { put(f.id, answers[f.id] ?: ""); saveProgress(g); state.announce("Filled ${f.label}") }, enabled = !(answers[f.id] ?: "").isBlank())
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                                    if (stepIndex > 0) NexusSecondaryButton("Back", { saveProgress(g); stepIndex-- })
                                    if (stepIndex < g.steps.lastIndex) NexusPrimaryButton("Next step", { saveProgress(g); stepIndex++ })
                                    else NexusPrimaryButton("Preview answers", { saveProgress(g); preview = true })
                                }
                                NexusTextButton("Explain these fields in simple words", {
                                    task.run { state.ask("Explain each form field in one plain sentence for someone who finds forms confusing. Translate jargon. Never ask for or repeat passwords or ID numbers.", step.fields.joinToString("\n") { "- ${it.label} (${it.type})" }) }
                                })
                                AiOutput(state, task)
                            }
                        }
                    } else item {
                        SectionHeader("Preview before you submit")
                        val filled = fs.filter { it !in g.sensitive && !(answers[it.id] ?: "").isBlank() }
                        filled.forEach { f -> Text("${f.label}: ${answers[f.id]}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                        if (filled.isEmpty()) Text("No answers yet.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(Nexus.spacing.sm))
                        NexusPrimaryButton("Put all ${filled.size} answers in the page", { filled.forEach { put(it.id, answers[it.id]!!) }; saveProgress(g); state.announce("Filled ${filled.size} fields. Check the page, then submit it yourself."); state.toBrowser() }, enabled = filled.isNotEmpty())
                        Text("Nexus never submits forms. Check everything on the page, then submit it yourself.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.sm))
                        NexusTextButton("Delete saved answers for this form", { state.life.deleteDraft(url); answers.clear() })
                    }
                    item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
                }
            }
        }
    }
}

@Suppress("unused") private val keepCheck = CheckItem("")
@Suppress("unused") private fun unusedTextTools() = TextTools.words("")
