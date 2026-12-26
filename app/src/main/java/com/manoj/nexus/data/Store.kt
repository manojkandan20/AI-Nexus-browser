package com.manoj.nexus.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local-first storage. Lists are Compose snapshot lists, so screens update by themselves,
 * and each list is written to a small JSON file in the app's private folder shortly after it changes.
 */
class NexusStore(context: Context) {
    private val dir = File(context.filesDir, "nexus").apply { mkdirs() }
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pending = mutableMapOf<String, Job>()

    val history: SnapshotStateList<HistoryEntry> = mutableStateListOf()
    val bookmarks: SnapshotStateList<Bookmark> = mutableStateListOf()
    val workspaces: SnapshotStateList<Workspace> = mutableStateListOf()
    val memory: SnapshotStateList<MemoryItem> = mutableStateListOf()
    val snapshots: SnapshotStateList<PageSnapshot> = mutableStateListOf()
    val prices: SnapshotStateList<PriceRecord> = mutableStateListOf()
    val clips: SnapshotStateList<ClipItem> = mutableStateListOf()

    /** Tabs open when the app last closed, as url + title, so a session can be restored. */
    val lastSession: SnapshotStateList<SavedLink> = mutableStateListOf()

    init {
        load("history", history, ::historyFrom)
        load("bookmarks", bookmarks, ::bookmarkFrom)
        load("workspaces", workspaces, ::workspaceFrom)
        load("memory", memory, ::memoryFrom)
        load("snapshots", snapshots, ::snapshotFrom)
        load("prices", prices, ::priceFrom)
        load("clips", clips, ::clipFrom)
        load("session", lastSession, ::linkFrom)
    }

    private fun <T> load(name: String, into: MutableList<T>, parse: (JSONObject) -> T) {
        val f = File(dir, "$name.json")
        if (!f.exists()) return
        runCatching {
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) runCatching { into.add(parse(arr.getJSONObject(i))) }
        }
    }

    private fun <T> save(name: String, items: List<T>, toJson: (T) -> JSONObject) {
        val copy = items.toList()
        pending[name]?.cancel()
        pending[name] = io.launch {
            delay(400) // batch quick changes into one write
            val arr = JSONArray()
            copy.forEach { arr.put(toJson(it)) }
            val tmp = File(dir, "$name.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(File(dir, "$name.json"))
        }
    }

    // ---- history ----
    fun addHistory(entry: HistoryEntry) {
        val last = history.firstOrNull()
        if (last != null && last.url == entry.url && entry.time - last.time < 60_000) {
            history[0] = entry.copy(keywords = entry.keywords.ifEmpty { last.keywords })
        } else {
            history.add(0, entry)
        }
        while (history.size > 5000) history.removeAt(history.lastIndex)
        saveHistory()
    }

    fun updateHistoryKeywords(url: String, keywords: List<String>) {
        val i = history.indexOfFirst { it.url == url }
        if (i >= 0) {
            history[i] = history[i].copy(keywords = keywords)
            saveHistory()
        }
    }

    fun removeHistory(entry: HistoryEntry) { history.remove(entry); saveHistory() }
    fun clearHistory() { history.clear(); saveHistory() }
    private fun saveHistory() = save("history", history) { it.toJson() }

    // ---- bookmarks ----
    fun isBookmarked(url: String) = bookmarks.any { it.url == url }
    fun toggleBookmark(url: String, title: String): Boolean {
        val existing = bookmarks.firstOrNull { it.url == url }
        val added = if (existing != null) { bookmarks.remove(existing); false } else { bookmarks.add(0, Bookmark(url, title, now())); true }
        save("bookmarks", bookmarks) { it.toJson() }
        return added
    }
    fun removeBookmark(b: Bookmark) { bookmarks.remove(b); save("bookmarks", bookmarks) { it.toJson() } }

    // ---- workspaces ----
    fun upsertWorkspace(w: Workspace) {
        val i = workspaces.indexOfFirst { it.id == w.id }
        if (i >= 0) workspaces[i] = w else workspaces.add(0, w)
        save("workspaces", workspaces) { it.toJson() }
    }
    fun removeWorkspace(w: Workspace) { workspaces.removeAll { it.id == w.id }; save("workspaces", workspaces) { it.toJson() } }

    // ---- memory (only what the person approves) ----
    fun remember(kind: MemoryKind, text: String, source: String?) {
        if (memory.any { it.text.equals(text, ignoreCase = true) && it.kind == kind }) return
        memory.add(0, MemoryItem(newId(), kind, text.trim(), source, now()))
        save("memory", memory) { it.toJson() }
    }
    fun forget(item: MemoryItem) { memory.removeAll { it.id == item.id }; save("memory", memory) { it.toJson() } }
    fun forgetAll() { memory.clear(); save("memory", memory) { it.toJson() } }

    // ---- page versions (Time Travel compare) ----
    fun addSnapshot(s: PageSnapshot) {
        val prev = snapshots.firstOrNull { it.url == s.url }
        if (prev != null && prev.text == s.text) return
        snapshots.add(0, s.copy(text = s.text.take(20_000)))
        while (snapshots.size > 200) snapshots.removeAt(snapshots.lastIndex)
        save("snapshots", snapshots) { it.toJson() }
    }
    fun clearSnapshots() { snapshots.clear(); save("snapshots", snapshots) { it.toJson() } }

    // ---- price watch ----
    fun addPrice(p: PriceRecord) {
        val last = prices.firstOrNull { it.url == p.url }
        if (last != null && last.price == p.price && p.time - last.time < 6 * 3_600_000L) return
        prices.add(0, p)
        while (prices.size > 1000) prices.removeAt(prices.lastIndex)
        save("prices", prices) { it.toJson() }
    }
    fun removePricesFor(url: String) { prices.removeAll { it.url == url }; save("prices", prices) { it.toJson() } }

    // ---- smart clipboard ----
    fun addClip(text: String, kind: String) {
        if (text.isBlank() || clips.firstOrNull()?.text == text) return
        clips.add(0, ClipItem(newId(), text.take(4000), kind, now()))
        while (clips.size > 100) clips.removeAt(clips.lastIndex)
        save("clips", clips) { it.toJson() }
    }
    fun removeClip(c: ClipItem) { clips.removeAll { it.id == c.id }; save("clips", clips) { it.toJson() } }

    // ---- session ----
    fun saveSession(links: List<SavedLink>) {
        lastSession.clear(); lastSession.addAll(links)
        save("session", lastSession) { it.toJson() }
    }

    fun wipeEverything() {
        history.clear(); bookmarks.clear(); workspaces.clear(); memory.clear()
        snapshots.clear(); prices.clear(); clips.clear(); lastSession.clear()
        listOf("history", "bookmarks", "workspaces", "memory", "snapshots", "prices", "clips", "session").forEach {
            save(it, emptyList<JSONObject>()) { o -> o }
        }
    }

    companion object {
        fun now() = System.currentTimeMillis()
        private var lastId = 0L

        /** Unique, time-ordered id. */
        @Synchronized
        fun newId(): Long {
            lastId = maxOf(now(), lastId + 1)
            return lastId
        }
    }
}
