package com.manoj.nexus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.Predictor
import com.manoj.nexus.ai.Source
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.designsystem.AiActivity
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.glass
import com.manoj.nexus.ui.AntLane
import com.manoj.nexus.ui.AntState
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import com.manoj.nexus.ui.rememberVoiceInput
import kotlinx.coroutines.launch

/** Lenses reframe one query, so the person picks what kind of answer they want, not which site to visit. */
enum class SearchLens(val label: String, val icon: ImageVector, val instruction: String, val classicSuffix: String) {
    Answer("Answer", Icons.Filled.AutoAwesome, "Answer the question directly first, then the key facts.", ""),
    Explain("Explain", Icons.Filled.Lightbulb, "Explain it simply, as if to a curious beginner, with one example.", " explained"),
    Compare("Compare", Icons.Filled.Compare, "Compare the main options in a short Markdown list with pros, cons and who each suits.", " comparison"),
    Shop("Shop", Icons.Filled.ShoppingCart, "Find the best options to buy, with current prices in India where possible, what reviews say, and the best time to buy. Never buy anything.", " price review"),
    Learn("Learn", Icons.Filled.School, "Give a learning path: what to learn first, good free resources, and a 3-question self-check.", " tutorial"),
    Nearby("Nearby", Icons.Filled.Place, "Suggest what to look for nearby and how to choose, and remind the person to check opening hours on the place's own page.", " near me"),
    Check("Fact-check", Icons.Filled.VerifiedUser, "Fact-check the claim: what's well supported, what's disputed, and the most reliable sources.", " fact check"),
    Latest("Latest", Icons.Filled.NewReleases, "Give the latest news and developments, with dates.", " latest news"),
}

private data class Turn(val question: String, val answer: AiResult?, val sources: List<Source>)

/**
 * Nexus Search, the new way to search.
 *
 * You ask; Nexus answers first, shows the sites it used, and lets you refine with lenses or a follow-up
 * question, like a conversation. Classic results are always one tap away. Without an AI key the same page
 * shows what it can work out on the phone: what kind of search it is, ways to refine it, and matches from
 * your own history and memory.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(state: AppState, initialQuery: String) {
    var query by remember { mutableStateOf(initialQuery) }
    var lens by remember { mutableStateOf(SearchLens.Answer) }
    var followUp by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<Turn>() }
    var busy by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val voice = rememberVoiceInput { spoken -> query = spoken; turns.clear() }

    fun ask(question: String, isFollowUp: Boolean) {
        if (question.isBlank() || busy) return
        if (!state.aiOn) {
            turns.clear(); turns.add(Turn(question, AiResult.NotConfigured, emptyList())); return
        }
        busy = true
        AiActivity.running++
        state.ant = AntState.Foraging("Foraging the web for \"${question.take(50)}\"…")
        val history = if (isFollowUp) turns.joinToString("\n") { "Q: ${it.question}\nA: ${(it.answer as? AiResult.Success)?.text?.take(1500) ?: ""}" } else ""
        if (!isFollowUp) turns.clear()
        state.scope.launch {
            try {
                val (result, sources) = state.ai.research(
                    "You are Nexus Search, the answer engine of a mobile browser. ${lens.instruction} " +
                        "Keep it short and scannable: a direct answer in 1 to 3 sentences, then up to 6 bullets. " +
                        "Cite which sites support what. Say clearly when sources disagree or when you're unsure. ${state.twinContext()}",
                    (if (history.isNotBlank()) "Earlier in this search:\n$history\n\nFollow-up: " else "Question: ") + question,
                )
                turns.add(Turn(question, result, sources))
                state.ant = if (result is AiResult.Success) AntState.Found(
                    if (sources.isEmpty()) "Here's your answer." else "I found ${sources.size} sites. Tap to see them.", sources,
                ) else AntState.Idle
                if (result is AiResult.Success) {
                    state.researchGoal = question; state.researchText = result.text; state.researchSources = sources
                    if (state.settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            } finally {
                busy = false
                AiActivity.running--
            }
        }
    }

    LaunchedEffect(initialQuery) { ask(initialQuery, false) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Nexus Search", onBack = { if (state.ant is AntState.Foraging) state.ant = AntState.Idle; state.back() })
        // Query bar
        Row(Modifier.padding(horizontal = Nexus.spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = { if (voice != null) NexusIconButton(Icons.Filled.Mic, "Ask by voice", voice) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { ask(query, false) }),
                shape = RoundedCornerShape(Nexus.radii.pill),
                modifier = Modifier.weight(1f).semantics { contentDescription = "Search question" },
            )
        }
        // Lenses
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
        ) {
            SearchLens.entries.forEach { l ->
                NexusChip(l.label, lens == l, {
                    lens = l
                    if (state.settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ask(query, false)
                }, icon = l.icon)
            }
        }

        LazyColumn(Modifier.weight(1f).padding(horizontal = Nexus.spacing.gutter)) {
            if (busy && turns.isEmpty()) item { ThinkingCard(lens) }
            turns.forEachIndexed { i, t ->
                item(key = "t$i") { TurnCard(state, t, i > 0) }
            }
            if (busy && turns.isNotEmpty()) item { ThinkingCard(lens) }

            val last = turns.lastOrNull()
            if (last != null && last.answer is AiResult.Success) item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Nexus.spacing.sm)) {
                    OutlinedTextField(
                        followUp, { followUp = it },
                        label = { Text("Ask a follow-up") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { ask(followUp, true); followUp = "" }),
                        modifier = Modifier.weight(1f),
                    )
                    NexusIconButton(Icons.AutoMirrored.Filled.Send, "Send follow-up", { ask(followUp, true); followUp = "" }, enabled = followUp.isNotBlank() && !busy)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusSecondaryButton("Save as workspace", {
                        saveWorkspace(state, query, null, last.sources.map { SavedLink(it.url, it.title) })
                        state.announce("Saved to a workspace")
                    }, icon = Icons.Filled.Folder)
                    NexusSecondaryButton("Plan it with the agent", { state.open(Screen.Agent(query)) }, icon = Icons.Filled.AutoAwesome)
                }
            }

            // On-device understanding: always shown, so the page is useful even without AI.
            item { LocalInsights(state, query) { refined -> query = refined; ask(refined, false) } }
            item {
                SectionHeader("Classic results")
                val q = query + lens.classicSuffix
                NexusListRow("${state.settings.searchEngine.label} results for \"${q.take(40)}\"", icon = Icons.Filled.Search, onClick = { state.go(state.browser.searchUrl(q), newTab = true) })
                NexusListRow("Wikipedia", supporting = "Encyclopedia articles", icon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = { state.go("https://en.m.wikipedia.org/w/index.php?search=" + java.net.URLEncoder.encode(query, "UTF-8"), newTab = true) })
                NexusListRow("YouTube", supporting = "Videos", icon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = { state.go("https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode(query, "UTF-8"), newTab = true) })
                if (lens == SearchLens.Nearby) NexusListRow("Maps", supporting = "Places near you", icon = Icons.Filled.Place,
                    onClick = { state.go("https://www.google.com/maps/search/" + java.net.URLEncoder.encode(query, "UTF-8"), newTab = true) })
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
        AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled && state.settings.reduceMotionOverride)
    }
}

@Composable
private fun ThinkingCard(lens: SearchLens) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Nexus.spacing.sm)
            .glass(RoundedCornerShape(Nexus.radii.lg))
            .padding(Nexus.spacing.lg)
            .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "Nexus is searching" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(Nexus.sizes.icon), color = Nexus.extra.aiAccent)
            Spacer(Modifier.width(Nexus.spacing.md))
            Text("Searching the web with the ${lens.label.lowercase()} lens…", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TurnCard(state: AppState, t: Turn, followUp: Boolean) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(Nexus.motion.duration(300))) + slideInVertically(tween(Nexus.motion.duration(300))) { it / 6 },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = Nexus.spacing.sm)
                .glass(RoundedCornerShape(Nexus.radii.lg))
                .padding(Nexus.spacing.lg),
        ) {
            Text(if (followUp) "Follow-up: ${t.question}" else t.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(Nexus.spacing.sm))
            when (val a = t.answer) {
                is AiResult.Success -> {
                    Text("Answer from ${state.ai.name}, using ${t.sources.size} sources. Check anything important.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    SelectionContainer { RichText(a.text) }
                    if (t.sources.isNotEmpty()) {
                        Spacer(Modifier.height(Nexus.spacing.md))
                        Text("Sources", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = Nexus.spacing.xs), horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                            t.sources.take(8).forEachIndexed { i, src -> SourceChip(i + 1, src) { state.go(src.url, newTab = true) } }
                        }
                    }
                    Spacer(Modifier.height(Nexus.spacing.md))
                    val report = remember(t) { com.manoj.nexus.ai.ConfidenceMeter.assess(t.question, a.text, t.sources.map { it.url }, t.sources.map { it.title }, java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }
                    ConfidenceCard(report, compact = true)
                }
                AiResult.NotConfigured -> InfoBanner(
                    if (state.settings.aiConfigured) "Answers are paused because sending page text is off." else "Answers need your Anthropic API key. Until then, here's what I can work out on your phone.",
                    actionLabel = "Connect AI", onAction = { state.open(Screen.Settings) },
                )
                null -> {}
                else -> AiOutputStatic(state, a)
            }
        }
    }
}

/** Reuses the shared error and refusal views. */
@Composable
private fun AiOutputStatic(state: AppState, r: AiResult) {
    val task = rememberAiTask()
    LaunchedEffect(r) { task.show(r) }
    AiOutput(state, task)
}

@Composable
private fun SourceChip(n: Int, src: Source, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Nexus.radii.md),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.width(180.dp).semantics { contentDescription = "Source $n: ${src.title}, ${hostOf(src.url)}. Opens in a new tab." },
    ) {
        Column(Modifier.padding(Nexus.spacing.md)) {
            Text("$n · ${hostOf(src.url)}", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(src.title.ifBlank { src.url }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What the phone can work out with no network call: the kind of search, refinements, and your own past finds. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalInsights(state: AppState, query: String, onRefine: (String) -> Unit) {
    val words = remember(query) { TextTools.words(query).filter { it.length > 2 } }
    val topic = remember(query) { Predictor.topicOf(query, "", query) }
    val refinements = remember(query) { refinementsFor(query) }
    val fromHistory = remember(query, state.store.history.size) {
        state.store.history.filter { h -> words.any { h.title.contains(it, true) } }.distinctBy { it.url }.take(4)
    }
    val fromMemory = remember(query, state.store.memory.size) { state.store.memory.filter { m -> words.any { m.text.contains(it, true) } }.take(3) }

    SectionHeader("Refine")
    if (topic != Predictor.Topic.General) {
        Text("This looks like a ${topic.name.lowercase()} search.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Nexus.spacing.sm))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        refinements.forEach { r -> com.manoj.nexus.designsystem.ActionChip(r, { onRefine(r) }) }
    }
    if (fromHistory.isNotEmpty()) {
        SectionHeader("You've seen this before")
        fromHistory.forEach { h -> NexusListRow(h.title, supporting = hostOf(h.url) + " · " + timeAgo(h.time), icon = Icons.Filled.History, onClick = { state.go(h.url, newTab = true) }) }
    }
    if (fromMemory.isNotEmpty()) {
        SectionHeader("From your memory")
        fromMemory.forEach { m -> NexusListRow(m.text, supporting = m.kind.label, icon = Icons.Filled.Psychology, onClick = m.sourceUrl?.let { u -> { state.go(u, newTab = true) } }) }
    }
}

/** Ways to take a search further, worded from the query itself, so they read as natural follow-ups. */
fun refinementsFor(query: String): List<String> {
    val q = query.trim().trimEnd('?', '.', '!')
    if (q.isBlank()) return emptyList()
    val lower = q.lowercase()
    val question = Regex("^(how|what|why|when|where|who|which|is|are|can|does|do|should)\\b").containsMatchIn(lower)
    val shopping = Regex("\\b(best|buy|price|cheap|budget|under|vs|review|deal)\\b").containsMatchIn(lower)
    val place = Regex("\\b(trip|travel|visit|hotel|near|restaurant|places)\\b").containsMatchIn(lower)
    return when {
        shopping -> listOf("$q reviews", "$q under ₹30,000", "$q pros and cons", "Is it worth waiting for a sale on $q?", "$q problems to watch for")
        place -> listOf("$q itinerary", "$q on a budget", "Best time for $q", "$q with family", "$q hidden gems")
        question -> {
            val subject = lower.replace(Regex("^(how|what|why|when|where|who|which|is|are|can|does|do|should)( (does|do|is|are|can|to|the|a))*\\s+"), "")
                .replace(Regex("\\s+(work|works|mean|means)$"), "").trim().ifBlank { q }
            listOf("$q, explained simply", "$q step by step", "$q with a real example", "Common myths about $subject", "Latest on $subject")
        }
        else -> listOf("What is $q?", "$q for beginners", "$q pros and cons", "$q vs alternatives", "Latest news on $q")
    }
}
