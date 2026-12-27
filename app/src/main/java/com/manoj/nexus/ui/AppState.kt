package com.manoj.nexus.ui

import android.content.Context
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.manoj.nexus.ai.AiProvider
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.ClaudeProvider
import com.manoj.nexus.ai.OfflineProvider
import com.manoj.nexus.ai.Predictor
import com.manoj.nexus.ai.Source
import com.manoj.nexus.ai.Suggestion
import com.manoj.nexus.browser.BrowserController
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.Locale

/** Where the person is. The browser is always at the bottom of the stack. */
sealed interface Screen {
    data object Browser : Screen
    data object Tabs : Screen
    data object TimeTravel : Screen
    data object Bookmarks : Screen
    data object Twin : Screen
    data object Graph : Screen
    data class Agent(val goal: String = "") : Screen
    data object Workspaces : Screen
    data class WorkspaceDetail(val id: Long) : Screen
    data object Simulator : Screen
    data object Shopping : Screen
    data object Settings : Screen
    data class Reader(val view: ReaderView = ReaderView.Summary) : Screen
    data object Learn : Screen
    data object Clipboard : Screen
    data object Research : Screen
    data class Search(val query: String) : Screen
}

enum class ReaderView(val label: String) {
    Summary("Summary"), Cards("Visual cards"), Steps("Step-by-step"), Simple("Simple language"), Outline("Outline"), Original("Clean reading"), Translate("Translate")
}

/** The ant mascot's state. It only moves while research is running, and never covers page content. */
sealed interface AntState {
    data object Idle : AntState
    data class Foraging(val message: String) : AntState
    data class Found(val message: String, val sources: List<Source>) : AntState
}

class AppState(context: Context, val store: NexusStore, val settings: SettingsStore) {
    val appContext: Context = context.applicationContext
    val browser = BrowserController(appContext, store, settings)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val stack = mutableStateListOf<Screen>(Screen.Browser)
    val screen: Screen get() = stack.last()

    var showAssistant by mutableStateOf(false)
    var showMenu by mutableStateOf(false)
    var showFind by mutableStateOf(false)
    var showModePicker by mutableStateOf(false)
    var predictions by mutableStateOf<List<Suggestion>>(emptyList())
    var ant by mutableStateOf<AntState>(AntState.Idle)
    /** One-line status read out by TalkBack (rendered in a polite live region). */
    var announcement by mutableStateOf("")

    /** The latest agent research, shown on the Research screen the ant links to. */
    var researchGoal by mutableStateOf("")
    var researchText by mutableStateOf("")
    var researchSources by mutableStateOf<List<Source>>(emptyList())

    init {
        browser.onPageRead = { tab, info ->
            if (settings.predictiveNavigation) {
                predictions = Predictor.suggest(info.title, info.url, info.text, tab.keywords, store.history)
            }
        }
    }

    fun open(s: Screen) { showMenu = false; showAssistant = false; showModePicker = false; stack.add(s) }
    fun back(): Boolean {
        if (showModePicker) { showModePicker = false; return true }
        if (showAssistant) { showAssistant = false; return true }
        if (showMenu) { showMenu = false; return true }
        if (showFind) { showFind = false; browser.find(""); return true }
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); return true }
        return browser.back()
    }
    fun toBrowser() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }

    /** Opens a URL or search in the current tab and returns to the browser. */
    fun go(input: String, newTab: Boolean = false) {
        toBrowser()
        if (newTab) browser.newTab(browser.resolve(input)) else browser.navigate(input)
    }

    fun announce(text: String) {
        // A trailing space makes a repeated message count as new, so TalkBack reads it again.
        announcement = if (announcement == text) "$text " else text
    }

    // ------------------------------------------------------------ AI

    private var cached: Pair<String, AiProvider>? = null

    /** Claude when a key is saved and the person agreed to send page text; otherwise on-device only. */
    val ai: AiProvider
        get() {
            if (!settings.aiConfigured || !settings.aiConsent) return OfflineProvider
            val sig = settings.aiModel + "|" + settings.aiEffort + "|" + settings.apiKey.hashCode()
            cached?.let { if (it.first == sig) return it.second }
            val p = ClaudeProvider(settings.apiKey, settings.aiModel, settings.aiEffort)
            cached = sig to p
            return p
        }

    val aiOn: Boolean get() = ai !is OfflineProvider

    /** Personal context the person approved, sent with AI requests only when the twin is on. */
    fun twinContext(): String {
        if (!settings.learnFromBrowsing || store.memory.isEmpty()) return ""
        return "Things the person chose to share about themselves: " +
            store.memory.take(20).joinToString("; ") { "${it.kind.label}: ${it.text}" } + "."
    }

    suspend fun ask(system: String, prompt: String, imageUrl: String? = null): AiResult = ai.complete(system, prompt, imageUrl)

    // ------------------------------------------------------------ accessibility helpers

    /** Reduced motion follows the system "Remove animations" setting, or the app's own switch. */
    fun systemReducedMotion(): Boolean = runCatching {
        Settings.Global.getFloat(appContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

    private var tts: TextToSpeech? = null
    var speaking by mutableStateOf(false)

    fun speak(text: String) {
        val engine = tts
        if (engine == null) {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    speakChunks(text)
                } else announce("Text to speech isn't available on this phone.")
            }
        } else speakChunks(text)
    }

    private fun speakChunks(text: String) {
        val engine = tts ?: return
        speaking = true
        engine.stop()
        // TextToSpeech has an input limit, so long pages are queued in parts.
        text.chunked(3500).forEachIndexed { i, part ->
            engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "nexus-$i")
        }
    }

    fun stopSpeaking() { tts?.stop(); speaking = false }

    fun dispose() { tts?.shutdown(); browser.destroy() }
}
