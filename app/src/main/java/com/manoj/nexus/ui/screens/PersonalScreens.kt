package com.manoj.nexus.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ui.Screen
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.MemoryKind
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.ToggleRow
import com.manoj.nexus.ui.AppState

/**
 * AI Digital Twin (2) and Personal Memory Assistant (12).
 * The person sees and controls every item: learning is off until they turn it on,
 * every line can be deleted, and "Forget everything" clears it all.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TwinScreen(state: AppState) {
    val store = state.store
    val s = state.settings
    var kind by remember { mutableStateOf(MemoryKind.Preference) }
    var text by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    val task = rememberAiTask()

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Digital twin and memory", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.DeleteForever, "Forget everything", { confirm = true })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                // 7. Digital twin profile: only what the person types here, and they can switch it off.
                val t = state.life.twin
                SectionHeader("Your digital twin")
                Text("Tell Nexus your preferences once, and searches, plans and recommendations use them. You can edit, switch off or delete it any time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ToggleRow("Use my digital twin", t.enabled, { state.life.saveTwin(t.copy(enabled = it)) }, supporting = "When off, nothing below is used.")
                listOf(
                    Triple("Budget limits", t.budgetLimit) { v: String -> t.copy(budgetLimit = v) },
                    Triple("Preferred brands", t.brands) { v: String -> t.copy(brands = v) },
                    Triple("Design preferences", t.design) { v: String -> t.copy(design = v) },
                    Triple("Learning interests", t.learning) { v: String -> t.copy(learning = v) },
                    Triple("Travel preferences", t.travel) { v: String -> t.copy(travel = v) },
                    Triple("Work patterns", t.work) { v: String -> t.copy(work = v) },
                    Triple("How I decide", t.criteria) { v: String -> t.copy(criteria = v) },
                ).forEach { (label, value, update) ->
                    var v by remember(label) { mutableStateOf(value) }
                    OutlinedTextField(v, { v = it; state.life.saveTwin(update(it)) }, label = { Text(label) }, singleLine = true, enabled = t.enabled, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
                NexusTextButton("Find five products that match me", { state.open(Screen.Search("5 products that match my preferences" + (if (t.budgetLimit.isNotBlank()) " under ${t.budgetLimit}" else "") + (if (t.brands.isNotBlank()) " from ${t.brands}" else ""))) }, enabled = t.enabled)
                NexusTextButton("Delete my twin profile", { state.life.saveTwin(com.manoj.nexus.data.TwinProfile(enabled = t.enabled)); state.announce("Profile deleted") })
                Spacer(Modifier.height(Nexus.spacing.md))
                InfoBanner("Your memory lives on this phone. It is only sent to the AI when you use an AI feature and learning is on.")
                ToggleRow(
                    "Learn from my browsing",
                    s.learnFromBrowsing,
                    { s.learnFromBrowsing = it },
                    supporting = "Notices topics you keep coming back to and adds them below as interests.",
                )
                SectionHeader("Ask your memory")
                OutlinedTextField(q, { q = it }, label = { Text("What was that restaurant I found last week?") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusPrimaryButton("Ask", {
                    task.run {
                        val mem = store.memory.take(80).joinToString("\n") { "- ${it.kind.label}: ${it.text}" }
                        val hist = store.history.distinctBy { it.url }.take(150).joinToString("\n") { "- ${timeAgo(it.time)}: ${it.title} (${hostOf(it.url)})" }
                        state.ask(
                            "You are a personal memory assistant in a browser. Answer from the person's saved memory and recent history only. If it isn't there, say so. Include the page title and site.",
                            "Question: $q\n\nSaved memory:\n$mem\n\nRecent history:\n$hist",
                        )
                    }
                }, icon = Icons.Filled.AutoAwesome, enabled = q.isNotBlank())
                AiOutput(state, task, offline = {
                    val words = q.lowercase().split(" ").filter { it.length > 3 }
                    val hits = store.memory.filter { m -> words.any { m.text.contains(it, true) } }
                    val pages = store.history.filter { h -> words.any { h.title.contains(it, true) } }.distinctBy { it.url }.take(5)
                    Column {
                        InfoBanner("No AI key, so here are matching words from your memory and history.")
                        hits.forEach { Text("• ${it.text}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Nexus.spacing.xs)) }
                        pages.forEach { p -> NexusListRow(p.title, supporting = hostOf(p.url) + " · " + timeAgo(p.time), onClick = { state.go(p.url) }) }
                        if (hits.isEmpty() && pages.isEmpty()) Text("Nothing matched.", style = MaterialTheme.typography.bodyLarge)
                    }
                })

                SectionHeader("Tell Nexus about you")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    MemoryKind.entries.forEach { k -> NexusChip(k.label, kind == k, { kind = k }) }
                }
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(if (kind == MemoryKind.Preference) "e.g. I prefer vegetarian restaurants" else "Add a ${kind.label.lowercase()}") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusPrimaryButton("Add", { store.remember(kind, text, null); text = ""; state.announce("Added to your memory") }, enabled = text.isNotBlank())

                val interests = store.memory.filter { it.kind == MemoryKind.Interest }
                if (interests.isNotEmpty()) {
                    SectionHeader("Interests I noticed")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        interests.forEach { i -> ActionChip("${i.text}  ✕", { store.forget(i); state.announce("Removed ${i.text}") }) }
                    }
                    Text("Tap an interest to remove it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SectionHeader("Everything I remember · ${store.memory.size}")
                if (store.memory.isEmpty()) EmptyState("Nothing saved yet", "Add a preference above, or save a page from the assistant's Save tab.")
            }
            items(store.memory.filter { it.kind != MemoryKind.Interest }, key = { it.id }) { m ->
                NexusListRow(
                    title = m.text,
                    supporting = m.kind.label + " · " + timeAgo(m.createdAt),
                    onClick = m.sourceUrl?.let { u -> { state.go(u) } },
                    trailing = { NexusIconButton(Icons.Filled.Delete, "Forget ${m.text.take(30)}", { store.forget(m) }) },
                )
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Forget everything?") },
        text = { Text("This deletes all ${store.memory.size} things in your memory and turns learning off. It can't be undone.") },
        confirmButton = { NexusTextButton("Forget everything", { store.forgetAll(); s.learnFromBrowsing = false; confirm = false; state.announce("Memory cleared") }) },
        dismissButton = { NexusTextButton("Cancel", { confirm = false }) },
    )
}

@Composable
fun BookmarksScreen(state: AppState) {
    var q by remember { mutableStateOf("") }
    val list = state.store.bookmarks.filter { q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Bookmarks", onBack = { state.back() })
        OutlinedTextField(q, { q = it }, label = { Text("Search bookmarks") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = Nexus.spacing.gutter))
        LazyColumn(Modifier.fillMaxSize()) {
            if (list.isEmpty()) item { EmptyState("No bookmarks", "Use the menu's Bookmark button on any page.") }
            items(list, key = { it.url }) { b ->
                NexusListRow(b.title.ifBlank { b.url }, supporting = hostOf(b.url), icon = Icons.Filled.Star, onClick = { state.go(b.url) },
                    trailing = { NexusIconButton(Icons.Filled.Delete, "Remove ${b.title}", { state.store.removeBookmark(b) }) })
            }
        }
    }
}

/** AI Smart Clipboard: copied and shared text, sorted by what it is, kept on the phone. */
@Composable
fun ClipboardScreen(state: AppState) {
    val context = LocalContext.current
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val task = rememberAiTask()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Smart clipboard", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                InfoBanner("Android only lets apps read the clipboard when you ask. Tap below to save what you copied.")
                Spacer(Modifier.height(Nexus.spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusPrimaryButton("Save what I copied", {
                        val t = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (t.isBlank()) state.announce("The clipboard is empty") else { state.store.addClip(t, classify(t)); state.announce("Saved as ${classify(t)}") }
                    }, icon = Icons.Filled.ContentPaste)
                }
                if (state.store.clips.size >= 2) {
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    NexusTextButton("Organise with AI", {
                        task.run {
                            state.ask("Group these copied snippets by topic and turn them into tidy notes with short headings. Keep links.",
                                state.store.clips.take(40).joinToString("\n---\n") { it.text })
                        }
                    })
                    AiOutput(state, task)
                }
                SectionHeader("Saved · ${state.store.clips.size}")
                if (state.store.clips.isEmpty()) EmptyState("Nothing saved yet", "Copy text on a page, then come back and tap Save.")
            }
            items(state.store.clips.toList(), key = { it.id }) { c ->
                NexusCard(modifier = Modifier.padding(bottom = Nexus.spacing.sm)) {
                    Row {
                        androidx.compose.material3.Icon(
                            when (c.kind) { "Link" -> Icons.Filled.Link; "Email" -> Icons.Filled.Email; "Phone" -> Icons.Filled.Phone; else -> Icons.AutoMirrored.Filled.Notes },
                            contentDescription = null,
                        )
                        Spacer(Modifier.padding(start = Nexus.spacing.sm))
                        Text(c.kind + " · " + timeAgo(c.time), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        NexusIconButton(Icons.Filled.Delete, "Delete snippet", { state.store.removeClip(c) })
                    }
                    Text(c.text.take(400), style = MaterialTheme.typography.bodyMedium)
                    Row {
                        NexusTextButton("Copy", { cm.setPrimaryClip(ClipData.newPlainText("Snippet", c.text)); state.announce("Copied") })
                        if (c.kind == "Link") NexusTextButton("Open", { state.go(c.text.trim(), newTab = true) })
                    }
                }
            }
        }
    }
}

fun classify(t: String): String = when {
    Regex("^https?://\\S+$").matches(t.trim()) -> "Link"
    Regex("^[\\w.+-]+@[\\w-]+\\.[\\w.]+$").matches(t.trim()) -> "Email"
    Regex("^[+\\d][\\d\\s-]{7,}$").matches(t.trim()) -> "Phone"
    Regex("(₹|Rs\\.?|\\$|€|£)\\s?\\d").containsMatchIn(t) && t.length < 80 -> "Price"
    t.lines().size > 3 && t.contains("{") -> "Code"
    else -> "Text"
}
