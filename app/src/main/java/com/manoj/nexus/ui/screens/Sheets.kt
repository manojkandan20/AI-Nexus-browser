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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.TrustAnalyzer
import com.manoj.nexus.browser.LongPressTarget
import com.manoj.nexus.data.MemoryKind
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.InfoBanner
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSheet(state: AppState) {
    val tab = state.browser.active
    var section by remember { mutableIntStateOf(0) }
    ModalBottomSheet(onDismissRequest = { state.showAssistant = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding()) {
            Text(
                "Nexus assistant",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Nexus.spacing.gutter).semantics { heading() },
            )
            if (tab == null || tab.isHome) {
                Column(Modifier.padding(Nexus.spacing.gutter)) {
                    Text("Open a page and I can summarise it, check its sources, turn it into a lesson or read it aloud.", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(Nexus.spacing.md))
                    NexusPrimaryButton("Start a task instead", { state.open(Screen.Agent()) }, icon = Icons.Filled.TravelExplore)
                }
                return@Column
            }
            val labels = listOf("Transform", "Trust", "Ask", "Save")
            TabRow(selectedTabIndex = section) {
                labels.forEachIndexed { i, l -> Tab(selected = section == i, onClick = { section = i }, text = { Text(l) }, modifier = Modifier.heightIn(min = Nexus.sizes.touchTarget)) }
            }
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Nexus.spacing.gutter),
            ) {
                when (section) {
                    0 -> TransformSection(state)
                    1 -> TrustSection(state)
                    2 -> AskSection(state)
                    else -> SaveSection(state)
                }
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransformSection(state: AppState) {
    val page = state.browser.active?.page
    if (page == null) {
        Text("Reading the page…", style = MaterialTheme.typography.bodyLarge)
        NexusSecondaryButton("Read again", { state.browser.readPage() })
        return
    }
    val ease = remember(page) { TextTools.readingEase(page.text) }
    Text(
        "${TextTools.readingMinutes(page.text)} min read · ${TextTools.readingLevelWord(ease)}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SectionHeader("Show this page as")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        ReaderView.entries.forEach { v ->
            ActionChip(v.label, { state.open(Screen.Reader(v)) }, icon = if (v == ReaderView.Translate) Icons.Filled.Translate else Icons.Filled.Description)
        }
    }
    SectionHeader("Accessibility")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        if (state.speaking) ActionChip("Stop reading", { state.stopSpeaking() }, icon = Icons.Filled.Stop)
        else ActionChip("Read aloud", { state.speak(page.title + ". " + page.text) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
        NexusChip("Dyslexia-friendly", state.settings.dyslexiaReading, { state.settings.dyslexiaReading = !state.settings.dyslexiaReading })
        NexusChip("High contrast", state.settings.highContrast, { state.settings.highContrast = !state.settings.highContrast })
        NexusChip("Less clutter", state.settings.simplifiedUi, { state.settings.simplifiedUi = !state.settings.simplifiedUi })
    }
    if (page.imagesWithoutAlt > 0) {
        Spacer(Modifier.height(Nexus.spacing.md))
        InfoBanner("${page.imagesWithoutAlt} images on this page have no description. Long-press an image to hear one from the AI.")
    }
    SectionHeader("Learn from it")
    NexusSecondaryButton("Quiz and flashcards", { state.open(Screen.Learn) }, icon = Icons.Filled.School)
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
            title = (if (sig.positive) "✓ " else "! ") + sig.label,
            supporting = sig.detail,
        )
    }
    SectionHeader("Deeper check")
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
    Spacer(Modifier.height(Nexus.spacing.md))
    NexusSecondaryButton("Compare with my other tabs", { state.open(Screen.Research) }, icon = Icons.Filled.Search)
}

@Composable
private fun AskSection(state: AppState) {
    val page = state.browser.active?.page
    var q by remember { mutableStateOf("") }
    val task = rememberAiTask()
    OutlinedTextField(q, { q = it }, label = { Text("Ask about this page") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    Spacer(Modifier.height(Nexus.spacing.sm))
    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
        NexusPrimaryButton("Ask", {
            task.run {
                state.ask(
                    "You answer questions about the web page the person is reading. Use the page first and say when the page doesn't cover it. Keep it short. ${state.twinContext()}",
                    "Question: $q\n\nPage: ${page?.title}\n${clip(page?.text ?: "")}",
                )
            }
        }, enabled = q.isNotBlank() && page != null)
        NexusSecondaryButton("Use my selection", {
            state.browser.selectedText { sel -> if (sel.isNotBlank()) q = "Explain this: \"${sel.take(1500)}\"" else state.announce("Select some text on the page first.") }
        })
    }
    AiOutput(state, task, offline = {
        // Offline answer: the sentences on the page that best match the question.
        val words = TextTools.contentWords(q).toSet()
        val best = page?.let { p -> TextTools.sentences(p.text).sortedByDescending { s -> TextTools.contentWords(s).count { it in words } }.take(3) } ?: emptyList()
        Column {
            InfoBanner("No AI key, so here are the lines on the page that best match your question.")
            best.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Nexus.spacing.sm)) }
        }
    })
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MenuSheet(state: AppState) {
    val tab = state.browser.active
    val context = LocalContext.current
    val s = state.settings
    ModalBottomSheet(onDismissRequest = { state.showMenu = false }) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Nexus.spacing.gutter),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), maxItemsInEachRow = 4) {
                MenuTile("New tab", Icons.Filled.Add) { state.showMenu = false; state.browser.newTab() }
                if (tab != null && !tab.isHome) {
                    val marked = state.store.isBookmarked(tab.url)
                    MenuTile(if (marked) "Bookmarked" else "Bookmark", if (marked) Icons.Filled.Star else Icons.Filled.StarBorder) {
                        state.announce(if (state.store.toggleBookmark(tab.url, tab.title)) "Bookmark added" else "Bookmark removed")
                    }
                    MenuTile("Find in page", Icons.Filled.Search) { state.showMenu = false; state.showFind = true }
                    MenuTile("Share", Icons.Filled.Share) {
                        state.showMenu = false
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tab.url), "Share link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                MenuTile("Agent", Icons.Filled.TravelExplore) { state.open(Screen.Agent()) }
                MenuTile("Workspaces", Icons.Filled.Folder) { state.open(Screen.Workspaces) }
                MenuTile("Time travel", Icons.Filled.Timeline) { state.open(Screen.TimeTravel) }
                MenuTile("Knowledge map", Icons.Filled.AccountTree) { state.open(Screen.Graph) }
                MenuTile("My memory", Icons.Filled.Psychology) { state.open(Screen.Twin) }
                MenuTile("Bookmarks", Icons.Filled.Bookmarks) { state.open(Screen.Bookmarks) }
                MenuTile("Price watch", Icons.Filled.ShoppingCart) { state.open(Screen.Shopping) }
                MenuTile("Simulator", Icons.Filled.Science) { state.open(Screen.Simulator) }
                MenuTile("Learn", Icons.Filled.School) { state.open(Screen.Learn) }
                MenuTile("Clipboard", Icons.Filled.ContentPaste) { state.open(Screen.Clipboard) }
                MenuTile(if (s.desktopMode) "Mobile site" else "Desktop site", Icons.Filled.DesktopWindows) {
                    s.desktopMode = !s.desktopMode; state.browser.refreshWebSettings(); state.browser.reload()
                }
                MenuTile("Settings", Icons.Filled.Settings) { state.open(Screen.Settings) }
            }
            SectionHeader("Mood")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                Mood.entries.forEach { m -> NexusChip(m.label, s.mood == m, { applyMood(state, m) }) }
            }
            Text(moodHint(s.mood), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Nexus.spacing.sm))
            Spacer(Modifier.height(Nexus.spacing.xl))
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

@Composable
private fun MenuTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .width(80.dp)
            .heightIn(min = 80.dp)
            .semantics { role = Role.Button },
    ) {
        Column(Modifier.padding(Nexus.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.height(Nexus.spacing.xs))
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// =====================================================================================
// Visual Search Lens (11): long-press an image or link.
// =====================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensSheet(state: AppState, target: LongPressTarget) {
    val context = LocalContext.current
    val task = rememberAiTask()
    ModalBottomSheet(onDismissRequest = { state.browser.longPress = null }) {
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
