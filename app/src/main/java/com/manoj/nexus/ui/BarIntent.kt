package com.manoj.nexus.ui

import com.manoj.nexus.data.webAiUrl

/** What the bar can do with the words you typed. */
enum class BarIntent { Site, Web, Ai, Task, Answer }

/** What Enter does: an address opens the site, anything else searches the web. After tapping Ask AI, Enter asks the AI. */
fun pickIntent(text: String, asking: Boolean = false): BarIntent = when {
    asking -> BarIntent.Ai
    isQuery(text) -> BarIntent.Web
    else -> BarIntent.Site
}

/** The choices shown while typing. Enter's choice is always first. Ask AI needs no set-up; Answer shows only with a connected AI. */
fun barChoices(text: String, aiOn: Boolean, asking: Boolean = false): List<BarIntent> = buildList {
    if (asking) { add(BarIntent.Ai); add(BarIntent.Web); return@buildList }
    if (!isQuery(text)) { add(BarIntent.Site); add(BarIntent.Web); return@buildList }
    add(BarIntent.Web)
    add(BarIntent.Ai)
    add(BarIntent.Task)
    if (aiOn) add(BarIntent.Answer)
}

/** Does what the person picked. */
fun runIntent(state: AppState, intent: BarIntent, text: String) {
    val t = text.trim()
    if (t.isEmpty()) return
    when (intent) {
        BarIntent.Site -> state.go(t)
        BarIntent.Web -> state.go(state.browser.searchUrl(t))
        BarIntent.Ai -> state.go(webAiUrl(state.settings.webAi, t))
        BarIntent.Task -> state.open(Screen.Agent(t))
        BarIntent.Answer -> state.open(Screen.Search(t))
    }
}

/** True when the text is a search, not an address. */
fun isQuery(t: String): Boolean {
    val s = t.trim()
    if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("about:")) return false
    if (s.contains(' ')) return true
    return !(s.startsWith("localhost") || android.util.Patterns.WEB_URL.matcher(s).matches())
}
