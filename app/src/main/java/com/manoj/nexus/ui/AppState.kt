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
import kotlinx.coroutines.launch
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
    data object Tasks : Screen
    data object Library : Screen
    // AI Life Workspace
    data object Modules : Screen
    data object Goals : Screen
    data class GoalDetail(val id: Long) : Screen
    data class DecisionLab(val tab: Int = 0) : Screen
    data class Investigator(val question: String = "") : Screen
    data object Journeys : Screen
    data class Replay(val sessionId: Long) : Screen
    data object Radar : Screen
    data object Watches : Screen
    data object FormGuide : Screen
    data object Skills : Screen
    data class SkillDetail(val id: Long) : Screen
    data object Canvases : Screen
    data class CanvasDetail(val id: Long) : Screen
    data object Rooms : Screen
    data class RoomDetail(val id: Long) : Screen
    data object Focus : Screen
    data object Paths : Screen
    data class PathDetail(val id: Long) : Screen
    data object Access : Screen
    data class Handoff(val incoming: String = "") : Screen
}

enum class ReaderView(val label: String) {
    Summary("Summary"), Cards("Visual cards"), Steps("Step-by-step"), Simple("Simple language"), Outline("Outline"), Original("Clean reading"), Translate("Translate"), Adapt("Adapt")
}

/** The ant mascot's state. It only moves while research is running, and never covers page content. */
sealed interface AntState {
    data object Idle : AntState
    data class Foraging(val message: String) : AntState
    data class Found(val message: String, val sources: List<Source>) : AntState
}

class AppState(context: Context, val store: NexusStore, val settings: SettingsStore) {
    val appContext: Context = context.applicationContext
    val life = com.manoj.nexus.data.LifeStore(appContext)
    /** The focus session running now, if any (19. Focus Guardian). */
    var focusObjective by mutableStateOf("")
    var focusEndsAt by mutableStateOf(0L)
    /** A goal picked for hand-off, and a budget passed to the what-if lab. */
    var pendingHandoffGoal by mutableStateOf<Long?>(null)
    var whatIfInvestment by mutableStateOf<Double?>(null)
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

    /** The plan being worked through step by step, kept across restarts. */
    var task by mutableStateOf(com.manoj.nexus.ai.AgentTask.fromJson(settings.agentTask))
        private set
    /** The tab showing the task's current step. The strip above the bar shows only there. */
    var taskTab by mutableStateOf(-1L)
        private set
    /** Research running for the person, so it can be stopped. Null when nothing runs. */
    var agentJob by mutableStateOf<kotlinx.coroutines.Job?>(null)

    fun saveTask(t: com.manoj.nexus.ai.AgentTask?) {
        task = t
        settings.agentTask = t?.toJson() ?: ""
        if (t == null) taskTab = -1L
    }

    /** Opens a step's search, reusing the task's tab so five steps don't leave five tabs. */
    fun openStep(index: Int) {
        val step = task?.steps?.getOrNull(index) ?: return
        toBrowser()
        val url = browser.searchUrl(step.query)
        val own = browser.tabs.firstOrNull { it.id == taskTab } ?: browser.active?.takeIf { it.isHome }
        if (own != null) { browser.switchTo(own); browser.navigate(url) } else browser.newTab(url)
        taskTab = browser.active?.id ?: -1L
        announce("Step ${index + 1}: ${step.label}")
    }

    /** Marks the current step done, then opens the next one, or the finished plan. */
    fun nextStep() {
        val t = task ?: return
        if (t.finished) return
        val after = t.mark(t.current, true)
        saveTask(after)
        if (after.finished) { announce("All steps done"); open(Screen.Agent(after.goal)) } else openStep(after.current)
    }

    fun stopAgent() {
        agentJob?.cancel(); agentJob = null
        ant = AntState.Idle
        announce("Stopped")
    }

    init {
        browser.onPageRead = { tab, info ->
            if (settings.predictiveNavigation) {
                predictions = Predictor.suggest(info.title, info.url, info.text, tab.keywords, store.history)
            }
            // 15. A watched page you open is checked straight away, and the change is explained.
            life.watches.firstOrNull { it.url == info.url && System.currentTimeMillis() - it.lastChecked > 10 * 60_000 }?.let { w ->
                scope.launch {
                    val r = com.manoj.nexus.ui.screens.checkWatch(this@AppState, w)
                    if (r != null && r.changed) announce("Watched page changed: ${r.headline}")
                }
            }
        }
    }

    fun open(s: Screen) {
        showMenu = false; showAssistant = false; showModePicker = false
        // The answer page needs a connected AI. Without one, every search in the app is an ordinary web search.
        if (s is Screen.Search && s.query.isNotBlank() && !aiOn) { go(browser.searchUrl(s.query), newTab = browser.active?.isHome == false); return }
        stack.add(s)
    }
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
        val t = life.twin
        val profile = if (!t.enabled) "" else listOf(
            "budget limit" to t.budgetLimit, "preferred brands" to t.brands, "design taste" to t.design,
            "learning interests" to t.learning, "travel preferences" to t.travel, "work style" to t.work, "decision criteria" to t.criteria,
        ).filter { it.second.isNotBlank() }.joinToString("; ") { "${it.first}: ${it.second}" }
        val mem = if (!settings.learnFromBrowsing || store.memory.isEmpty()) "" else store.memory.take(20).joinToString("; ") { "${it.kind.label}: ${it.text}" }
        val all = listOf(profile, mem).filter { it.isNotBlank() }.joinToString("; ")
        return if (all.isBlank()) "" else "Things the person chose to share about themselves: $all."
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
