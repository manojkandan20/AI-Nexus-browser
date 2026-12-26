package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.HistoryEntry
import com.manoj.nexus.data.PageSnapshot
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AppState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** AI Time Travel (3), Session Replay and natural-language history search (12). */
@Composable
fun TimeTravelScreen(state: AppState) {
    var section by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Time travel", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.DeleteSweep, "Clear all history", { confirmClear = true })
        }
        TabRow(selectedTabIndex = section) {
            listOf("Search", "Timeline", "Page versions").forEachIndexed { i, l -> Tab(section == i, { section = i }, text = { Text(l) }) }
        }
        when (section) {
            0 -> SearchHistory(state)
            1 -> Timeline(state)
            else -> Versions(state)
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear all history?") },
        text = { Text("This deletes every page in your history and the knowledge map built from it. It can't be undone.") },
        confirmButton = { NexusTextButton("Clear history", { state.store.clearHistory(); state.store.clearSnapshots(); confirmClear = false; state.announce("History cleared") }) },
        dismissButton = { NexusTextButton("Cancel", { confirmClear = false }) },
    )
}

/** Parses "yesterday", "last week", "3 months ago" and so on into a time window. */
internal fun timeWindow(query: String): Pair<Long, Long>? {
    val q = query.lowercase()
    val cal = Calendar.getInstance()
    fun startOfDay(daysAgo: Int): Long { val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -daysAgo); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); return c.timeInMillis }
    val now = cal.timeInMillis
    val words = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "a" to 1)
    Regex("(\\d+|one|two|three|four|five|six|a) (day|week|month)s? ago").find(q)?.let { m ->
        val n = m.groupValues[1].toIntOrNull() ?: words[m.groupValues[1]] ?: 1
        val days = when (m.groupValues[2]) { "day" -> n; "week" -> n * 7; else -> n * 30 }
        val span = when (m.groupValues[2]) { "day" -> 1; "week" -> 7; else -> 20 }
        return startOfDay(days + span / 2) to startOfDay(days - span / 2 - 1).coerceAtMost(now)
    }
    return when {
        "today" in q -> startOfDay(0) to now
        "yesterday" in q -> startOfDay(1) to startOfDay(0)
        "last week" in q || "past week" in q -> startOfDay(7) to now
        "last month" in q -> startOfDay(31) to now
        else -> null
    }
}

private val FILLER = setOf("show", "find", "what", "was", "that", "the", "article", "page", "site", "researched", "reading", "found", "looked", "about", "ago", "last", "week", "month", "yesterday", "today", "day", "days", "months", "weeks", "i", "me", "my")

@Composable
private fun SearchHistory(state: AppState) {
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<HistoryEntry>?>(null) }
    val task = rememberAiTask()
    Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) {
        Spacer(Modifier.height(Nexus.spacing.md))
        OutlinedTextField(q, { q = it }, label = { Text("Ask your history") }, placeholder = { Text("Show me the laptop I researched three months ago") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Nexus.spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
            NexusPrimaryButton("Search", {
                val window = timeWindow(q)
                val terms = TextTools.words(q).filter { it.length > 2 && it !in FILLER }
                results = state.store.history.filter { h ->
                    (window == null || h.time in window.first..window.second) &&
                        (terms.isEmpty() || terms.any { t -> h.title.contains(t, true) || h.url.contains(t, true) || h.keywords.any { it.startsWith(t) } })
                }.distinctBy { it.url }.take(60)
            }, icon = Icons.Filled.Search, enabled = q.isNotBlank())
            if (state.aiOn) NexusSecondaryButton("Ask AI", {
                val candidates = state.store.history.distinctBy { it.url }.take(250)
                task.run {
                    val list = candidates.withIndex().joinToString("\n") { (i, h) -> "$i | ${date(h.time)} | ${h.title} | ${hostOf(h.url)}" }
                    when (val r = state.ask(
                        "You search a person's own browsing history. Reply only with the numbers of the best matching lines, best first, comma separated, at most 10. Reply NONE if nothing fits.",
                        "Today is ${date(System.currentTimeMillis())}. Question: $q\n\nHistory:\n$list",
                    )) {
                        is AiResult.Success -> {
                            results = Regex("\\d+").findAll(r.text).mapNotNull { candidates.getOrNull(it.value.toInt()) }.toList()
                            AiResult.Success("Found ${results?.size ?: 0} matches.")
                        }
                        else -> r
                    }
                }
            }, icon = Icons.Filled.AutoAwesome, enabled = q.isNotBlank())
        }
        AiOutput(state, task, busyLabel = "Searching your history…")
        Text("Your history stays on this phone. Ask AI sends page titles from your history to the AI provider.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Nexus.spacing.sm))
    }
    val r = results
    LazyColumn(Modifier.fillMaxSize()) {
        if (r != null && r.isEmpty()) item { EmptyState("No matches", "Try fewer words, or a different time like \"last week\".") }
        items(r ?: emptyList(), key = { it.url + it.time }) { h -> HistoryRow(state, h) }
    }
}

@Composable
private fun HistoryRow(state: AppState, h: HistoryEntry) {
    NexusListRow(
        title = h.title.ifBlank { h.url },
        supporting = hostOf(h.url) + " · " + timeAgo(h.time),
        icon = Icons.Filled.History,
        onClick = { state.go(h.url) },
        trailing = { NexusIconButton(Icons.Filled.Delete, "Delete ${h.title} from history", { state.store.removeHistory(h) }) },
    )
}

@Composable
private fun Timeline(state: AppState) {
    val days = remember(state.store.history.size) {
        state.store.history.take(1500).groupBy { dayLabel(it.time) }.entries.toList()
    }
    var replay by remember { mutableStateOf<List<HistoryEntry>?>(null) }
    if (days.isEmpty()) { EmptyState("No history yet", "Pages you visit show up here, grouped by day and session."); return }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
        days.forEach { (day, entries) ->
            item(key = "d$day") { SectionHeader(day) }
            entries.groupBy { it.sessionId }.forEach { (sid, session) ->
                item(key = "s$day$sid") {
                    NexusCard(modifier = Modifier.padding(bottom = Nexus.spacing.md)) {
                        val kws = session.flatMap { it.keywords.take(3) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(4).map { it.key }
                        Text(
                            "Session at ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(session.last().time))} · ${session.size} pages",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (kws.isNotEmpty()) Text("About " + kws.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        session.distinctBy { it.url }.take(4).forEach { h ->
                            Text("• " + h.title.ifBlank { h.url }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.padding(top = Nexus.spacing.xxs))
                        }
                        Spacer(Modifier.height(Nexus.spacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                            NexusSecondaryButton("Restore tabs", {
                                state.browser.openAll(session.distinctBy { it.url }.take(12).map { SavedLink(it.url, it.title) }.reversed())
                                state.toBrowser()
                            }, icon = Icons.Filled.Restore)
                            NexusSecondaryButton("Replay", { replay = session.reversed() }, icon = Icons.Filled.Replay)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
    }
    replay?.let { journey ->
        AlertDialog(
            onDismissRequest = { replay = null },
            title = { Text("Your research journey") },
            text = {
                LazyColumn {
                    items(journey.withIndex().toList()) { (i, h) ->
                        Text("${i + 1}. ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(h.time))}  ${h.title.ifBlank { h.url }}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Nexus.spacing.xs))
                    }
                }
            },
            confirmButton = { NexusTextButton("Close", { replay = null }) },
        )
    }
}

@Composable
private fun Versions(state: AppState) {
    val byUrl = remember(state.store.snapshots.size) { state.store.snapshots.groupBy { it.url }.filterValues { it.size >= 2 }.entries.toList() }
    var compare by remember { mutableStateOf<Pair<PageSnapshot, PageSnapshot>?>(null) }
    if (!state.settings.savePageVersions) { EmptyState("Page versions are off", "Turn on \"Save page versions\" in Settings to compare how pages change."); return }
    if (byUrl.isEmpty()) { EmptyState("No changed pages yet", "When you revisit a page and its text has changed, you can compare the versions here."); return }
    LazyColumn(Modifier.fillMaxSize()) {
        items(byUrl, key = { it.key }) { (url, versions) ->
            NexusListRow(
                title = versions.first().title.ifBlank { url },
                supporting = "${versions.size} versions · newest ${timeAgo(versions.first().time)}",
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                onClick = { compare = versions[1] to versions[0] },
            )
        }
    }
    compare?.let { (old, new) ->
        val diff = remember(old, new) { TextTools.diffSentences(old.text, new.text) }
        AlertDialog(
            onDismissRequest = { compare = null },
            title = { Text("What changed since ${timeAgo(old.time)}") },
            text = {
                LazyColumn {
                    item { Text("Added (${diff.added.size})", style = MaterialTheme.typography.titleSmall, color = Nexus.extra.success) }
                    items(diff.added) { Text("+ $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Nexus.spacing.xxs)) }
                    item { Spacer(Modifier.height(Nexus.spacing.md)); Text("Removed (${diff.removed.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error) }
                    items(diff.removed) { Text("− $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Nexus.spacing.xxs)) }
                }
            },
            confirmButton = { NexusTextButton("Close", { compare = null }) },
        )
    }
}

private fun dayLabel(ms: Long): String {
    val d = Calendar.getInstance().apply { timeInMillis = ms }
    val today = Calendar.getInstance()
    val diff = today.get(Calendar.DAY_OF_YEAR) - d.get(Calendar.DAY_OF_YEAR) + 365 * (today.get(Calendar.YEAR) - d.get(Calendar.YEAR))
    return when (diff) { 0 -> "Today"; 1 -> "Yesterday"; else -> SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(ms)) }
}

private fun date(ms: Long) = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ms))
