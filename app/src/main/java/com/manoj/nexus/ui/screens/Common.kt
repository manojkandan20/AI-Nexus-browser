package com.manoj.nexus.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Holds one AI request's state so a screen can show loading, the answer, or why there is none. */
@Stable
class AiTask(private val scope: CoroutineScope) {
    var running by mutableStateOf(false)
        private set
    var result by mutableStateOf<AiResult?>(null)
        private set

    fun run(block: suspend () -> AiResult) {
        if (running) return
        running = true
        result = null
        com.manoj.nexus.designsystem.AiActivity.running++
        scope.launch {
            try {
                result = try { block() } catch (e: Exception) { AiResult.Failure("Something went wrong.", e.javaClass.simpleName + ": " + e.message) }
            } finally {
                running = false
                com.manoj.nexus.designsystem.AiActivity.running--
            }
        }
    }

    fun clear() { result = null }

    /** Shows a result that was worked out elsewhere, using the same views. */
    fun show(r: AiResult) { result = r }
}

@Composable
fun rememberAiTask(): AiTask {
    val scope = rememberCoroutineScope()
    return remember { AiTask(scope) }
}

/** Renders an AI result in a consistent, accessible way. [offline] is shown when no AI is set up. */
@Composable
fun AiOutput(state: AppState, task: AiTask, offline: (@Composable () -> Unit)? = null, busyLabel: String = "Thinking…") {
    when {
        task.running -> Row(
            Modifier
                .padding(vertical = Nexus.spacing.md)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite; contentDescription = busyLabel },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(Nexus.sizes.icon))
            Spacer(Modifier.width(Nexus.spacing.md))
            Text(busyLabel, style = MaterialTheme.typography.bodyMedium)
        }
        else -> when (val r = task.result) {
            null -> {}
            is AiResult.Success -> Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    "From ${state.ai.name}. AI can be wrong, so check anything important.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Nexus.spacing.sm))
                SelectionContainer { RichText(r.text) }
            }
            AiResult.NotConfigured -> {
                if (offline != null) offline() else InfoBanner(
                    if (state.settings.aiConfigured) "AI is paused because sending page text is turned off." else "AI isn't connected yet. Add your Anthropic API key to turn it on.",
                    actionLabel = "Connect AI",
                    onAction = { state.open(Screen.Settings) },
                )
            }
            is AiResult.Refused -> InfoBanner(r.reason, icon = Icons.Filled.ErrorOutline)
            is AiResult.Failure -> FailureView(state, r)
        }
    }
}

/** An error the person can act on: a plain sentence, what to do, and the technical detail on request. */
@Composable
private fun FailureView(state: AppState, f: AiResult.Failure) {
    var open by remember { mutableStateOf(false) }
    Column {
        InfoBanner(f.message, icon = Icons.Filled.ErrorOutline, actionLabel = "Settings", onAction = { state.open(Screen.Settings) })
        if (f.detail != null) {
            com.manoj.nexus.designsystem.NexusTextButton(if (open) "Hide details" else "Show details", { open = !open })
            if (open) SelectionContainer {
                Text(f.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Very small Markdown renderer: headings, bullets and paragraphs, so AI answers read well. */
@Composable
fun RichText(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        text.lines().forEach { raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(Nexus.spacing.sm))
                line.startsWith("#") -> Text(
                    line.trimStart('#', ' ').replace("**", ""),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Nexus.spacing.sm).semantics { heading() },
                )
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") || line.trimStart().startsWith("• ") ->
                    Row(Modifier.padding(start = Nexus.spacing.sm, top = Nexus.spacing.xxs)) {
                        Text("•", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.width(Nexus.spacing.sm))
                        Text(line.trimStart().drop(2).replace("**", ""), style = MaterialTheme.typography.bodyLarge)
                    }
                else -> Text(line.replace("**", ""), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Page text sent to the AI is capped so requests stay fast and affordable. */
fun clip(text: String, max: Int = 40_000) = if (text.length <= max) text else text.take(max) + "\n[page text cut for length]"

fun timeAgo(ms: Long): String {
    val d = (System.currentTimeMillis() - ms) / 1000
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60} min ago"
        d < 86_400 -> "${d / 3600} h ago"
        d < 7 * 86_400 -> "${d / 86_400} days ago"
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(ms))
    }
}
