package com.manoj.nexus.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.PriceExtractor
import com.manoj.nexus.ai.ScenarioOption
import com.manoj.nexus.ai.Simulator
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.MemoryKind
import com.manoj.nexus.designsystem.EmptyState
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusCard
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.ui.AppState

// ===================================================================================== Simulator (18)

private class OptionInput(name: String, upfront: String, monthly: String, resale: String) {
    var name by mutableStateOf(name)
    var upfront by mutableStateOf(upfront)
    var monthly by mutableStateOf(monthly)
    var resale by mutableStateOf(resale)
    fun toOption() = ScenarioOption(
        name.ifBlank { "Option" },
        upfront.replace(",", "").toDoubleOrNull() ?: 0.0,
        monthly.replace(",", "").toDoubleOrNull() ?: 0.0,
        (resale.toDoubleOrNull() ?: 0.0) / 100.0,
    )
}

@Composable
fun SimulatorScreen(state: AppState) {
    val options = remember {
        mutableStateListOf(
            OptionInput("Buy a laptop", "80000", "300", "35"),
            OptionInput("Rent a laptop", "0", "3500", "0"),
        )
    }
    var months by remember { mutableFloatStateOf(24f) }
    var question by remember { mutableStateOf("What happens if I buy this laptop instead of renting it?") }
    val task = rememberAiTask()
    val results = Simulator.run(options.map { it.toOption() }, months.toInt())
    val colors = listOf(MaterialTheme.colorScheme.primary, Nexus.extra.aiAccent, Nexus.extra.warning)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Future simulator", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(question, { question = it }, label = { Text("Your question") }, modifier = Modifier.fillMaxWidth())
                SectionHeader("Options")
            }
            items(options.size) { i ->
                val o = options[i]
                NexusCard(modifier = Modifier.padding(bottom = Nexus.spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = colors[i % colors.size], shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.size(16.dp)) {}
                        Spacer(Modifier.width(Nexus.spacing.sm))
                        OutlinedTextField(o.name, { o.name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                        if (options.size > 2) NexusIconButton(Icons.Filled.Delete, "Remove ${o.name}", { options.removeAt(i) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NumberField("Upfront ₹", o.upfront, { o.upfront = it }, Modifier.weight(1f))
                        NumberField("Monthly ₹", o.monthly, { o.monthly = it }, Modifier.weight(1f))
                        NumberField("Resale %", o.resale, { o.resale = it }, Modifier.weight(0.8f))
                    }
                }
            }
            item {
                if (options.size < 3) NexusTextButton("Add an option", { options.add(OptionInput("Option ${options.size + 1}", "0", "0", "0")) })
                Text("Time span: ${months.toInt()} months", style = MaterialTheme.typography.labelLarge)
                Slider(months, { months = it }, valueRange = 6f..120f, steps = 18, modifier = Modifier.semantics { contentDescription = "Time span"; stateDescription = "${months.toInt()} months" })
                SectionHeader("Cost over time")
                CostChart(results.map { it.byMonth }, colors, Modifier.fillMaxWidth().height(180.dp).semantics {
                    contentDescription = "Cost chart. " + results.joinToString(". ") { "${it.name} totals ${"%,.0f".format(it.totalCost)} rupees" }
                })
                results.forEachIndexed { i, r ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Nexus.spacing.xs)) {
                        Surface(color = colors[i % colors.size], shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.size(12.dp)) {}
                        Spacer(Modifier.width(Nexus.spacing.sm))
                        Text("${r.name}: ₹${"%,.0f".format(r.totalCost)} total", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (results.size >= 2) {
                    Simulator.breakEven(results[0], results[1])?.let {
                        Text("${results[0].name} becomes cheaper than ${results[1].name} after month $it.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Nexus.spacing.sm))
                    }
                    Text(Simulator.explain(results, months.toInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.sm))
                }
                Spacer(Modifier.height(Nexus.spacing.md))
                NexusPrimaryButton("Explain risks and assumptions", {
                    task.run {
                        state.ask(
                            "You help people compare future scenarios. Explain likely outcomes, hidden costs, risks and assumptions. Don't give financial advice as certainty. Short Markdown.",
                            "Question: $question\nOver ${months.toInt()} months:\n" + results.joinToString("\n") { "- ${it.name}: total ₹${"%,.0f".format(it.totalCost)}" } +
                                "\nInputs:\n" + options.joinToString("\n") { "- ${it.name}: upfront ${it.upfront}, monthly ${it.monthly}, resale ${it.resale}%" },
                        )
                    }
                }, icon = Icons.Filled.AutoAwesome)
                AiOutput(state, task)
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(value, { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
}

@Composable
private fun CostChart(series: List<List<Double>>, colors: List<Color>, modifier: Modifier) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val max = (series.flatten().maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        repeat(4) { i ->
            val y = size.height * i / 3f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        series.forEachIndexed { si, s ->
            if (s.size < 2) return@forEachIndexed
            val path = Path()
            s.forEachIndexed { i, v ->
                val x = size.width * i / (s.size - 1)
                val y = size.height - (v / max * size.height).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            // Dashed second line so the two can be told apart without colour.
            drawPath(path, colors[si % colors.size], style = Stroke(3.dp.toPx(), pathEffect = if (si == 1) PathEffect.dashPathEffect(floatArrayOf(18f, 10f)) else null))
        }
    }
}

// ===================================================================================== Shopping (10)

@Composable
fun ShoppingScreen(state: AppState) {
    val groups = state.store.prices.groupBy { it.url }.entries.toList()
    val page = state.browser.active?.page
    val task = rememberAiTask()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Price watch", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                if (!state.settings.priceWatch) InfoBanner("Price watch is off. Turn it on in Settings to record prices on product pages you visit.")
                if (page != null) {
                    SectionHeader("This page")
                    Text(page.title, style = MaterialTheme.typography.bodyLarge)
                    PriceExtractor.extract(page)?.let { (p, c) -> Text("Price found: ${PriceExtractor.format(p, c)}", style = MaterialTheme.typography.titleSmall) }
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    NexusPrimaryButton("Analyse this product", {
                        task.run {
                            state.ask(
                                "You are a shopping advisor in a browser. From the product page: summarise review sentiment (pros and cons), compare with 2 to 3 alternatives, " +
                                    "say whether the price looks fair, whether a discount is likely soon (with your uncertainty), and where coupons are usually found. " +
                                    "Never tell the person to buy now; give the trade-offs. Short Markdown. ${state.twinContext()}",
                                "Product page: ${page.title}\n${page.url}\n${clip(page.text, 20000)}",
                            )
                        }
                    }, icon = Icons.Filled.AutoAwesome)
                    AiOutput(state, task, busyLabel = "Weighing the product…")
                }
                SectionHeader("Tracked products · ${groups.size}")
                if (groups.isEmpty()) EmptyState("Nothing tracked yet", "Visit a product page and its price is recorded here, so you can see how it changes.")
            }
            items(groups, key = { it.key }) { (url, recs) ->
                val latest = recs.first()
                NexusCard(onClick = { state.go(url, newTab = true) }, modifier = Modifier.padding(bottom = Nexus.spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(latest.title.take(80), style = MaterialTheme.typography.titleSmall)
                            Text(hostOf(url) + " · " + PriceExtractor.format(latest.price, latest.currency) + " · " + timeAgo(latest.time), style = MaterialTheme.typography.bodyMedium)
                        }
                        NexusIconButton(Icons.Filled.Delete, "Stop tracking ${latest.title.take(30)}", { state.store.removePricesFor(url) })
                    }
                    Text(PriceExtractor.timing(recs.map { it.price }), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (recs.size >= 2) {
                        val pts = recs.reversed().map { it.price }
                        val c = MaterialTheme.colorScheme.primary
                        Canvas(Modifier.fillMaxWidth().height(40.dp).padding(top = Nexus.spacing.xs)) {
                            val mx = pts.max(); val mn = pts.min(); val span = (mx - mn).coerceAtLeast(1.0)
                            val path = Path()
                            pts.forEachIndexed { i, v ->
                                val x = size.width * i / (pts.size - 1); val y = size.height - ((v - mn) / span * size.height).toFloat()
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, c, style = Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

// ===================================================================================== Learning companion (19)

enum class Level(val label: String) { Beginner("Beginner"), Intermediate("Intermediate"), Expert("Expert") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(state: AppState) {
    val page = state.browser.active?.page
    var level by remember { mutableStateOf(Level.Beginner) }
    var mode by remember { mutableIntStateOf(0) }
    val task = rememberAiTask()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Learning companion", onBack = { state.back() })
        if (page == null) { EmptyState("Open something to learn from", "Any article or tutorial works. Then come back here."); return@Column }
        val cards = remember(page) { TextTools.flashcards(page.text, page.title) }
        val quiz = remember(page) { TextTools.quiz(page.text, page.title) }
        val answers = remember(page) { mutableStateMapOf<Int, Int>() }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text(page.title, style = MaterialTheme.typography.titleMedium)
                SectionHeader("Your level")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) { Level.entries.forEach { l -> NexusChip(l.label, l == level, { level = l }) } }
                SectionHeader("With AI")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    listOf(
                        "Explain it" to "Explain the main ideas step by step with one everyday example each.",
                        "Personal quiz" to "Write 5 multiple-choice questions with the answer and a one-line reason after each.",
                        "Learning path" to "Propose a learning path from here: 5 steps with what to learn and a search to find it.",
                        "Knowledge gaps" to "List what someone needs to know first to understand this page, and how to check they know it.",
                    ).forEach { (label, instruction) ->
                        NexusSecondaryButton(label, {
                            task.run { state.ask("You are a patient tutor. The learner is at ${level.label} level. Short Markdown.", "$instruction\n\nPage: ${page.title}\n${clip(page.text, 25000)}") }
                        })
                    }
                }
                AiOutput(state, task, offline = { InfoBanner("Without an AI key you can still use the flashcards and quiz below, made on your phone.") }, busyLabel = "Preparing your lesson…")
                SectionHeader("Practise")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusChip("Flashcards (${cards.size})", mode == 0, { mode = 0 })
                    NexusChip("Quiz (${quiz.size})", mode == 1, { mode = 1 })
                    NexusChip("Listen", mode == 2, { mode = 2 })
                }
                Spacer(Modifier.height(Nexus.spacing.sm))
            }
            when (mode) {
                0 -> items(cards.size) { i -> Flashcard(cards[i].front, cards[i].back) }
                1 -> {
                    items(quiz.size) { qi ->
                        val q = quiz[qi]
                        NexusCard(modifier = Modifier.padding(bottom = Nexus.spacing.sm)) {
                            Text("${qi + 1}. ${q.prompt}", style = MaterialTheme.typography.bodyLarge)
                            q.options.forEachIndexed { oi, opt ->
                                val chosen = answers[qi]
                                Row(
                                    Modifier.fillMaxWidth().selectable(selected = chosen == oi, role = Role.RadioButton, onClick = { answers[qi] = oi }).padding(vertical = Nexus.spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = chosen == oi, onClick = null)
                                    Spacer(Modifier.width(Nexus.spacing.sm))
                                    Text(opt, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            answers[qi]?.let { a ->
                                Text(
                                    if (a == q.answer) "✓ Correct" else "✗ Not quite. The answer is \"${q.options[q.answer]}\".",
                                    color = if (a == q.answer) Nexus.extra.success else MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                    item {
                        val score = answers.count { (k, v) -> quiz.getOrNull(k)?.answer == v }
                        Text("Score: $score of ${quiz.size}", style = MaterialTheme.typography.titleSmall)
                        NexusTextButton("Save my progress", {
                            state.store.remember(MemoryKind.Note, "Learned: ${page.title.take(60)} (quiz $score/${quiz.size})", page.url)
                            state.announce("Progress saved to your memory")
                        })
                    }
                }
                else -> item {
                    NexusPrimaryButton(if (state.speaking) "Stop" else "Read the key points aloud", {
                        if (state.speaking) state.stopSpeaking() else state.speak(TextTools.summarize(page.text, page.title, 8).joinToString(" "))
                    }, icon = Icons.Filled.Psychology)
                }
            }
            item { Spacer(Modifier.height(Nexus.spacing.xxl)) }
        }
    }
}

@Composable
private fun Flashcard(front: String, back: String) {
    var flipped by remember { mutableStateOf(false) }
    NexusCard(onClick = { flipped = !flipped }, modifier = Modifier.padding(bottom = Nexus.spacing.sm).semantics { stateDescription = if (flipped) "Showing answer" else "Showing question" }) {
        Text(if (flipped) "Answer" else "Fill the blank", style = MaterialTheme.typography.labelLarge, color = Nexus.extra.aiAccent)
        Text(if (flipped) back else front, style = MaterialTheme.typography.bodyLarge)
        Text(if (flipped) "Tap to see the question" else "Tap to see the answer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
