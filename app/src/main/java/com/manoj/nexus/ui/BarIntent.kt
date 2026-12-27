package com.manoj.nexus.ui

import com.manoj.nexus.ai.IntentEngine
import com.manoj.nexus.ui.screens.createGoal

/** What the one bar can do with the words you typed. Nexus suggests one; the person can pick another. */
enum class BarIntent { Site, Task, Answer, Web, Research, Goal }

/** The choice Enter uses. Pure, so it can be unit tested. */
fun pickIntent(text: String, answerFirst: Boolean): BarIntent = when {
    IntentEngine.looksLikeGoal(text) -> BarIntent.Task
    !isQuery(text) -> BarIntent.Site
    answerFirst -> BarIntent.Answer
    else -> BarIntent.Web
}

/** The main choices, always in the same order so they are easy to learn. */
fun barChoices(text: String): List<BarIntent> =
    if (isQuery(text)) listOf(BarIntent.Task, BarIntent.Answer, BarIntent.Web)
    else listOf(BarIntent.Site, BarIntent.Web)

/** Does what the person picked. */
fun runIntent(state: AppState, intent: BarIntent, text: String) {
    val t = text.trim()
    if (t.isEmpty()) return
    when (intent) {
        BarIntent.Site -> state.go(t)
        BarIntent.Task -> state.open(Screen.Agent(t))
        BarIntent.Answer -> state.open(Screen.Search(t))
        BarIntent.Web -> state.go(state.browser.searchUrl(t))
        BarIntent.Research -> state.open(Screen.Investigator(t))
        BarIntent.Goal -> state.open(Screen.GoalDetail(createGoal(state, t)))
    }
}

/** Enter, the send button and voice all come through here. */
fun submit(state: AppState, text: String) = runIntent(state, pickIntent(text.trim(), state.settings.answerFirst), text)

/** True when the text is a search or a request, not an address. */
fun isQuery(t: String): Boolean {
    val s = t.trim()
    if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("about:")) return false
    if (s.contains(' ')) return true
    return !(s.startsWith("localhost") || android.util.Patterns.WEB_URL.matcher(s).matches())
}
