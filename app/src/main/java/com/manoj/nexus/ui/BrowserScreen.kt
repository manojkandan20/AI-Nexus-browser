package com.manoj.nexus.ui

import android.content.Intent
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import com.manoj.nexus.designsystem.AiActivity
import com.manoj.nexus.designsystem.LocalAiActive
import com.manoj.nexus.designsystem.glass
import com.manoj.nexus.designsystem.glassFill
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import com.manoj.nexus.ai.IntentEngine
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.ui.screens.AssistantSheet
import com.manoj.nexus.ui.screens.LensSheet
import com.manoj.nexus.ui.screens.MenuSheet
import com.manoj.nexus.ui.screens.ModeMoodSheet

@Composable
fun BrowserScreen(state: AppState) {
    val browser = state.browser
    val tab = browser.active
    val focus = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val voice = rememberVoiceInput { spoken -> query = spoken; focus.clearFocus(); submit(state, spoken) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Omnibox(
            state = state,
            editing = editing,
            query = query,
            onQuery = { query = it },
            onEditing = { e ->
                editing = e
                if (e) query = tab?.url ?: ""
            },
            onSubmit = { text -> focus.clearFocus(); editing = false; submit(state, text) },
            onVoice = voice,
        )
        if (tab != null && tab.loading) {
            LinearProgressIndicator(
                progress = { tab.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Nexus.sizes.progressHeight)
                    .semantics { contentDescription = "Loading ${tab.progress} percent" },
            )
        } else if (AiActivity.running > 0 || state.ant is AntState.Foraging) {
            // Nexus is thinking: an AI-coloured working bar, announced once.
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Nexus.sizes.progressHeight)
                    .semantics { contentDescription = "Nexus is working" },
                color = Nexus.extra.aiAccent,
                trackColor = AiViolet.copy(alpha = 0.25f),
            )
        } else Spacer(Modifier.height(Nexus.sizes.progressHeight))

        if (state.showFind) FindBar(state)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                editing -> SuggestionList(state, query, onPick = { focus.clearFocus(); editing = false; submit(state, it) })
                tab == null || tab.isHome -> HomePage(state)
                else -> key(tab.id) {
                    AndroidView(
                        factory = { ctx ->
                            browser.webViewFor(tab, ctx).also { (it.parent as? ViewGroup)?.removeView(it) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val showNext = state.settings.mood != Mood.Focus && state.settings.predictiveNavigation &&
            tab != null && !tab.isHome && !editing && state.predictions.isNotEmpty()
        if (showNext) PredictionRow(state)
        AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled && state.settings.reduceMotionOverride)
        BottomBar(state)
    }

    if (state.showAssistant) AssistantSheet(state)
    if (state.showMenu) MenuSheet(state)
    if (state.showModePicker) ModeMoodSheet(state)
    browser.longPress?.let { LensSheet(state, it) }
}

/** Address bar input: a goal opens the agent, anything else is a URL or a search. */
fun submit(state: AppState, text: String) {
    val t = text.trim()
    if (t.isEmpty()) return
    when {
        IntentEngine.looksLikeGoal(t) -> state.open(Screen.Agent(t))
        // Answer-first search: a question or keywords open Nexus Search instead of a results page.
        state.settings.answerFirst && isQuery(t) -> state.open(Screen.Search(t))
        else -> state.go(t)
    }
}

/** True when the text is a search, not an address. */
fun isQuery(t: String): Boolean {
    val s = t.trim()
    if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("about:")) return false
    if (!s.contains(' ') && android.util.Patterns.WEB_URL.matcher(s).matches()) return false
    return true
}

@Composable
private fun Omnibox(
    state: AppState,
    editing: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onEditing: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
    onVoice: (() -> Unit)?,
) {
    val tab = state.browser.active
    val focusRequester = remember { FocusRequester() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Nexus.spacing.sm, vertical = Nexus.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val secure = tab?.secure == true
        if (!editing && tab != null && !tab.isHome) {
            // Security is shown with an icon AND a word, never colour alone.
            Icon(
                if (secure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                contentDescription = null,
                tint = if (secure) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = Nexus.spacing.sm).size(Nexus.sizes.iconSm),
            )
        }
        val display = when {
            editing -> query
            tab == null || tab.isHome -> ""
            else -> hostOf(tab.url).ifBlank { tab.url }
        }
        TextField(
            value = display,
            onValueChange = onQuery,
            singleLine = true,
            placeholder = { Text("Search, type a site, or describe a goal", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            leadingIcon = if (editing || tab?.isHome != false) ({ Icon(Icons.Filled.Search, contentDescription = null) }) else null,
            supportingText = null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { onSubmit(query) }),
            shape = RoundedCornerShape(Nexus.radii.pill),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedContainerColor = glassFill(),
                focusedContainerColor = glassFill(strong = true),
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Nexus.sizes.omniboxHeight)
                .then(
                    // AI working: the address bar gets the AI gradient rim.
                    if (LocalAiActive.current) Modifier.border(2.dp, Brush.linearGradient(listOf(Nexus.extra.aiAccent, MaterialTheme.colorScheme.primary, AiViolet)), RoundedCornerShape(Nexus.radii.pill))
                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(Nexus.radii.pill)),
                )
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused != editing) onEditing(it.isFocused) }
                .semantics {
                    contentDescription = "Address and search"
                    if (!editing && tab != null && !tab.isHome) stateDescription = (if (secure) "Secure. " else "Not secure. ") + display
                },
        )
        if (editing && onVoice != null) NexusIconButton(Icons.Filled.Mic, "Search by voice", onVoice)
        if (!editing && tab != null && !tab.isHome) {
            if (tab.loading) NexusIconButton(Icons.Filled.Close, "Stop loading", { state.browser.stop() })
            else NexusIconButton(Icons.Filled.Refresh, "Reload page", { state.browser.reload() })
        }
    }
}

@Composable
private fun SuggestionList(state: AppState, query: String, onPick: (String) -> Unit) {
    val q = query.trim()
    val goal = IntentEngine.looksLikeGoal(q)
    val history = remember(q) {
        if (q.length < 2) state.store.history.distinctBy { it.url }.take(6)
        else state.store.history.filter { it.title.contains(q, true) || it.url.contains(q, true) }.distinctBy { it.url }.take(6)
    }
    val marks = remember(q) { state.store.bookmarks.filter { q.length >= 2 && (it.title.contains(q, true) || it.url.contains(q, true)) }.take(4) }
    LazyColumn(Modifier.fillMaxSize()) {
        if (q.isNotEmpty()) {
            item {
                SuggestionRow(
                    icon = if (goal) Icons.Filled.AutoAwesome else Icons.Filled.Search,
                    title = if (goal) "Ask Nexus to do this" else "Search for \"$q\"",
                    subtitle = if (goal) q else state.settings.searchEngine.label,
                    onClick = { onPick(q) },
                )
            }
            if (!goal && q.contains(' ')) item {
                SuggestionRow(Icons.Filled.TravelExplore, "Research this with the agent", q) { state.open(Screen.Agent(q)) }
            }
        }
        items(marks, key = { "b" + it.url }) { b -> SuggestionRow(Icons.Filled.Star, b.title, b.url) { onPick(b.url) } }
        items(history, key = { "h" + it.url + it.time }) { h -> SuggestionRow(Icons.Filled.History, h.title, h.url) { onPick(h.url) } }
    }
}

@Composable
private fun SuggestionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    com.manoj.nexus.designsystem.NexusListRow(title = title, supporting = subtitle, icon = icon, onClick = onClick)
}

@Composable
private fun PredictionRow(state: AppState) {
    var open by remember { mutableStateOf(true) }
    Surface(color = glassFill()) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Nexus.spacing.lg)) {
                Text("Next steps", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                NexusIconButton(
                    if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    if (open) "Hide next steps" else "Show next steps",
                    { open = !open },
                )
            }
            if (open) Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = Nexus.spacing.lg, end = Nexus.spacing.lg, bottom = Nexus.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
            ) {
                state.predictions.forEach { s ->
                    ActionChip(s.label, onClick = {
                        when {
                            s.url != null -> state.go(s.url, newTab = true)
                            s.query != null -> state.go(state.browser.searchUrl(s.query), newTab = true)
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun FindBar(state: AppState) {
    var q by remember { mutableStateOf("") }
    val (current, total) = state.browser.findMatches
    Row(
        Modifier
            .fillMaxWidth()
            .background(glassFill(strong = true))
            .padding(horizontal = Nexus.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = q,
            onValueChange = { q = it; state.browser.find(it) },
            singleLine = true,
            placeholder = { Text("Find in page") },
            modifier = Modifier.weight(1f).semantics { contentDescription = "Find in page" },
        )
        Text(
            if (q.isBlank()) "" else "$current of $total",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = Nexus.spacing.sm).semantics { stateDescription = "$current of $total matches" },
        )
        NexusIconButton(Icons.Filled.KeyboardArrowUp, "Previous match", { state.browser.findNext(false) })
        NexusIconButton(Icons.Filled.KeyboardArrowDown, "Next match", { state.browser.findNext(true) })
        NexusIconButton(Icons.Filled.Close, "Close find", { state.showFind = false; state.browser.find("") })
    }
}

/**
 * Toolbar, five slots in a fixed order (IA: primary navigation):
 * Back · Home · Nexus (AI, centre, emphasised) · Tabs · Menu.
 * Forward and page actions live in the menu's "This page" group.
 */
@Composable
private fun BottomBar(state: AppState) {
    val tab = state.browser.active
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun step(by: Int) {
        val tabs = state.browser.tabs
        val i = tabs.indexOf(tab)
        if (tabs.size < 2 || i < 0) return
        val next = tabs[(i + by + tabs.size) % tabs.size]
        state.browser.switchTo(next)
        if (state.settings.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        state.announce("Tab ${tabs.indexOf(next) + 1} of ${tabs.size}: ${next.title.ifBlank { "New tab" }}")
    }
    var drag by remember { mutableStateOf(0f) }
    val voiceAsk = rememberVoiceInput { spoken -> submit(state, spoken) }
    // Floating glass toolbar with a margin, so the backdrop shows around it.
    // Swipe it left or right to move between tabs; TalkBack gets the same as actions.
    Box(Modifier.padding(horizontal = Nexus.spacing.md, vertical = Nexus.spacing.sm)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(Nexus.sizes.bottomBarHeight)
                .glass(RoundedCornerShape(Nexus.radii.xl))
                .pointerInput(tab) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (drag < -120f) step(1) else if (drag > 120f) step(-1); drag = 0f },
                        onDragCancel = { drag = 0f },
                    ) { _, dx -> drag += dx }
                }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Next tab") { step(1); true },
                        CustomAccessibilityAction("Previous tab") { step(-1); true },
                    )
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexusIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", { state.back() }, enabled = tab != null && (tab.canGoBack || !tab.isHome))
            NexusIconButton(Icons.Filled.Home, "Home", { state.toBrowser(); state.browser.goHome() }, enabled = tab != null && !tab.isHome)
            NexusButton(onLongClick = voiceAsk?.let { v -> {
                if (state.settings.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                v()
            } }) { state.showAssistant = true }
            TabsButton(count = state.browser.tabs.size) { state.open(Screen.Tabs) }
            NexusIconButton(Icons.Filled.Menu, "Menu", { state.showMenu = true })
        }
    }
}

/** The centre AI button: larger, filled with the AI accent, so the main action is obvious. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NexusButton(onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val active = LocalAiActive.current
    val reduced = Nexus.motion.reduced
    val glow = if (active && !reduced) {
        val t = rememberInfiniteTransition(label = "glow")
        t.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a").value
    } else if (active) 0.8f else 0f
    Surface(
        shape = RoundedCornerShape(Nexus.radii.pill),
        color = Nexus.extra.aiAccent,
        contentColor = Nexus.extra.onAiAccent,
        border = if (glow > 0f) BorderStroke(3.dp, AiViolet.copy(alpha = glow)) else null,
        modifier = Modifier
            .height(Nexus.sizes.touchTarget)
            .clip(RoundedCornerShape(Nexus.radii.pill))
            .combinedClickable(
                onClickLabel = "Open Nexus",
                onLongClickLabel = if (onLongClick != null) "Ask by voice" else null,
                onLongClick = onLongClick,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = if (active) "Nexus AI, working" else "Nexus AI" },
    ) {
        Row(Modifier.padding(horizontal = Nexus.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(Nexus.sizes.iconSm))
            Spacer(Modifier.width(Nexus.spacing.xs))
            Text("Nexus", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TabsButton(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Nexus.radii.sm),
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier
            .size(Nexus.sizes.touchTarget)
            .semantics { contentDescription = "Tabs, $count open" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(Nexus.radii.xs)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(Nexus.radii.xs)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (count > 99) "99+" else count.toString(), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
        }
    }
}

/** Voice search with the system speech recogniser. Returns null if this phone has no recogniser. */
@Composable
fun rememberVoiceInput(onResult: (String) -> Unit): (() -> Unit)? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) onResult(text)
    }
    val available = remember { android.speech.SpeechRecognizer.isRecognitionAvailable(context) }
    if (!available) return null
    return {
        launcher.launch(
            Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say a site, a search or a goal"),
        )
    }
}

/** Second AI colour, used with the teal accent in gradients. */
val AiViolet = androidx.compose.ui.graphics.Color(0xFF7B2FF7)
