package com.manoj.nexus.ui

import android.content.Intent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.AiActivity
import com.manoj.nexus.designsystem.LocalAiActive
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.glassFill
import com.manoj.nexus.ui.screens.AssistantSheet
import com.manoj.nexus.ui.screens.LensSheet
import com.manoj.nexus.ui.screens.MenuSheet
import com.manoj.nexus.ui.screens.ModeMoodSheet

/** The page (or Home) with one bar under it. The bar is the only place to type, on every screen of the browser. */
@Composable
fun BrowserScreen(state: AppState) {
    val browser = state.browser
    val tab = browser.active
    val focus = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue()) }
    // True after tapping Ask AI: the same bar, but Enter asks the AI instead of searching.
    var asking by remember { mutableStateOf(false) }

    fun edit(text: String, ask: Boolean = false) { query = TextFieldValue(text, TextRange(0, text.length)); asking = ask; editing = true }
    fun stopEditing() { focus.clearFocus(); editing = false; asking = false }
    fun send(text: String) { val intent = pickIntent(text, asking); stopEditing(); runIntent(state, intent, text) }
    val voice = rememberVoiceInput { spoken -> send(spoken) }
    BackHandler(enabled = editing) { stopEditing() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        if (tab != null && tab.loading) {
            LinearProgressIndicator(
                progress = { tab.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Nexus.sizes.progressHeight)
                    .semantics { contentDescription = "Loading ${tab.progress} percent" },
            )
        } else if (AiActivity.running > 0) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Nexus.sizes.progressHeight)
                    .semantics { contentDescription = "Nexus is working" },
                color = Nexus.extra.aiText,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
        } else Spacer(Modifier.height(Nexus.sizes.progressHeight))

        if (state.showFind) FindBar(state)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                editing -> BarChoices(state, query.text, asking, onDone = { stopEditing() })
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

        val task = state.task
        val onStep = !editing && task != null && !task.finished && tab != null && !tab.isHome && tab.id == state.taskTab
        if (onStep && task != null) TaskStrip(state, task)
        val showNext = !onStep && state.settings.mood != Mood.Focus && state.settings.predictiveNavigation &&
            tab != null && !tab.isHome && !editing && state.predictions.isNotEmpty()
        if (showNext) PredictionRow(state)
        if (!editing) AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled)

        BarSurface(highContrast = state.settings.highContrast) {
            when {
                editing -> EditBar(
                    query = query,
                    hint = if (asking) "Ask AI anything" else "Search or type a site",
                    onQuery = { query = it },
                    onSend = { send(query.text) },
                    onClose = { stopEditing() },
                    onVoice = voice,
                )
                tab == null || tab.isHome -> HomeBar(state, onType = { edit("") }, onAsk = { edit("", ask = true) }, onVoice = voice)
                else -> PageBar(state, tab, onType = { edit(tab.url) }, onVoice = voice)
            }
        }
    }

    if (state.showAssistant) AssistantSheet(state)
    if (state.showMenu) MenuSheet(state)
    if (state.showModePicker) ModeMoodSheet(state)
    browser.longPress?.let { LensSheet(state, it) }
}

// ------------------------------------------------------------------------------------------------
// The bar: Home, page and typing
// ------------------------------------------------------------------------------------------------

/** The shared panel. It reaches under the system navigation bar so there is no gap below it. */
@Composable
private fun BarSurface(highContrast: Boolean, content: @Composable () -> Unit) {
    Surface(
        color = glassFill(strong = true),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = Nexus.radii.xl, topEnd = Nexus.radii.xl),
        border = if (highContrast) BorderStroke(2.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.navigationBarsPadding().padding(horizontal = Nexus.spacing.sm, vertical = Nexus.spacing.md)) { content() }
    }
}

/** Home: a large bar, voice, Ask AI, and the four places with their names. */
@Composable
private fun HomeBar(state: AppState, onType: () -> Unit, onAsk: () -> Unit, onVoice: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        Row(
            Modifier.padding(horizontal = Nexus.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onType,
                shape = RoundedCornerShape(Nexus.radii.xl),
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Nexus.sizes.action)
                    .semantics { role = Role.Button },
            ) {
                Box(Modifier.padding(horizontal = Nexus.spacing.xl, vertical = Nexus.spacing.md), contentAlignment = Alignment.CenterStart) {
                    Text("Search or type a site", style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (onVoice != null) Surface(
                onClick = onVoice,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(Nexus.sizes.action).semantics { contentDescription = "Search by voice"; role = Role.Button },
            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Mic, contentDescription = null) } }
        }
        Surface(
            onClick = onAsk,
            shape = RoundedCornerShape(Nexus.radii.xl),
            color = Nexus.extra.aiAccent,
            contentColor = Nexus.extra.onAiAccent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Nexus.spacing.xs)
                .heightIn(min = Nexus.sizes.action)
                .semantics { role = Role.Button },
        ) {
            Row(Modifier.padding(horizontal = Nexus.spacing.xl, vertical = Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(Nexus.spacing.sm))
                Text("Ask AI", style = MaterialTheme.typography.titleMedium)
            }
        }
        val tabs = state.browser.tabs.size
        val places: List<@Composable (Modifier) -> Unit> = listOf(
            { m -> Place("Tasks", m, { state.open(Screen.Tasks) }) { Icon(Icons.Filled.Checklist, contentDescription = null) } },
            { m -> Place("Library", m, { state.open(Screen.Library) }) { Icon(Icons.Filled.Bookmarks, contentDescription = null) } },
            { m -> Place("Tabs", m, { state.open(Screen.Tabs) }, spoken = "Tabs, $tabs open") { TabCount(tabs) } },
            { m -> Place("More", m, { state.showMenu = true }) { Icon(Icons.Filled.Menu, contentDescription = null) } },
        )
        // With very large text four labels don't fit side by side, so they become two rows.
        if (LocalDensity.current.fontScale >= 1.6f) {
            places.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth()) { pair.forEach { it(Modifier.weight(1f)) } } }
        } else {
            Row(Modifier.fillMaxWidth()) { places.forEach { it(Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun Place(label: String, modifier: Modifier, onClick: () -> Unit, spoken: String = label, icon: @Composable () -> Unit) {
    val wide = LocalDensity.current.fontScale >= 1.6f
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Nexus.radii.lg),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.heightIn(min = Nexus.sizes.action).semantics { role = Role.Button; if (spoken != label) contentDescription = spoken },
    ) {
        if (wide) Row(Modifier.padding(horizontal = Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            icon(); Spacer(Modifier.width(Nexus.spacing.sm)); Text(label, style = MaterialTheme.typography.labelLarge)
        } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            icon(); Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/**
 * On a page: Back, the site, Nexus, Tabs, More. Swipe it left or right to change tabs;
 * TalkBack gets the same as actions, and the Tabs button does it by tapping.
 */
@Composable
private fun PageBar(state: AppState, tab: com.manoj.nexus.browser.BrowserTab, onType: () -> Unit, onVoice: (() -> Unit)?) {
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
    Row(
        Modifier
            .fillMaxWidth()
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
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = MaterialTheme.colorScheme.onSurface
        NexusIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", { state.back() }, tint = ink)
        SitePill(tab, onType, Modifier.weight(1f))
        Spacer(Modifier.width(Nexus.spacing.sm))
        NexusButton(onLongClick = onVoice?.let { v -> {
            if (state.settings.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            v()
        } }) { state.showAssistant = true }
        val count = state.browser.tabs.size
        Surface(
            onClick = { state.open(Screen.Tabs) },
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = ink,
            modifier = Modifier.size(Nexus.sizes.touchTarget).semantics { contentDescription = "Tabs, $count open"; role = Role.Button },
        ) { Box(contentAlignment = Alignment.Center) { TabCount(count) } }
        NexusIconButton(Icons.Filled.Menu, "More", { state.showMenu = true }, tint = ink)
    }
}

/** The site you are on. An open lock in the error colour, and words for TalkBack, mean the connection isn't secure. */
@Composable
private fun SitePill(tab: com.manoj.nexus.browser.BrowserTab, onClick: () -> Unit, modifier: Modifier) {
    val site = hostOf(tab.url).ifBlank { tab.url }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Nexus.radii.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = Nexus.sizes.omniboxHeight)
            .semantics {
                role = Role.Button
                contentDescription = "Address and search. $site"
                stateDescription = if (tab.secure) "Secure" else "Not secure"
            },
    ) {
        Row(Modifier.padding(horizontal = Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (tab.secure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                contentDescription = null,
                tint = if (tab.secure) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Nexus.sizes.iconSm),
            )
            Spacer(Modifier.width(Nexus.spacing.sm))
            Text(site, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Typing: the field takes the whole bar, right above the keyboard, and the choices show over it. */
@Composable
private fun EditBar(query: TextFieldValue, hint: String, onQuery: (TextFieldValue) -> Unit, onSend: () -> Unit, onClose: () -> Unit, onVoice: (() -> Unit)?) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        NexusIconButton(Icons.Filled.Close, "Stop typing", onClose, tint = MaterialTheme.colorScheme.onSurface)
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text(hint) },
            maxLines = 3,
            shape = RoundedCornerShape(Nexus.radii.xl),
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outline),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { onSend() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(requester)
                // A hardware Enter key sends too, not just the keyboard's action key.
                .onPreviewKeyEvent { e -> if (e.key == Key.Enter && e.type == KeyEventType.KeyDown) { onSend(); true } else false }
                .semantics { contentDescription = hint },
        )
        Spacer(Modifier.width(Nexus.spacing.sm))
        if (query.text.isBlank() && onVoice != null) RoundAction(Icons.Filled.Mic, "Search by voice", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, onVoice)
        else RoundAction(Icons.Filled.ArrowUpward, "Send", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, onSend)
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, fill: Color, ink: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = fill, contentColor = ink, modifier = Modifier.size(Nexus.sizes.action).semantics { contentDescription = label; role = Role.Button }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
    }
}

/** The number of open tabs. The digit keeps its size at large text settings; TalkBack reads the count from the button. */
@Composable
private fun TabCount(count: Int) {
    val size = with(LocalDensity.current) { 12.dp.toSp() }
    Box(
        Modifier.size(24.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99" else count.toString(), fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Nexus on this page. The ring and the spoken label say when it is working; it doesn't flash or glow. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NexusButton(onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val active = LocalAiActive.current
    val shape = RoundedCornerShape(Nexus.radii.pill)
    Box(
        Modifier
            .size(width = Nexus.sizes.action, height = Nexus.sizes.omniboxHeight)
            .clip(shape)
            .background(Nexus.extra.aiAccent)
            .then(if (active) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .combinedClickable(
                onClickLabel = "Open Nexus",
                onLongClickLabel = if (onLongClick != null) "Search by voice" else null,
                onLongClick = onLongClick,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = if (active) "Nexus AI, working" else "Nexus AI" },
        contentAlignment = Alignment.Center,
    ) { Ant(width = 38.dp, color = Nexus.extra.onAiAccent, eye = Nexus.extra.aiAccent) }
}

// ------------------------------------------------------------------------------------------------
// Choices while typing
// ------------------------------------------------------------------------------------------------

/** Enter searches the web or opens the site. Handing the words to Nexus is one tap away. */
@Composable
private fun BarChoices(state: AppState, query: String, asking: Boolean, onDone: () -> Unit) {
    val q = query.trim()
    val history = remember(q) {
        if (q.length < 2) state.store.history.distinctBy { it.url }.take(6)
        else state.store.history.filter { it.title.contains(q, true) || it.url.contains(q, true) }.distinctBy { it.url }.take(6)
    }
    val marks = remember(q) { state.store.bookmarks.filter { q.length >= 2 && (it.title.contains(q, true) || it.url.contains(q, true)) }.take(4) }
    fun run(i: BarIntent) { onDone(); runIntent(state, i, q) }
    fun visit(url: String) { onDone(); state.go(url) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
        if (q.isNotEmpty()) {
            val best = pickIntent(q, asking)
            item { Spacer(Modifier.height(Nexus.spacing.lg)) }
            items(barChoices(q, state.aiOn, asking), key = { "c" + it.name }) { i -> ChoiceCard(state, i, chosen = i == best) { run(i) } }
        }
        if (marks.isNotEmpty() || history.isNotEmpty()) item { SectionHeader("Seen before") }
        items(marks, key = { "b" + it.url }) { b -> NexusListRow(b.title.ifBlank { b.url }, supporting = hostOf(b.url), icon = Icons.Filled.Star, onClick = { visit(b.url) }) }
        items(history, key = { "h" + it.url + it.time }) { h -> NexusListRow(h.title.ifBlank { h.url }, supporting = hostOf(h.url), icon = Icons.Filled.History, onClick = { visit(h.url) }) }
        item { Spacer(Modifier.height(Nexus.spacing.lg)) }
    }
}

@Composable
private fun ChoiceCard(state: AppState, intent: BarIntent, chosen: Boolean, onClick: () -> Unit) {
    val (icon, title, line) = when (intent) {
        BarIntent.Site -> Triple<ImageVector?, String, String>(Icons.Filled.Language, "Open the site", "Go straight to this address")
        BarIntent.Ai -> Triple<ImageVector?, String, String>(Icons.Filled.AutoAwesome, "Ask AI", "An answer from ${state.settings.webAi.label}")
        BarIntent.Task -> Triple<ImageVector?, String, String>(null, "Plan it with Nexus", "Steps you can check and follow")
        BarIntent.Answer -> Triple<ImageVector?, String, String>(Icons.Filled.AutoAwesome, "Get an answer", "With the sites it came from")
        BarIntent.Web -> Triple<ImageVector?, String, String>(Icons.Filled.Search, "Search the web", "With ${state.settings.searchEngine.label}")
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(bottom = Nexus.spacing.sm).semantics { role = Role.Button; if (chosen) stateDescription = "Enter does this" },
    ) {
        Row(Modifier.padding(horizontal = Nexus.spacing.lg, vertical = Nexus.spacing.md), verticalAlignment = Alignment.CenterVertically) {
            TrailNode(icon, amber = icon == null)
            Spacer(Modifier.width(Nexus.spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (chosen) Text("Enter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Above the bar on a page
// ------------------------------------------------------------------------------------------------

/** Your place in the plan, on the tab that belongs to it. Tap the words for the whole plan. */
@Composable
private fun TaskStrip(state: AppState, task: com.manoj.nexus.ai.AgentTask) {
    Surface(color = glassFill()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = Nexus.spacing.sm)) {
            Surface(
                onClick = { state.open(Screen.Agent(task.goal)) },
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).heightIn(min = Nexus.sizes.touchTarget).semantics { role = Role.Button; stateDescription = "Opens your plan" },
            ) {
                Box(Modifier.padding(horizontal = Nexus.spacing.lg, vertical = Nexus.spacing.sm), contentAlignment = Alignment.CenterStart) {
                    Text(task.status, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            com.manoj.nexus.designsystem.NexusTextButton(if (task.current == task.steps.lastIndex) "Done" else "Done, next step", { state.nextStep() })
        }
    }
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
                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say a site or a search"),
        )
    }
}
