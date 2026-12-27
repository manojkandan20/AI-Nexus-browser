package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.manoj.nexus.ai.TabOrganizer
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.Workspace
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AppState

/** AI Self-Organizing Tabs (4): grouped by topic, duplicates found, idle tabs archived, saved as workspaces. */
@Composable
fun TabsScreen(state: AppState) {
    val browser = state.browser
    var grouped by remember { mutableStateOf(true) }
    val tabs = browser.tabs.toList()
    val allKw = remember(tabs.map { it.keywords }) {
        tabs.flatMap { it.keywords.take(4) }.groupingBy { it }.eachCount()
    }
    val groups = remember(tabs, allKw, grouped) {
        if (!grouped) mapOf("All tabs" to tabs)
        else tabs.groupBy { t -> if (t.isHome) "New tabs" else TabOrganizer.groupKey(t.title, t.url, t.keywords, allKw) }
    }
    val dupes = browser.duplicateCount()

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        var more by remember { mutableStateOf(false) }
        NexusTopBar(if (tabs.size == 1) "1 tab" else "${tabs.size} tabs", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Add, "New tab", { browser.newTab(); state.toBrowser() })
            Box {
                NexusIconButton(Icons.Filled.MoreVert, "More tab actions", { more = true })
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    DropdownMenuItem(
                        text = { Text("Save all as a workspace") },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        onClick = {
                            more = false
                            val links = browser.currentLinks()
                            if (links.isEmpty()) state.announce("Open some pages first")
                            else {
                                val topic = allKw.entries.maxByOrNull { it.value }?.key?.replaceFirstChar(Char::uppercase) ?: "Research"
                                state.store.upsertWorkspace(Workspace(NexusStore.newId(), "$topic session", "", links, "", System.currentTimeMillis()))
                                state.announce("Saved ${links.size} tabs as a workspace")
                            }
                        },
                        modifier = Modifier.heightIn(min = Nexus.sizes.touchTarget),
                    )
                    DropdownMenuItem(
                        text = { Text("Close all tabs") },
                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                        onClick = { more = false; browser.closeAll(); state.toBrowser() },
                        modifier = Modifier.heightIn(min = Nexus.sizes.touchTarget),
                    )
                }
            }
        }
        // Two clear controls: how tabs are shown, and one "tidy up" action that does the safe clean-ups together.
        Row(
            Modifier.padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm),
        ) {
            NexusChip("Group by topic", grouped, { grouped = !grouped })
            ActionChip(if (dupes > 0) "Tidy up ($dupes duplicates)" else "Tidy up", {
                val closed = browser.closeDuplicates()
                val archivedNow = browser.archiveInactive()
                state.announce(
                    if (closed + archivedNow == 0) "Nothing to tidy: no duplicates or tabs idle for 2 hours"
                    else "Closed $closed duplicates and archived $archivedNow idle tabs",
                )
            }, icon = Icons.Filled.CleaningServices)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            groups.forEach { (name, list) ->
                item(key = "g-$name") {
                    Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) {
                        SectionHeader("$name · ${list.size}")
                        if (grouped && list.size > 1) {
                            Text(
                                TabOrganizer.sessionSummary(list.map { it.title }, list.flatMap { it.keywords }.distinct()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(list, key = { "t-" + it.id }) { t ->
                    val active = t.id == browser.activeId
                    NexusListRow(
                        title = (if (active) "Current: " else "") + (if (t.isHome) "Home" else t.title.ifBlank { t.url }),
                        supporting = if (t.isHome) "New tab" else hostOf(t.url) + " · " + timeAgo(t.lastActive),
                        icon = if (t.isHome) Icons.Filled.Home else Icons.Filled.Language,
                        onClick = { browser.switchTo(t); state.toBrowser() },
                        modifier = Modifier.semantics { selected = active },
                        trailing = {
                            if (!t.isHome) NexusIconButton(Icons.Filled.Archive, "Archive ${t.title}", { browser.archive(t) })
                            NexusIconButton(Icons.Filled.Close, "Close ${t.title.ifBlank { "tab" }}", { browser.close(t) })
                        },
                    )
                }
            }
            if (browser.archived.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) {
                        SectionHeader("Archived · ${browser.archived.size}")
                        InfoBanner("Archived tabs free up memory. Tap one to bring it back.")
                    }
                }
                items(browser.archived.toList(), key = { "a-" + it.url + it.archivedAt }) { a ->
                    NexusListRow(title = a.title.ifBlank { a.url }, supporting = "Archived " + timeAgo(a.archivedAt), icon = Icons.Filled.Unarchive,
                        onClick = { browser.restoreArchived(a); state.toBrowser() })
                }
            }
            if (state.store.lastSession.isNotEmpty()) item {
                Column(Modifier.padding(horizontal = Nexus.spacing.gutter)) {
                    SectionHeader("Last session")
                    NexusListRow(
                        title = if (state.store.lastSession.size == 1) "Restore 1 tab" else "Restore ${state.store.lastSession.size} tabs",
                        icon = Icons.Filled.Restore,
                        onClick = { browser.openAll(state.store.lastSession.toList()); state.toBrowser() },
                    )
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}
