package com.manoj.nexus.ui

/** What the bar can do with the words you typed. */
enum class BarIntent { Site, Web, Task, Answer }

/** What Enter does: an address opens the site, anything else searches the web. Always the same, no set-up needed. */
fun pickIntent(text: String): BarIntent = if (isQuery(text)) BarIntent.Web else BarIntent.Site

/** The choices shown while typing. Enter's choice is always first. Answers show only when an AI is connected. */
fun barChoices(text: String, aiOn: Boolean): List<BarIntent> = buildList {
    if (!isQuery(text)) { add(BarIntent.Site); add(BarIntent.Web); return@buildList }
    add(BarIntent.Web)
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
        BarIntent.Task -> state.open(Screen.Agent(t))
        BarIntent.Answer -> state.open(Screen.Search(t))
    }
}

/** Enter, the send button and voice all come through here. */
fun submit(state: AppState, text: String) = runIntent(state, pickIntent(text), text)

/** True when the text is a search, not an address. */
fun isQuery(t: String): Boolean {
    val s = t.trim()
    if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("about:")) return false
    if (s.contains(' ')) return true
    return !(s.startsWith("localhost") || android.util.Patterns.WEB_URL.matcher(s).matches())
}
