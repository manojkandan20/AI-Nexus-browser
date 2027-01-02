package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AntLane
import com.manoj.nexus.ui.AntState
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen

private fun count(n: Int, one: String, many: String = one + "s") = if (n == 1) "1 $one" else "$n $many"

/** Tasks: what Nexus is doing now, what it watches for you, and what it can repeat. */
@Composable
fun TasksScreen(state: AppState) {
    val life = state.life
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Tasks", onBack = { state.back() })
        LazyColumn(Modifier.weight(1f).padding(horizontal = Nexus.spacing.gutter)) {
            item {
                SectionHeader(if (state.ant is AntState.Found) "Ready for you" else "Working now")
                state.task?.let { t -> NexusListRow(t.goal, supporting = t.status, icon = Icons.Filled.Checklist, onClick = { state.open(Screen.Agent(t.goal)) }) }
                if (state.ant is AntState.Idle) { if (state.task == null) Text(
                    "Nothing running. Give Nexus a task and its progress shows here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ) } else AntLane(state.ant, onOpenResults = { state.open(Screen.Research) }, showAnt = state.settings.mascotEnabled)
            }
            if (state.researchText.isNotBlank()) item {
                NexusListRow("Latest research", supporting = state.researchGoal.ifBlank { "What Nexus found last" }, icon = Icons.Filled.TravelExplore, onClick = { state.open(Screen.Research) })
            }
            item { SectionHeader("Watching") }
            item {
                val changed = life.watches.count { it.lastChange.isNotBlank() }
                val line = when {
                    life.watches.isEmpty() -> "Open Nexus on a page to watch it for changes"
                    changed > 0 -> "${count(life.watches.size, "page")}, $changed changed"
                    else -> "${count(life.watches.size, "page")}, no changes"
                }
                NexusListRow("Pages", supporting = line, icon = Icons.Filled.NotificationsActive, onClick = { state.open(Screen.Watches) })
            }
            item {
                val n = state.store.prices.map { it.url }.distinct().size
                NexusListRow("Prices", supporting = if (n == 0) "Prices of products you look at" else count(n, "product"), icon = Icons.Filled.ShoppingCart, onClick = { state.open(Screen.Shopping) })
            }
            item { NexusListRow("Opportunities", supporting = "Jobs, events and trends for your goals", icon = Icons.Filled.Radar, onClick = { state.open(Screen.Radar) }) }
            item { SectionHeader("Saved routines") }
            items(life.skills.take(4), key = { it.id }) { k ->
                NexusListRow(k.name, supporting = count(k.steps.size, "step"), icon = Icons.Filled.AccountTree, onClick = { state.open(Screen.SkillDetail(k.id)) })
            }
            item { NexusListRow("All routines", supporting = "Run, change or teach a new one", icon = Icons.Filled.Add, onClick = { state.open(Screen.Skills) }) }
            item { Spacer(Modifier.height(Nexus.spacing.xl)) }
        }
        Box(Modifier.padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.md)) {
            NexusPrimaryButton("Give Nexus a task", { state.open(Screen.Agent()) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
        }
    }
}

/** Library: everything you have kept, and what Nexus knows about you. */
@Composable
fun LibraryScreen(state: AppState) {
    val store = state.store
    val goals = state.life.goals.count { !it.archived }
    val open = store.workspaces.count { !it.done }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Library", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item { NexusListRow("Goals", supporting = if (goals == 0) "Steps, budget and notes in one place" else "$goals active", icon = Icons.Filled.Flag, onClick = { state.open(Screen.Goals) }) }
            item { NexusListRow("Workspaces", supporting = if (open == 0) "Research saved by topic" else count(open, "open workspace"), icon = Icons.Filled.Folder, onClick = { state.open(Screen.Workspaces) }) }
            item { NexusListRow("Bookmarks", supporting = if (store.bookmarks.isEmpty()) "Pages you save" else count(store.bookmarks.size, "page"), icon = Icons.Filled.Bookmarks, onClick = { state.open(Screen.Bookmarks) }) }
            item { NexusListRow("Clipboard", supporting = "Text and links you've saved", icon = Icons.Filled.ContentPaste, onClick = { state.open(Screen.Clipboard) }) }
            item { SectionHeader("Look back") }
            item { NexusListRow("History", supporting = "Find a page, or see how it changed", icon = Icons.Filled.History, onClick = { state.open(Screen.TimeTravel) }) }
            item { NexusListRow("Past sessions", supporting = "Replay what you looked at, in order", icon = Icons.Filled.Route, onClick = { state.open(Screen.Journeys) }) }
            item { NexusListRow("Learning", supporting = "Your paths and quizzes", icon = Icons.Filled.School, onClick = { state.open(Screen.Paths) }) }
            item { SectionHeader("You") }
            item { NexusListRow("What Nexus knows", supporting = "See it, change it or delete it", icon = Icons.Filled.Person, onClick = { state.open(Screen.Twin) }) }
            item { NexusListRow("All modules", supporting = "Every tool, by name", icon = Icons.Filled.Dashboard, onClick = { state.open(Screen.Modules) }) }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}
