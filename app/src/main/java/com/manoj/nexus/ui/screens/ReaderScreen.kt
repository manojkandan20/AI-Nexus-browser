package com.manoj.nexus.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.readingWidth
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.ReaderView

private val LANGUAGES = listOf("English", "Hindi", "Tamil", "Telugu", "Kannada", "Malayalam", "Bengali", "Marathi", "Spanish", "French", "German", "Japanese")

/** AI Webpage Transformer (5) with the reading side of the Accessibility Companion (15). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(state: AppState, initial: ReaderView) {
    val page = state.browser.active?.page
    var view by remember { mutableStateOf(initial) }
    var scale by remember { mutableFloatStateOf(1f) }
    var showType by remember { mutableStateOf(false) }
    val dys = state.settings.dyslexiaReading
    val task = rememberAiTask()
    var language by remember { mutableStateOf("Hindi") }
    // 5. Adaptive website experience: the page reshaped for what you're trying to do.
    var adapt by remember { mutableStateOf("For my goals") }
    var voiceIndex by remember { mutableIntStateOf(0) }
    val goalWords = remember(state.life.goals.size) {
        (state.life.goals.filter { !it.archived }.map { it.title } + listOf(state.life.twin.criteria, state.life.twin.brands, state.life.twin.budgetLimit))
            .flatMap { TextTools.contentWords(it) }.filter { it.length > 3 }.toSet()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar(page?.title?.ifBlank { "Reader" } ?: "Reader", onBack = { state.back() }) {
            if (state.speaking) NexusIconButton(Icons.Filled.Stop, "Stop reading aloud", { state.stopSpeaking() })
            else NexusIconButton(Icons.AutoMirrored.Filled.VolumeUp, "Read aloud", { page?.let { state.speak(readAloudText(view, it.title, it.text, task.result)) } })
            NexusIconButton(Icons.Filled.TextFields, "Text settings", { showType = !showType })
        }
        if (page == null) {
            EmptyState("Nothing to transform yet", "Open a web page first, then come back here.")
            return@Column
        }
        ScrollableTabRow(selectedTabIndex = view.ordinal, edgePadding = Nexus.spacing.gutter) {
            ReaderView.entries.forEach { v -> Tab(selected = v == view, onClick = { view = v; task.clear() }, text = { Text(v.label) }) }
        }
        if (showType) {
            Column(Modifier.padding(horizontal = Nexus.spacing.gutter, vertical = Nexus.spacing.sm)) {
                Text("Text size ${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = scale, onValueChange = { scale = it }, valueRange = 0.8f..2f, steps = 11,
                    modifier = Modifier.semantics { contentDescription = "Text size"; stateDescription = "${(scale * 100).toInt()} percent" },
                )
                NexusChip("Dyslexia-friendly spacing", dys, { state.settings.dyslexiaReading = !dys })
            }
        }
        val body = MaterialTheme.typography.bodyLarge.let { base ->
            base.copy(
                fontSize = base.fontSize * scale,
                lineHeight = base.lineHeight * scale * (if (dys) 1.35f else 1f),
                letterSpacing = if (dys) 0.05.em else base.letterSpacing,
                fontFamily = if (dys) FontFamily.SansSerif else FontFamily.Serif,
            )
        }

        val offline: List<String> = remember(view, page) {
            when (view) {
                ReaderView.Summary -> TextTools.summarize(page.text, page.title, 6)
                ReaderView.Cards -> TextTools.summarize(page.text, page.title, 8)
                ReaderView.Steps -> TextTools.steps(page.text, page.headings)
                ReaderView.Simple -> TextTools.simplify(page.text)
                ReaderView.Outline -> page.headings
                ReaderView.Original -> page.text.split('\n').filter { it.isNotBlank() }
                ReaderView.Translate -> emptyList()
                ReaderView.Adapt -> when (adapt) {
                    "Minimal comparison" -> TextTools.sentences(page.text).filter { Regex("(₹|rs\\.?|\\$|€|£)\\s?\\d|\\d+\\s?(gb|tb|mah|mp|hz|inch|kg|hours|%)", RegexOption.IGNORE_CASE).containsMatchIn(it) }.take(20)
                    "Large cards" -> TextTools.summarize(page.text, page.title, 6)
                    "Voice" -> TextTools.summarize(page.text, page.title, 10)
                    "Simple navigation" -> page.headings.ifEmpty { TextTools.summarize(page.text, page.title, 6) }
                    else -> TextTools.sentences(page.text).sortedByDescending { st -> TextTools.contentWords(st).count { it in goalWords } }.take(12)
                }
            }
        }

        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Spacer(Modifier.height(Nexus.spacing.md))
                if (view == ReaderView.Adapt) {
                    Text("Reshape this page for what you're doing. The site isn't changed, only how you see it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        listOf("For my goals", "Minimal comparison", "Large cards", "Voice", "Simple navigation").forEach { a -> NexusChip(a, adapt == a, { adapt = a; task.clear(); voiceIndex = 0 }) }
                    }
                    if (adapt == "For my goals") Text(if (goalWords.isEmpty()) "Add a goal or fill in your Digital Twin to personalise the order." else "Most relevant to your goals first.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Nexus.spacing.xs))
                    if (adapt == "Voice") Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), modifier = Modifier.padding(top = Nexus.spacing.sm)) {
                        NexusPrimaryButton("Read part ${voiceIndex + 1}", { offline.getOrNull(voiceIndex)?.let { state.speak(it) } }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                        NexusSecondaryButton("Next", { voiceIndex = (voiceIndex + 1).coerceAtMost(offline.lastIndex.coerceAtLeast(0)); offline.getOrNull(voiceIndex)?.let { state.speak(it) } })
                    }
                    Spacer(Modifier.height(Nexus.spacing.sm))
                }
                if (view != ReaderView.Original && view != ReaderView.Outline) {
                    if (view == ReaderView.Translate) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                            LANGUAGES.forEach { l -> NexusChip(l, language == l, { language = l }) }
                        }
                        Spacer(Modifier.height(Nexus.spacing.sm))
                    }
                    NexusPrimaryButton(
                        when (view) { ReaderView.Translate -> "Translate to $language"; else -> "Transform with AI" },
                        { task.run { transform(state, view, page.title, page.text, if (view == ReaderView.Adapt) adapt else language) } },
                        icon = Icons.Filled.AutoAwesome,
                    )
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    AiOutput(state, task, offline = {
                        if (view == ReaderView.Translate) Column {
                            InfoBanner("Translation needs an AI key. You can also open the page in a translation site.")
                            NexusSecondaryButton("Open translated page", {
                                state.go("https://translate.google.com/translate?sl=auto&tl=${langCode(language)}&u=" + java.net.URLEncoder.encode(page.url, "UTF-8"), newTab = true)
                            })
                        } else InfoBanner("Showing the on-device version below. Add an AI key in Settings for a fuller rewrite.")
                    }, busyLabel = "Transforming the page…")
                    Spacer(Modifier.height(Nexus.spacing.md))
                }
                if (task.result is AiResult.Success) return@item
                if (offline.isEmpty() && view != ReaderView.Translate) {
                    EmptyState("Nothing found", if (view == ReaderView.Steps) "This page doesn't look like a how-to guide." else "This page has very little text.")
                }
                if (view != ReaderView.Translate && offline.isNotEmpty()) {
                    Text("On-device view", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(Nexus.spacing.sm))
                }
            }
            if (task.result !is AiResult.Success && view != ReaderView.Translate) {
                items(offline.withIndex().toList(), key = { it.index }) { (i, line) ->
                    Column(Modifier.readingWidth().padding(bottom = Nexus.spacing.md)) {
                        when (view) {
                            ReaderView.Cards -> NexusCard {
                                val kw = TextTools.keywords(line, limit = 2).joinToString(" · ").replaceFirstChar(Char::uppercase)
                                Text(kw, style = MaterialTheme.typography.titleSmall, color = Nexus.extra.aiAccent)
                                Spacer(Modifier.height(Nexus.spacing.xs))
                                Text(line, style = body)
                            }
                            ReaderView.Steps -> Row {
                                Text("${i + 1}.", style = body.copy(fontSize = body.fontSize), modifier = Modifier.padding(end = Nexus.spacing.sm))
                                Text(line.replace(Regex("^(step\\s*)?\\d{1,2}[.):]\\s*", RegexOption.IGNORE_CASE), ""), style = body)
                            }
                            ReaderView.Outline -> Text(line, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp * scale), modifier = Modifier.semantics { heading() })
                            ReaderView.Summary -> Text("• $line", style = body)
                            ReaderView.Adapt -> when (adapt) {
                                "Large cards" -> NexusCard { Text(line, style = body.copy(fontSize = body.fontSize * 1.3f, lineHeight = body.lineHeight * 1.3f)) }
                                "Minimal comparison" -> Text("• $line", style = body)
                                "Voice" -> Text("${i + 1}. $line", style = body, color = if (i == voiceIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                "Simple navigation" -> Text(line, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp * scale), modifier = Modifier.semantics { heading() })
                                else -> SelectionContainer { Text(line, style = body) }
                            }
                            else -> SelectionContainer { Text(line, style = body) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxxl)) }
        }
    }
}

private suspend fun transform(state: AppState, view: ReaderView, title: String, text: String, language: String): AiResult {
    val instruction = when (view) {
        ReaderView.Summary -> "Summarise this page in 5 to 7 short bullet points, then one line on who it is useful for."
        ReaderView.Cards -> "Turn this page into 5 to 8 visual cards. For each card write a Markdown heading (## Title) and 1 to 2 short sentences. Add a fitting emoji at the start of each heading."
        ReaderView.Steps -> "Turn this page into a numbered step-by-step guide with what you need first, then the steps, then common mistakes."
        ReaderView.Simple -> "Rewrite this page in plain language for a 12-year-old reader. Short sentences, everyday words, keep every important fact."
        ReaderView.Translate -> "Translate the main content of this page into $language. Keep headings. Do not add commentary."
        ReaderView.Adapt -> when (language) {
            "Minimal comparison" -> "Turn this page into a minimal comparison: a short Markdown table of the options or products with the 4 to 6 attributes that matter, then one line on which suits whom."
            "Large cards" -> "Turn this page into 4 to 6 large visual cards, each with an emoji heading (##) and one short sentence."
            "Voice" -> "Rewrite this page as a short script to be read aloud: numbered parts of 2 sentences each, no tables or symbols."
            "Simple navigation" -> "Give this page a simple navigation: a numbered list of its sections with one line each about what's in them."
            else -> "Reorder this page's information around the reader's goals and preferences: what matters to them first, then the rest, then what to ignore."
        }
        else -> "Summarise this page."
    }
    return state.ask("You transform web pages for a mobile browser's reader. Use short Markdown. ${state.twinContext()}", "$instruction\n\nTitle: $title\n\n${clip(text)}")
}

private fun readAloudText(view: ReaderView, title: String, text: String, result: AiResult?): String =
    if (result is AiResult.Success) result.text.replace(Regex("[#*•]"), "") else if (view == ReaderView.Summary) TextTools.summarize(text, title, 6).joinToString(" ") else "$title. $text"

private fun langCode(l: String) = when (l) {
    "Hindi" -> "hi"; "Tamil" -> "ta"; "Telugu" -> "te"; "Kannada" -> "kn"; "Malayalam" -> "ml"; "Bengali" -> "bn"; "Marathi" -> "mr"
    "Spanish" -> "es"; "French" -> "fr"; "German" -> "de"; "Japanese" -> "ja"; else -> "en"
}
