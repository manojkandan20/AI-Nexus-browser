package com.manoj.nexus.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.RadioButton
import com.manoj.nexus.designsystem.NexusDivider
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.TrustAnalyzer
import com.manoj.nexus.browser.LongPressTarget
import com.manoj.nexus.data.MemoryKind
import com.manoj.nexus.data.pageQuestion
import com.manoj.nexus.data.webAiUrl
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.ScoreMeter
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.ReaderView
import com.manoj.nexus.ui.Screen

// =====================================================================================
// Assistant sheet: everything the AI can do for the page you are on.
// =====================================================================================

/** The pages inside the Nexus sheet. Each opens in place, with its own back button. */
private enum class NexusPage(val title: String) {
    Read("Make it easier to read"), Trust("Can I trust this page?"), Save("Save or watch"), Ask("Ask about this page"), More("More for this page")
}

/**
 * Nexus on a page. It opens with what the page says, then five plain choices, one thing Nexus can do for you
 * (amber), and a place to ask. Everything else is one level down, under the choice it belongs to.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSheet(state: AppState) {
    val tab = state.browser.active
    if (tab == null || tab.isHome) { state.showAssistant = false; return }
    var open by remember { mutableStateOf<NexusPage?>(null) }
    ModalBottomSheet(
        containerColor = com.manoj.nexus.designsystem.glassFill(strong = true),
        onDismissRequest = { state.showAssistant = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = Nexus.spacing.xl),
        ) {
            when (val at = open) {
                null -> NexusOverview(state, tab, onOpen = { open = it })
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Nexus.spacing.xs)) {
                        com.manoj.nexus.designsystem.NexusIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back to Nexus", { open = null })
                        Text(at.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    }
                    when (at) {
                        NexusPage.Read -> ReadSection(state)
                        NexusPage.More -> MoreSection(state)
                        NexusPage.Save -> Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) { SaveSection(state) }
                        NexusPage.Trust -> Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) { TrustSection(state) }
                        NexusPage.Ask -> Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) { AskSection(state) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NexusOverview(state: AppState, tab: com.manoj.nexus.browser.BrowserTab, onOpen: (NexusPage) -> Unit) {
    val page = tab.page
    Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) {
        Text(
            tab.title.ifBlank { com.manoj.nexus.ai.hostOf(tab.url) },
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(Nexus.spacing.sm))
        // Sentences picked from the page on the phone, so this is instant and needs no set-up.
        val gist = remember(page) { page?.let { TextTools.summarize(it.text, it.title, count = 2).joinToString(" ") } ?: "" }
        when {
            page == null -> Text("Reading the page…", style = MaterialTheme.typography.bodyLarge)
            gist.isBlank() -> Text("There isn't much text on this page.", style = MaterialTheme.typography.bodyLarge)
            else -> {
                Text(gist, style = MaterialTheme.typography.bodyLarge, maxLines = 6, overflow = TextOverflow.Ellipsis)
                Text(
                    "From the page itself, ${TextTools.readingMinutes(page.text)} min read",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Nexus.spacing.xs),
                )
            }
        }
    }
    Spacer(Modifier.height(Nexus.spacing.sm))
    SheetRow(Icons.Filled.AutoAwesome, "Summarise with AI", "Opens ${state.settings.webAi.label} with this page's address") {
        askWebAi(state, "Summarise this page in simple words.")
    }
    SheetRow(Icons.Filled.FormatSize, NexusPage.Read.title, "Summary, simple words, translate") { onOpen(NexusPage.Read) }
    if (state.speaking) SheetRow(Icons.Filled.Stop, "Stop listening", "Nexus is reading the page aloud") { state.stopSpeaking() }
    else SheetRow(Icons.AutoMirrored.Filled.VolumeUp, "Listen", "Hear the page read aloud") { page?.let { state.speak(it.title + ". " + it.text) } }
    val checks = remember(page) { page?.let { p -> TrustAnalyzer.analyze(p).signals.count { !it.positive } } }
    SheetRow(
        Icons.Filled.VerifiedUser, NexusPage.Trust.title,
        when (checks) { null -> "Reading the page…"; 0 -> "No warning signs found"; 1 -> "1 thing to check"; else -> "$checks things to check" },
    ) { onOpen(NexusPage.Trust) }
    SheetRow(Icons.Filled.BookmarkAdd, NexusPage.Save.title, "Keep it, or hear when it changes") { onOpen(NexusPage.Save) }
    SheetRow(Icons.Filled.MoreHoriz, NexusPage.More.title, "Fill a form, quiz, canvas") { onOpen(NexusPage.More) }

    Column(Modifier.padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.md), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.md)) {
        Surface(
            onClick = { state.open(Screen.Agent(tab.title)) },
            shape = RoundedCornerShape(24.dp),
            color = Nexus.extra.aiAccent,
            contentColor = Nexus.extra.onAiAccent,
            modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        ) {
            Row(Modifier.padding(horizontal = Nexus.spacing.lg, vertical = Nexus.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                com.manoj.nexus.ui.Ant(width = 48.dp, color = Nexus.extra.onAiAccent, eye = Nexus.extra.aiAccent)
                Spacer(Modifier.width(Nexus.spacing.lg))
                Column {
                    Text("Plan something from this page", style = MaterialTheme.typography.titleMedium)
                    Text("Nexus lists the steps, you check them", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Surface(
            onClick = { onOpen(NexusPage.Ask) },
            shape = RoundedCornerShape(Nexus.radii.xl),
            color = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().heightIn(min = Nexus.sizes.action).semantics { role = Role.Button },
        ) {
            Box(Modifier.padding(horizontal = Nexus.spacing.xl, vertical = Nexus.spacing.md), contentAlignment = Alignment.CenterStart) {
                Text(NexusPage.Ask.title, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Every way to change how the page reads, together with the comfort settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadSection(state: AppState) {
    val s = state.settings
    fun view(v: ReaderView) = state.open(Screen.Reader(v))
    SheetRow(Icons.Filled.Description, "Summary", "The main points in a few lines") { view(ReaderView.Summary) }
    SheetRow(Icons.Filled.Spellcheck, "Simple language", "Plain words, short sentences") { view(ReaderView.Simple) }
    SheetRow(Icons.Filled.Translate, "Translate", "Read it in your language") { view(ReaderView.Translate) }
    SheetRow(Icons.Filled.FormatListNumbered, "Step-by-step", "Turn a how-to into numbered steps") { view(ReaderView.Steps) }
    SheetRow(Icons.Filled.ViewAgenda, "Visual cards", "The page as easy-to-scan cards") { view(ReaderView.Cards) }
    SheetRow(Icons.Filled.AutoFixHigh, "Adapt this page", "Reshape it for your goal") { view(ReaderView.Adapt) }
    SheetGroup("On every page")
    FlowRow(
        Modifier.padding(horizontal = Nexus.spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
    ) {
        NexusChip("Dyslexia-friendly", s.dyslexiaReading, { s.dyslexiaReading = !s.dyslexiaReading })
        NexusChip("High contrast", s.highContrast, { s.highContrast = !s.highContrast })
        NexusChip("Less clutter", s.simplifiedUi, { s.simplifiedUi = !s.simplifiedUi })
    }
    val missing = state.browser.active?.page?.imagesWithoutAlt ?: 0
    if (missing > 0) Text(
        (if (missing == 1) "1 image here has" else "$missing images here have") + " no description. Long-press one to hear it described.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.md),
    )
}

@Composable
private fun MoreSection(state: AppState) {
    SheetRow(Icons.AutoMirrored.Filled.Assignment, "Help me fill this form", "Each field explained. You fill it and send it.") { state.open(Screen.FormGuide) }
    SheetRow(Icons.Filled.School, "Quiz and flashcards", "Practise what you just read") { state.open(Screen.Learn) }
    SheetRow(Icons.Filled.Dashboard, "Put on a canvas", "Combine with pictures and notes") { state.open(Screen.Canvases) }
    SheetRow(Icons.AutoMirrored.Filled.CompareArrows, "Compare with my tabs", "Find where your open pages disagree") { state.open(Screen.Investigator(state.browser.active?.page?.title ?: "")) }
}

/** Group label inside a sheet: a heading for TalkBack, same spacing everywhere. */
@Composable
fun SheetGroup(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = Nexus.spacing.gutter, end = Nexus.spacing.gutter, top = Nexus.spacing.lg, bottom = Nexus.spacing.xs)
            .semantics { heading() },
    )
}

/** One row in a sheet or menu: icon, title, one-line description. The whole row is the target. */
@Composable
fun SheetRow(icon: ImageVector, title: String, description: String?, trailing: String? = null, onClick: () -> Unit) {
    NexusListRow(
        title = title,
        supporting = description,
        icon = icon,
        onClick = onClick,
        trailing = trailing?.let { t -> { Text(t, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
    )
}

@Composable
private fun TrustSection(state: AppState) {
    val page = state.browser.active?.page ?: run { Text("Reading the page…"); return }
    val report = remember(page) { TrustAnalyzer.analyze(page) }
    val task = rememberAiTask()
    ScoreMeter("Credibility signals", report.score)
    Spacer(Modifier.height(Nexus.spacing.sm))
    Text(
        "These are signals I found on the page, not a verdict. A good score doesn't make every claim true.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SectionHeader("What I noticed")
    report.signals.forEach { sig ->
        NexusListRow(
            title = sig.label,
            supporting = sig.detail,
            icon = if (sig.positive) Icons.Filled.Check else Icons.Filled.WarningAmber,
        )
    }
    SectionHeader("Look closer")
    if (state.aiOn) {
        NexusPrimaryButton("Fact-check with AI", {
            task.run {
                state.ask(
                    "You are a careful fact-checking assistant inside a browser. Be balanced and specific. " +
                        "List the page's 3 to 6 main factual claims. For each, say whether it is well supported, disputed or unverifiable, " +
                        "and why, noting biased or loaded language. End with an evidence-based confidence score from 0 to 100 and one line on its limits. " +
                        "Use short Markdown bullets.",
                    "Page: ${page.title}\nURL: ${page.url}\nAuthor: ${page.author}\nPublished: ${page.published}\n\n${clip(page.text)}",
                )
            }
        }, icon = Icons.Filled.VerifiedUser)
        AiOutput(state, task, busyLabel = "Checking the claims…")
    }
    Spacer(Modifier.height(Nexus.spacing.md))
    NexusSecondaryButton("Compare with my other tabs", { state.open(Screen.Research) }, icon = Icons.Filled.Search)
}

/** Asks about the open page in a new tab, so the page itself stays where it was. */
private fun askWebAi(state: AppState, question: String) {
    val tab = state.browser.active ?: return
    val url = webAiUrl(state.settings.webAi, pageQuestion(question, tab.title, tab.url))
    state.showAssistant = false
    state.go(url, newTab = true)
}

@Composable
private fun AskSection(state: AppState) {
    val page = state.browser.active?.page
    var q by remember { mutableStateOf("") }
    val task = rememberAiTask()
    OutlinedTextField(q, { q = it }, label = { Text("Ask about this page") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    Spacer(Modifier.height(Nexus.spacing.sm))
    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        // No connected AI: the question goes to the AI on the web instead.
        NexusPrimaryButton("Ask", {
            if (!state.aiOn) askWebAi(state, q) else task.run {
                state.ask(
                    "You answer questions about the web page the person is reading. Use the page first and say when the page doesn't cover it. Keep it short. ${state.twinContext()}",
                    "Question: $q\n\nPage: ${page?.title}\n${clip(page?.text ?: "")}",
                )
            }
        }, enabled = q.isNotBlank() && (page != null || !state.aiOn))
        NexusSecondaryButton("Use my selection", {
            state.browser.selectedText { sel -> if (sel.isNotBlank()) q = "Explain this: \"${sel.take(1500)}\"" else state.announce("Select some text on the page first.") }
        })
    }
    if (state.aiOn) AiOutput(state, task)
    else Text(
        "${state.settings.webAi.label} answers in a new tab. It gets your question and this page's title and address, so it works best on public pages.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Nexus.spacing.md),
    )
}

@Composable
private fun SaveSection(state: AppState) {
    val tab = state.browser.active ?: return
    val store = state.store
    var note by remember { mutableStateOf("") }
    val marked = store.isBookmarked(tab.url)
    NexusSecondaryButton(if (marked) "Remove bookmark" else "Bookmark this page", {
        val added = store.toggleBookmark(tab.url, tab.title)
        state.announce(if (added) "Bookmark added" else "Bookmark removed")
    }, icon = if (marked) Icons.Filled.Star else Icons.Filled.StarBorder)
    SectionHeader("Follow it")
    NexusListRow("Watch for changes", supporting = "Prices, jobs, policies, announcements", icon = Icons.Filled.NotificationsActive, onClick = { state.open(Screen.Watches) })
    NexusListRow("Add to a goal", supporting = "Keep it with one of your goals", icon = Icons.Filled.Flag, onClick = { state.open(Screen.Goals) })
    SectionHeader("Add to a workspace")
    if (store.workspaces.isEmpty()) Text("No workspaces yet. Start a task to make one.", style = MaterialTheme.typography.bodyMedium)
    store.workspaces.filter { !it.done }.take(5).forEach { w ->
        NexusListRow(title = w.name, icon = Icons.Filled.Folder, onClick = {
            store.upsertWorkspace(w.copy(links = (w.links + com.manoj.nexus.data.SavedLink(tab.url, tab.title)).distinctBy { it.url }))
            state.announce("Added to ${w.name}")
        })
    }
    SectionHeader("Remember something")
    Text("Only what you save here goes into your memory. You can delete it any time.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(note, { note = it }, label = { Text("A note about this page") }, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(Nexus.spacing.sm))
    NexusPrimaryButton("Save to my memory", {
        store.remember(MemoryKind.Saved, (note.ifBlank { tab.title }) + " — " + tab.url, tab.url)
        note = ""; state.announce("Saved to your memory")
    }, icon = Icons.Filled.Psychology)
}

// =====================================================================================
// Menu sheet: the rest of the tools, kept out of the main screen so it stays calm.
// =====================================================================================

/**
 * Menu (toolbar, right). Information architecture, top to bottom:
 *   New tab
 *   This page   – only on a web page: forward, bookmark, find, share, reader, desktop site
 *   Do more     – AI tools that act on goals: agent, simulator, price watch, learning
 *   Library     – what you've collected: history, bookmarks, workspaces, knowledge map, clipboard
 *   You         – memory, mode and mood
 *   Settings
 * Each row has an icon, a name and one plain line about what it does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(state: AppState) {
    val tab = state.browser.active
    val context = LocalContext.current
    val s = state.settings
    val store = state.store
    ModalBottomSheet(containerColor = com.manoj.nexus.designsystem.glassFill(strong = true), onDismissRequest = { state.showMenu = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            SheetRow(Icons.Filled.Add, "New tab", null) { state.showMenu = false; state.toBrowser(); state.browser.newTab() }

            if (tab != null && !tab.isHome) {
                SheetGroup("This page")
                SheetRow(Icons.Filled.Refresh, "Reload", null) { state.showMenu = false; state.browser.reload() }
                if (tab.canGoForward) SheetRow(Icons.AutoMirrored.Filled.ArrowForward, "Forward", null) { state.showMenu = false; state.browser.forward() }
                val marked = store.isBookmarked(tab.url)
                SheetRow(if (marked) Icons.Filled.Star else Icons.Filled.StarBorder, if (marked) "Remove bookmark" else "Bookmark", null) {
                    state.announce(if (store.toggleBookmark(tab.url, tab.title)) "Bookmark added" else "Bookmark removed")
                }
                SheetRow(Icons.Filled.Search, "Find in page", null) { state.showMenu = false; state.showFind = true }
                SheetRow(Icons.Filled.Share, "Share link", null) {
                    state.showMenu = false
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tab.url), "Share link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                SheetRow(Icons.AutoMirrored.Filled.ChromeReaderMode, "Reader view", "Clean text with adjustable size") { state.open(Screen.Reader(ReaderView.Original)) }
                SheetRow(Icons.Filled.DesktopWindows, if (s.desktopMode) "Show mobile site" else "Show desktop site", null) {
                    s.desktopMode = !s.desktopMode; state.browser.refreshWebSettings(); state.browser.reload(); state.showMenu = false
                }
            }

            SheetRow(Icons.Filled.AccessibilityNew, "Easier to read", "Text size, spacing, contrast and guidance") { state.open(Screen.Access) }

            // Everything else has one home: Tasks, Library or a page. All modules lists every tool by name.
            SheetGroup("Everywhere")
            SheetRow(Icons.Filled.Home, "Home", null) { state.showMenu = false; state.toBrowser(); state.browser.goHome() }
            SheetRow(Icons.Filled.Checklist, "Tasks", "What Nexus is doing, watching and can repeat") { state.open(Screen.Tasks) }
            SheetRow(Icons.Filled.Bookmarks, "Library", "Goals, saved pages, history and memory") { state.open(Screen.Library) }
            SheetRow(Icons.Filled.Dashboard, "All modules", "Every tool, by name") { state.open(Screen.Modules) }
            SheetRow(Icons.Filled.Tune, "Mode and mood", "${s.mode.label} mode, ${s.mood.label} mood") { state.showMenu = false; state.showModePicker = true }

            NexusDivider()
            SheetRow(Icons.Filled.Settings, "Settings", "AI, appearance, accessibility, privacy") { state.open(Screen.Settings) }
            Spacer(Modifier.height(Nexus.spacing.xl))
        }
    }
}

/** Mode and mood picker: radio lists with a description for each choice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeMoodSheet(state: AppState) {
    val s = state.settings
    ModalBottomSheet(containerColor = com.manoj.nexus.designsystem.glassFill(strong = true), onDismissRequest = { state.showModePicker = false }) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            SheetGroup("Mode")
            com.manoj.nexus.designsystem.NexusMode.entries.forEach { m ->
                ChoiceRow(m.label, m.description, s.mode == m) { s.mode = m; state.announce("${m.label} mode") }
            }
            SheetGroup("Mood")
            Mood.entries.forEach { m -> ChoiceRow(m.label, moodHint(m), s.mood == m) { applyMood(state, m) } }
            Spacer(Modifier.height(Nexus.spacing.xl))
        }
    }
}

@Composable
private fun ChoiceRow(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Nexus.sizes.touchTarget + Nexus.spacing.sm)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(Nexus.spacing.md))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Mood presets change several settings at once; each can still be changed on its own. */
fun applyMood(state: AppState, mood: Mood) {
    val s = state.settings
    s.mood = mood
    when (mood) {
        Mood.Focus -> { s.simplifiedUi = true }
        Mood.Relax -> { s.simplifiedUi = false; s.theme = com.manoj.nexus.designsystem.ThemeChoice.Dark }
        Mood.Creative -> { s.mode = com.manoj.nexus.designsystem.NexusMode.Creative; s.simplifiedUi = false }
        Mood.Learning -> { s.mode = com.manoj.nexus.designsystem.NexusMode.Learn }
        Mood.Professional -> { s.mode = com.manoj.nexus.designsystem.NexusMode.Work; s.simplifiedUi = false }
        Mood.Default -> { s.simplifiedUi = false }
    }
    state.announce("${mood.label} mood on")
}

private fun moodHint(m: Mood) = when (m) {
    Mood.Default -> "Everything on, as usual."
    Mood.Focus -> "Hides suggestions and page clutter so you can concentrate."
    Mood.Relax -> "Dark theme and a quieter home page."
    Mood.Creative -> "Creative mode with the idea studio up front."
    Mood.Learning -> "Learn mode with quizzes and simpler reading close by."
    Mood.Professional -> "Work mode with workspaces and research tools first."
}

// =====================================================================================
// Visual Search Lens (11): long-press an image or link.
// =====================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensSheet(state: AppState, target: LongPressTarget) {
    val context = LocalContext.current
    val task = rememberAiTask()
    ModalBottomSheet(containerColor = com.manoj.nexus.designsystem.glassFill(strong = true), onDismissRequest = { state.browser.longPress = null }) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(Nexus.spacing.gutter),
        ) {
            Text(if (target.imageUrl != null) "Image" else "Link", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            val url = target.imageUrl ?: target.linkUrl ?: ""
            Text(url, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Nexus.spacing.md))
            if (target.imageUrl != null) {
                NexusPrimaryButton("Describe this image", {
                    task.run {
                        state.ask(
                            "Describe images for someone who can't see them. Start with a one-sentence alt text, then key details: objects, any text in the image, " +
                                "and what a chart or diagram shows. If it looks like a product, name the kind of product and what to search for to find similar ones.",
                            "Describe this image from ${state.browser.active?.url}.",
                            imageUrl = target.imageUrl,
                        )
                    }
                }, icon = Icons.Filled.ImageSearch)
                AiOutput(state, task, busyLabel = "Looking at the image…")
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusSecondaryButton("Find similar images", {
                    state.browser.longPress = null
                    state.go("https://lens.google.com/uploadbyurl?url=" + java.net.URLEncoder.encode(target.imageUrl, "UTF-8"), newTab = true)
                }, icon = Icons.Filled.Search)
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusSecondaryButton("Open image in new tab", { state.browser.longPress = null; state.go(target.imageUrl, newTab = true) }, icon = Icons.AutoMirrored.Filled.OpenInNew)
            }
            if (target.linkUrl != null) {
                NexusPrimaryButton("Open in new tab", { state.browser.longPress = null; state.browser.newTab(target.linkUrl, background = true); state.announce("Opened in a background tab") }, icon = Icons.AutoMirrored.Filled.OpenInNew)
            }
            Spacer(Modifier.height(Nexus.spacing.sm))
            NexusSecondaryButton("Copy address", {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Link", url))
                state.store.addClip(url, "Link")
                state.announce("Address copied")
            }, icon = Icons.Filled.ContentCopy)
            Spacer(Modifier.height(Nexus.spacing.xl))
        }
    }
}
