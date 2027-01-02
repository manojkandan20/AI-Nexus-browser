package com.manoj.nexus.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.designsystem.NexusListRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.manoj.nexus.data.SearchEngine
import com.manoj.nexus.data.SettingsStore
import com.manoj.nexus.data.WebAi
import com.manoj.nexus.designsystem.InfoBanner
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusChip
import com.manoj.nexus.designsystem.NexusIconButton
import com.manoj.nexus.designsystem.NexusPrimaryButton
import com.manoj.nexus.designsystem.NexusSecondaryButton
import com.manoj.nexus.designsystem.NexusTextButton
import com.manoj.nexus.designsystem.NexusTopBar
import com.manoj.nexus.designsystem.SectionHeader
import com.manoj.nexus.designsystem.ThemeChoice
import com.manoj.nexus.designsystem.ToggleRow
import com.manoj.nexus.designsystem.readingWidth
import com.manoj.nexus.ui.AppState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(state: AppState) {
    val s = state.settings
    var key by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var model by remember { mutableStateOf(s.aiModel) }
    var confirmWipe by remember { mutableStateOf(false) }
    val test = rememberAiTask()
    fun web() { state.browser.refreshWebSettings() }

    var section by remember { mutableStateOf<SettingsSection?>(null) }
    BackHandler(enabled = section != null) { section = null }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val current = section
        NexusTopBar(current?.title ?: "Settings", onBack = { if (current != null) section = null else state.back() })
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (current == null) Nexus.spacing.none else Nexus.spacing.gutter)
                .readingWidth(),
        ) {
            when (current) {
                null -> {
                    // Settings home: one row per category, with what's inside or its current state.
                    SettingsSection.entries.forEach { sec ->
                        NexusListRow(sec.title, supporting = summary(state, sec), icon = sec.icon, onClick = { section = sec })
                    }
                }
                SettingsSection.Ai -> {
                    Text(
                        "You don't need this. If you have your own Anthropic account, connecting it adds written answers and research.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    Text(
                        if (s.aiConfigured) "A key is saved and encrypted on this phone." else "No key saved. Create one at console.anthropic.com under API keys.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        key, { key = it.trim() },
                        label = { Text(if (s.aiConfigured) "Replace API key" else "Anthropic API key") },
                        supportingText = { Text("Starts with sk-ant-. Saving it lets Nexus send page text to Anthropic when you use an AI feature.") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = { NexusIconButton(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (showKey) "Hide key" else "Show key", { showKey = !showKey }) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusPrimaryButton("Save and turn on AI", {
                        // One step: saving the key also turns on sending page text, which the line below explains.
                        s.apiKey = key; key = ""; s.aiConsent = true
                        state.announce("Key saved. Testing the connection")
                        test.run { connectionTest(state) }
                    }, enabled = com.manoj.nexus.ai.cleanApiKey(key).length > 10)
                        if (s.aiConfigured) NexusSecondaryButton("Remove key", { s.apiKey = ""; state.announce("Key removed") })
                    }
                    ToggleRow(
                        "Allow sending page text to the AI",
                        s.aiConsent,
                        { s.aiConsent = it },
                        supporting = "When you use an AI feature, the page's text (and for images, the image address) goes to Anthropic. Nothing is sent in the background.",
                    )
                    OutlinedTextField(model, { model = it.trim() }, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        "Default is ${SettingsStore.DEFAULT_MODEL}. That model needs 30-day data retention on your Anthropic account; if requests fail, try claude-opus-5-5.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NexusTextButton("Save model", { s.aiModel = model.ifBlank { SettingsStore.DEFAULT_MODEL }; state.announce("Model saved") }, enabled = model != s.aiModel)
                    Text("Effort", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        listOf("low" to "Fast", "medium" to "Balanced", "high" to "Thorough").forEach { (v, l) -> NexusChip(l, s.aiEffort == v, { s.aiEffort = v }) }
                    }
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    if (s.aiConfigured) Text("Saved key: " + com.manoj.nexus.ai.maskKey(s.apiKey), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (s.keyProblem.isNotBlank()) Text(s.keyProblem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    if (key.isNotBlank() && !com.manoj.nexus.ai.cleanApiKey(key).startsWith("sk-ant-")) Text("Anthropic API keys start with sk-ant-. Keys from other AI services won't work here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    NexusSecondaryButton("Test the connection", { test.run { connectionTest(state) } }, enabled = s.aiConfigured)
                    AiOutput(state, test, busyLabel = "Testing…")

                }
                SettingsSection.Appearance -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        ThemeChoice.entries.forEach { t -> NexusChip(t.label, s.theme == t, { s.theme = t }) }
                    }
                    ToggleRow("Glass theme", s.glassTheme, { s.glassTheme = it }, supporting = "Frosted panels over a soft colour background. Turns off by itself in high contrast.")
                    if (Build.VERSION.SDK_INT >= 31) ToggleRow("Use my wallpaper colours", s.dynamicColor, { s.dynamicColor = it }, supporting = "Material You colours. Turn off to keep the Nexus palette, which is contrast-checked.")

                }
                SettingsSection.Accessibility -> {
                    ToggleRow("High contrast", s.highContrast, { s.highContrast = it }, supporting = "Stronger text and outlines in the app, and black-and-white pages.")
                    ToggleRow("Reduce motion", s.reduceMotionOverride, { s.reduceMotionOverride = it }, supporting = "Stops animations, including the ant's walk. Also follows Android's Remove animations setting.")
                    ToggleRow("Dyslexia-friendly reading", s.dyslexiaReading, { s.dyslexiaReading = it }, supporting = "Wider spacing and a clear sans-serif font on web pages and in the reader.")
                    ToggleRow("Less clutter", s.simplifiedUi, { s.simplifiedUi = it }, supporting = "Hides sidebars, pop-ups and animation on pages to reduce cognitive load.")
                    Text("Web page text size: ${s.webTextZoom}%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Nexus.spacing.sm))
                    Slider(
                        s.webTextZoom.toFloat(), { s.webTextZoom = (it / 10).toInt() * 10; web() }, valueRange = 50f..250f, steps = 19,
                        modifier = Modifier.semantics { contentDescription = "Web page text size"; stateDescription = "${s.webTextZoom} percent" },
                    )
                    if (Build.VERSION.SDK_INT >= 33) ToggleRow("Dark web pages", s.forceDarkPages, { s.forceDarkPages = it; web() }, supporting = "Darkens light pages when the app is in dark theme.")
                    ToggleRow("Show the ant mascot", s.mascotEnabled, { s.mascotEnabled = it }, supporting = "The ant shows research progress. When off, you still get the same updates as text.")
                    ToggleRow("Vibrate on actions", s.haptics, { s.haptics = it }, supporting = "A short vibration when you switch tabs, change a search lens or an answer arrives.")

                }
                SettingsSection.Browsing -> {
                    Text("Search engine", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        SearchEngine.entries.forEach { e -> NexusChip(e.label, s.searchEngine == e, { s.searchEngine = e }) }
                    }
                    Text("Ask AI with", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Nexus.spacing.sm))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        WebAi.entries.forEach { a -> NexusChip(a.label, s.webAi == a, { s.webAi = a }) }
                    }
                    ToggleRow("Block third-party cookies", s.blockThirdPartyCookies, { s.blockThirdPartyCookies = it; web() })
                    ToggleRow("JavaScript", s.javascriptEnabled, { s.javascriptEnabled = it; web() }, supporting = "Most sites need it. AI page reading also needs it.")

                }
                SettingsSection.Privacy -> {
                    ToggleRow("Learn from my browsing", s.learnFromBrowsing, { s.learnFromBrowsing = it }, supporting = "Builds your interest profile on this phone. You can see and delete it in My memory.")
                    ToggleRow("Suggest next steps", s.predictiveNavigation, { s.predictiveNavigation = it }, supporting = "Predictive navigation chips under the page.")
                    ToggleRow("Suggestions on the home page", s.ambientSuggestions, { s.ambientSuggestions = it }, supporting = "Price drops, open workspaces and your last tabs")
                    ToggleRow("Save page versions", s.savePageVersions, { s.savePageVersions = it }, supporting = "Keeps the text of pages you visit so Time travel can compare versions.")
                    ToggleRow("Price watch", s.priceWatch, { s.priceWatch = it }, supporting = "Records prices on product pages you visit.")
                    Spacer(Modifier.height(Nexus.spacing.sm))
                    NexusSecondaryButton("Delete all my data", { confirmWipe = true })

                }
                SettingsSection.About -> {
                    Text("AI Nexus Browser 0.7 · Beyond browsing. From intent to achievement.", style = MaterialTheme.typography.bodyMedium)
                    Text("Built with the Nexus Design System: 4dp spacing grid, 48dp touch targets, WCAG-checked colours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(Nexus.spacing.xxxl))
        }
    }
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text("Delete all your data?") },
        text = { Text("History, bookmarks, workspaces, goals, watched pages, your open plan, memory, page versions, prices and clipboard are deleted from this phone. Your AI key and settings stay.") },
        confirmButton = { NexusTextButton("Delete everything", { state.store.wipeEverything(); state.life.wipe(); state.saveTask(null); confirmWipe = false; state.announce("All data deleted") }) },
        dismissButton = { NexusTextButton("Cancel", { confirmWipe = false }) },
    )
}

/** First run: three honest choices, all of them optional and changeable later. */
@Composable
fun OnboardingDialog(state: AppState) {
    val s = state.settings
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Welcome to AI Nexus") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("A browser that helps you get things done. A few choices first; you can change them any time in Settings.", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(Nexus.spacing.sm))
                ToggleRow("Learn from my browsing", s.learnFromBrowsing, { s.learnFromBrowsing = it }, supporting = "Off by default. Stays on this phone.")
                ToggleRow("Dyslexia-friendly reading", s.dyslexiaReading, { s.dyslexiaReading = it })
                ToggleRow("High contrast", s.highContrast, { s.highContrast = it })
                ToggleRow("Reduce motion", s.reduceMotionOverride, { s.reduceMotionOverride = it })
                Spacer(Modifier.height(Nexus.spacing.sm))
                InfoBanner("Search and browse straight away. There is nothing to set up.")
            }
        },
        confirmButton = { NexusPrimaryButton("Get started", { s.onboarded = true }) },
    )
}


/** Settings information architecture: six categories, each on its own page. */
enum class SettingsSection(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Appearance("Appearance", Icons.Filled.Palette),
    Accessibility("Accessibility", Icons.Filled.Accessibility),
    Browsing("Browsing", Icons.Filled.Language),
    Privacy("Privacy and data", Icons.Filled.Shield),
    Ai("Connect your own AI (optional)", Icons.Filled.AutoAwesome),
    About("About", Icons.Filled.Info),
}

private fun summary(state: AppState, sec: SettingsSection): String {
    val s = state.settings
    return when (sec) {
        SettingsSection.Ai -> if (state.aiOn) "Claude · ${s.aiModel}" else if (s.aiConfigured) "Key saved · sending page text is off" else "Not connected. Nexus works without it."
        SettingsSection.Appearance -> s.theme.label + (if (s.glassTheme) " · glass" else " · solid") + if (s.dynamicColor) " · wallpaper colours" else ""
        SettingsSection.Accessibility -> listOfNotNull(
            "High contrast".takeIf { s.highContrast }, "Reduced motion".takeIf { s.reduceMotionOverride },
            "Dyslexia-friendly".takeIf { s.dyslexiaReading }, "Text ${s.webTextZoom}%",
        ).joinToString(" · ")
        SettingsSection.Browsing -> s.searchEngine.label + " · " + s.webAi.label + if (s.blockThirdPartyCookies) " · third-party cookies blocked" else ""
        SettingsSection.Privacy -> if (s.learnFromBrowsing) "Learning from browsing is on" else "Learning from browsing is off"
        SettingsSection.About -> "Version 0.7"
    }
}

/**
 * Checks each link in the chain and says which one failed: key saved, consent, network, key accepted,
 * model allowed, then the app's own request path. The exact HTTP status and error text are always in the details.
 */
suspend fun connectionTest(state: AppState): AiResult {
    val s = state.settings
    val key = s.apiKey
    if (!s.aiConfigured || key.isBlank()) return AiResult.Failure("No key is saved on this phone.", s.keyProblem.ifBlank { "Paste your key and tap Save and turn on AI." })
    if (!s.aiConsent) return AiResult.Failure("AI is paused because sending page text is turned off.", "Turn on Allow sending page text to the AI.")
    val raw = com.manoj.nexus.ai.RawClaude(key, s.aiEffort)
    var (r, _) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { raw.test(s.aiModel) }
    var model = s.aiModel
    // If this account can't use the chosen model, try the previous one and switch to it when it works.
    if (r is AiResult.Failure && (r.message.contains("model") || r.message.contains("retention")) && model != com.manoj.nexus.ai.FALLBACK_MODEL) {
        val second = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { raw.test(com.manoj.nexus.ai.FALLBACK_MODEL) }.first
        if (second is AiResult.Success) { s.aiModel = com.manoj.nexus.ai.FALLBACK_MODEL; model = s.aiModel; r = second }
    }
    val lines = mutableListOf("Key: " + com.manoj.nexus.ai.maskKey(key), "Model: $model")
    if (r !is AiResult.Success) {
        val f = r as? AiResult.Failure ?: return r
        return AiResult.Failure(f.message, (lines + (f.detail ?: "")).joinToString("\n"))
    }
    // The key works. Now check the path the app's features use.
    val app = state.ask("Reply with exactly: Connected.", "Test")
    return when (app) {
        is AiResult.Success -> AiResult.Success("Connected. Your key works with $model, and AI features are on.")
        is AiResult.Failure -> AiResult.Failure("Your key works, but the app's AI request failed: ${app.message}", (lines + (app.detail ?: "")).joinToString("\n"))
        else -> app
    }
}
