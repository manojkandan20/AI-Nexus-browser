package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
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
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.data.Workspace
import com.manoj.nexus.designsystem.ActionChip
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusListRow
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.ToggleRow
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen

/** Topic workspaces with one-tap restore (4) and the Meeting and Research Workspace (14). */
@Composable
fun WorkspacesScreen(state: AppState) {
    val list = state.store.workspaces
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Workspaces", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Add, "New workspace", {
                val w = Workspace(NexusStore.newId(), "New workspace", "", state.browser.currentLinks(), "", System.currentTimeMillis())
                state.store.upsertWorkspace(w); state.open(Screen.WorkspaceDetail(w.id))
            })
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (list.isEmpty()) item { EmptyState("No workspaces yet", "Start a task with the agent, or save your open tabs from the Tabs screen.", actionLabel = "Start a task", onAction = { state.open(Screen.Agent()) }) }
            val open = list.filter { !it.done }; val done = list.filter { it.done }
            if (open.isNotEmpty()) item { SectionHeader("In progress", Modifier.padding(horizontal = Nexus.spacing.gutter)) }
            items(open, key = { it.id }) { w -> WorkspaceRow(state, w) }
            if (done.isNotEmpty()) item { SectionHeader("Done", Modifier.padding(horizontal = Nexus.spacing.gutter)) }
            items(done, key = { it.id }) { w -> WorkspaceRow(state, w) }
        }
    }
}

@Composable
private fun WorkspaceRow(state: AppState, w: Workspace) {
    NexusListRow(
        title = w.name,
        supporting = "${w.links.size} pages · " + timeAgo(w.createdAt),
        icon = if (w.done) Icons.Filled.CheckCircle else Icons.Filled.Folder,
        onClick = { state.open(Screen.WorkspaceDetail(w.id)) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceDetailScreen(state: AppState, id: Long) {
    val w = state.store.workspaces.firstOrNull { it.id == id }
    if (w == null) { EmptyState("Workspace not found", "It may have been deleted."); return }
    var name by remember(id) { mutableStateOf(w.name) }
    var notes by remember(id) { mutableStateOf(w.notes) }
    var confirmDelete by remember { mutableStateOf(false) }
    val task = rememberAiTask()
    fun save(update: Workspace = w) = state.store.upsertWorkspace(update.copy(name = name.ifBlank { "Workspace" }, notes = notes))

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar(w.name, onBack = { save(); state.back() }) {
            NexusIconButton(Icons.Filled.Delete, "Delete workspace", { confirmDelete = true })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (w.goal.isNotBlank()) Text("Goal: ${w.goal}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.sm))
                ToggleRow("Mark as done", w.done, { save(w.copy(done = it)) }, supporting = "Done workspaces stop appearing in your briefing.")
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusPrimaryButton("Open all ${w.links.size} pages", { save(); state.browser.openAll(w.links); state.toBrowser() }, icon = Icons.AutoMirrored.Filled.OpenInNew, enabled = w.links.isNotEmpty())
                Spacer(Modifier.height(Nexus.spacing.sm))
                NexusSecondaryButton("Add my open tabs", { save(w.copy(links = (w.links + state.browser.currentLinks()).distinctBy { it.url })) })
                SectionHeader("Notes")
                OutlinedTextField(notes, { notes = it }, minLines = 4, modifier = Modifier.fillMaxWidth(), label = { Text("Notes, decisions, to-dos") })
                NexusTextButton("Save notes", { save(); state.announce("Notes saved") })
                SectionHeader("Make something from it")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    listOf(
                        "Research summary" to "Write a research summary with the key findings and open questions.",
                        "Meeting prep notes" to "Write meeting preparation notes: context, talking points, questions to ask, and risks.",
                        "Action items" to "Extract a checklist of action items with suggested owners and due dates.",
                        "Presentation outline" to "Draft a 6 to 8 slide presentation outline with a title and 3 bullets per slide.",
                        "Report" to "Write a one-page report with an introduction, findings, recommendation and next steps.",
                        "Decision canvas" to "Lay out the options as a decision canvas: for each option the benefits, costs, risks and a 1 to 5 score, then a recommendation.",
                    ).forEach { (label, instruction) ->
                        ActionChip(label, {
                            save()
                            task.run {
                                state.ask(
                                    "You turn a research workspace into a useful document. Use only what's given; say what is missing. Short Markdown.",
                                    "$instruction\n\nWorkspace: $name\nGoal: ${w.goal}\nNotes:\n$notes\n\nPages:\n" +
                                        w.links.joinToString("\n") { "- ${it.title} (${it.url})" } +
                                        "\n\nOpen page text:\n" + openText(state, w.links),
                                )
                            }
                        })
                    }
                }
                AiOutput(state, task, busyLabel = "Writing…")
                SectionHeader("Pages · ${w.links.size}")
            }
            items(w.links, key = { it.url }) { l ->
                NexusListRow(l.title.ifBlank { l.url }, supporting = hostOf(l.url), icon = Icons.Filled.Language, onClick = { save(); state.go(l.url, newTab = true) },
                    trailing = { NexusIconButton(Icons.Filled.Delete, "Remove ${l.title}", { save(w.copy(links = w.links - l)) }) })
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this workspace?") },
        text = { Text("\"${w.name}\" and its notes will be deleted. The pages stay in your history.") },
        confirmButton = { NexusTextButton("Delete", { state.store.removeWorkspace(w); confirmDelete = false; state.back() }) },
        dismissButton = { NexusTextButton("Cancel", { confirmDelete = false }) },
    )
}

private fun openText(state: AppState, links: List<SavedLink>): String {
    val urls = links.map { it.url }.toSet()
    return state.browser.tabs.mapNotNull { it.page }.filter { it.url in urls }.take(4).joinToString("\n\n") { "${it.title}:\n${clip(it.text, 6000)}" }
}
