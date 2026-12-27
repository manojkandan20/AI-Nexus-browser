package com.manoj.nexus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.ConfidenceMeter
import com.manoj.nexus.ai.ConfidenceReport
import com.manoj.nexus.ai.OwnershipInputs
import com.manoj.nexus.ai.OwnershipSimulator
import com.manoj.nexus.ai.WhatIfInputs
import com.manoj.nexus.ai.WhatIfLab
import com.manoj.nexus.designsystem.*
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import java.util.Calendar
import kotlin.math.roundToInt

/** 18. What-if lab, 2. Future simulator and 6. Confidence meter, under one "Decide" roof. */
@Composable
fun DecisionLabScreen(state: AppState, start: Int) {
    var tab by remember { mutableIntStateOf(start) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Decision lab", onBack = { state.back() })
        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            listOf("What-if", "Ownership", "Confidence").forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        when (tab) {
            0 -> WhatIfTab(state)
            1 -> OwnershipTab(state)
            else -> ConfidenceTab(state)
        }
    }
}

/** A labelled slider that reads its value aloud as it changes. */
@Composable
fun ValueSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, format: (Float) -> String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(format(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value, onChange, valueRange = range, steps = steps, modifier = Modifier.semantics { contentDescription = label; stateDescription = format(value) })
    }
}

@Composable
private fun WhatIfTab(state: AppState) {
    var i by remember { mutableStateOf(WhatIfInputs(investment = state.whatIfInvestment ?: 2_000_000.0)) }
    val task = rememberAiTask()
    val outcomes = remember(i) { WhatIfLab.scenarios(i) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
        item {
            Text("Move the sliders and the outcome updates. Example: a business with ₹20 lakh.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.sm))
            SectionHeader("Your numbers")
            ValueSlider("Investment", i.investment.toFloat(), 100_000f..10_000_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(investment = (it / 50_000).roundToInt() * 50_000.0) }
            ValueSlider("Rent per month", i.rentPerMonth.toFloat(), 0f..300_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(rentPerMonth = (it / 1000).roundToInt() * 1000.0) }
            ValueSlider("Staff", i.staff.toFloat(), 0f..30f, steps = 29, format = { "${it.roundToInt()} people" }) { i = i.copy(staff = it.roundToInt()) }
            ValueSlider("Salary per person", i.salaryPerStaff.toFloat(), 8_000f..80_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(salaryPerStaff = (it / 500).roundToInt() * 500.0) }
            ValueSlider("Price per order", i.pricePerOrder.toFloat(), 20f..3_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(pricePerOrder = (it / 10).roundToInt() * 10.0) }
            ValueSlider("Customers per day", i.customersPerDay.toFloat(), 0f..600f, format = { "${it.roundToInt()}" }) { i = i.copy(customersPerDay = it.roundToInt()) }
            ValueSlider("Other costs per month", i.otherCostsPerMonth.toFloat(), 0f..300_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(otherCostsPerMonth = (it / 1000).roundToInt() * 1000.0) }
            ValueSlider("Cost of goods", i.costOfGoodsPercent.toFloat(), 0f..90f, format = { "${it.roundToInt()}% of sales" }) { i = i.copy(costOfGoodsPercent = it.roundToInt().toDouble()) }

            SectionHeader("Outcomes")
            Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                outcomes.forEach { o ->
                    NexusCard(Modifier.weight(1f)) {
                        Text(o.name, style = MaterialTheme.typography.labelLarge)
                        Text(WhatIfLab.money(o.profit), style = MaterialTheme.typography.titleMedium, color = if (o.profit >= 0) Nexus.extra.success else MaterialTheme.colorScheme.error)
                        Text("a month", style = MaterialTheme.typography.bodySmall)
                        Text(o.breakEvenMonths?.let { "Pays back in $it mo" } ?: o.runwayMonths?.let { "Money lasts $it mo" } ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            SectionHeader("What this means")
            WhatIfLab.explain(i).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
            Spacer(Modifier.height(Nexus.spacing.md))
            NexusSecondaryButton("Ask Nexus what to watch out for", {
                task.run { state.ask("You are a careful business advisor. Explain the biggest risks and two ways to improve these numbers. Short bullets. Say these are estimates.",
                    "Scenario inputs: $i\nOutcomes: ${outcomes.joinToString { "${it.name}: profit ${it.profit.roundToInt()}/month" }}") }
            }, icon = Icons.Filled.AutoAwesome)
            AiOutput(state, task, busyLabel = "Thinking it through…")
            Spacer(Modifier.height(Nexus.spacing.xxl))
        }
    }
}

@Composable
private fun OwnershipTab(state: AppState) {
    var i by remember { mutableStateOf(OwnershipInputs()) }
    val r = remember(i) { OwnershipSimulator.run(i) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
        item {
            Text("Before you buy, see what it really costs to own. Example: a laptop.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.sm))
            ValueSlider("Price", i.price.toFloat(), 5_000f..300_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(price = (it / 500).roundToInt() * 500.0) }
            ValueSlider("Years you'll keep it", i.years.toFloat(), 1f..8f, steps = 6, format = { "${it.roundToInt()} years" }) { i = i.copy(years = it.roundToInt()) }
            ValueSlider("Repairs per year", i.repairPerYear.toFloat(), 0f..30_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(repairPerYear = (it / 250).roundToInt() * 250.0) }
            ValueSlider("Battery wear per year", i.batteryLossPerYear.toFloat(), 0f..30f, format = { "${it.roundToInt()}%" }) { i = i.copy(batteryLossPerYear = it.roundToInt().toDouble()) }
            ValueSlider("Resale value at the end", i.resalePercentAfter.toFloat(), 0f..80f, format = { "${it.roundToInt()}% of price" }) { i = i.copy(resalePercentAfter = it.roundToInt().toDouble()) }
            ValueSlider("Upgrade in year 2 (RAM, storage)", i.upgradeCost.toFloat(), 0f..30_000f, format = { WhatIfLab.money(it.toDouble()) }) { i = i.copy(upgradeCost = (it / 500).roundToInt() * 500.0) }
            SectionHeader("Result")
            Text(WhatIfLab.money(r.totalCost), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            r.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            SectionHeader("Cost and battery by year")
            val primary = MaterialTheme.colorScheme.primary; val success = Nexus.extra.success
            Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = r.years.joinToString("; ") { "Year ${it.year}: ${WhatIfLab.money(it.cumulativeCost)}, battery ${it.batteryHealth.roundToInt()}%" } }) {
                val maxCost = r.years.maxOf { it.cumulativeCost }.coerceAtLeast(1.0)
                val bw = size.width / (r.years.size * 2f)
                r.years.forEachIndexed { k, y ->
                    val h = (y.cumulativeCost / maxCost * size.height * 0.9).toFloat()
                    drawRect(primary, topLeft = Offset(bw * (2 * k + 0.5f), size.height - h), size = androidx.compose.ui.geometry.Size(bw, h))
                    val bh = (y.batteryHealth / 100 * size.height * 0.9).toFloat()
                    drawRect(success.copy(alpha = 0.7f), topLeft = Offset(bw * (2 * k + 1.5f) - bw * 0.3f, size.height - bh), size = androidx.compose.ui.geometry.Size(bw * 0.3f, bh))
                }
            }
            Text("Tall bars: total cost so far. Thin bars: battery health.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NexusTextButton("Compare several options side by side", { state.open(Screen.Simulator) })
            Spacer(Modifier.height(Nexus.spacing.xxl))
        }
    }
}

@Composable
private fun ConfidenceTab(state: AppState) {
    val hasResearch = state.researchText.isNotBlank()
    val report = remember(state.researchText, state.researchSources) {
        if (!hasResearch) null else ConfidenceMeter.assess(state.researchGoal, state.researchText, state.researchSources.map { it.url }, state.researchSources.map { it.title }, Calendar.getInstance().get(Calendar.YEAR))
    }
    val page = state.browser.active?.page
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
        item {
            Spacer(Modifier.height(Nexus.spacing.sm))
            Text("Every answer gets an indicator you can question: where it came from, how fresh it is, whether sources agree, and what's missing. It's an explanation, not a guarantee.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (report != null) {
                SectionHeader("Latest answer: ${state.researchGoal.take(50)}")
                ConfidenceCard(report)
            } else {
                EmptyState("No answer to check yet", "Ask something in Nexus Search or run the investigator. Its confidence shows here and under the answer.", actionLabel = "Open Nexus Search", onAction = { state.open(Screen.Search("")) })
            }
            if (page != null) {
                SectionHeader("This page: ${page.title.take(40)}")
                val pr = remember(page) { ConfidenceMeter.assess(page.title, page.text.take(4000), listOf(page.url), listOf(page.text.take(4000)), Calendar.getInstance().get(Calendar.YEAR)) }
                ConfidenceCard(pr)
            }
            Spacer(Modifier.height(Nexus.spacing.xxl))
        }
    }
}

/** 6. The explainable confidence indicator, shared by Nexus Search, the investigator and the lab. */
@Composable
fun ConfidenceCard(r: ConfidenceReport, compact: Boolean = false) {
    var open by remember(r) { mutableStateOf(!compact) }
    NexusCard(Modifier.fillMaxWidth(), onClick = if (compact) ({ open = !open }) else null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Icon(Icons.Filled.Speed, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Nexus.spacing.sm))
            Text("Overall confidence", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${r.overall}% · ${ConfidenceMeter.level(r.overall)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(progress = { r.overall / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs))
        if (compact && !open) Text("Tap to see why", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (open) {
            r.factors.forEach { f ->
                Row(Modifier.padding(top = Nexus.spacing.xs).semantics(mergeDescendants = true) {}) {
                    Column(Modifier.weight(1f)) {
                        Text(f.label, style = MaterialTheme.typography.bodyMedium)
                        Text(f.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(f.level, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (r.couldChange.isNotEmpty()) {
                Text("What could change this", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Nexus.spacing.sm))
                r.couldChange.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Suppress("unused")
private fun isSuccess(r: AiResult?) = r is AiResult.Success
