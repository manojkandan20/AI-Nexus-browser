package com.manoj.nexus.data

import org.json.JSONArray
import org.json.JSONObject

/** Plain data the browser keeps on the device. Nothing here leaves the phone unless an AI call sends page text. */

data class HistoryEntry(
    val url: String,
    val title: String,
    val time: Long,
    val sessionId: Long,
    val keywords: List<String> = emptyList(),
)

data class Bookmark(val url: String, val title: String, val time: Long)

data class SavedLink(val url: String, val title: String)

data class Workspace(
    val id: Long,
    val name: String,
    val goal: String,
    val links: List<SavedLink>,
    val notes: String,
    val createdAt: Long,
    val done: Boolean = false,
)

enum class MemoryKind(val label: String) { Interest("Interest"), Note("Note"), Preference("Preference"), Saved("Saved") }

data class MemoryItem(
    val id: Long,
    val kind: MemoryKind,
    val text: String,
    val sourceUrl: String?,
    val createdAt: Long,
)

data class PageSnapshot(val url: String, val title: String, val time: Long, val text: String)

data class PriceRecord(val url: String, val title: String, val price: Double, val currency: String, val time: Long)

data class ClipItem(val id: Long, val text: String, val kind: String, val time: Long)

// ---- JSON helpers (org.json ships with Android, so no extra library is needed) ----

internal fun List<String>.toJson() = JSONArray().also { a -> forEach { a.put(it) } }
internal fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }

internal fun HistoryEntry.toJson() = JSONObject().put("u", url).put("t", title).put("ts", time).put("s", sessionId).put("k", keywords.toJson())
internal fun historyFrom(o: JSONObject) = HistoryEntry(o.getString("u"), o.optString("t"), o.getLong("ts"), o.optLong("s"), o.optJSONArray("k").strings())

internal fun Bookmark.toJson() = JSONObject().put("u", url).put("t", title).put("ts", time)
internal fun bookmarkFrom(o: JSONObject) = Bookmark(o.getString("u"), o.optString("t"), o.optLong("ts"))

internal fun SavedLink.toJson() = JSONObject().put("u", url).put("t", title)
internal fun linkFrom(o: JSONObject) = SavedLink(o.getString("u"), o.optString("t"))

internal fun Workspace.toJson() = JSONObject().put("id", id).put("n", name).put("g", goal)
    .put("l", JSONArray().also { a -> links.forEach { a.put(it.toJson()) } })
    .put("no", notes).put("c", createdAt).put("d", done)

internal fun workspaceFrom(o: JSONObject): Workspace {
    val arr = o.optJSONArray("l") ?: JSONArray()
    return Workspace(
        o.getLong("id"), o.optString("n"), o.optString("g"),
        List(arr.length()) { linkFrom(arr.getJSONObject(it)) },
        o.optString("no"), o.optLong("c"), o.optBoolean("d"),
    )
}

internal fun MemoryItem.toJson() = JSONObject().put("id", id).put("k", kind.name).put("x", text).put("s", sourceUrl ?: "").put("c", createdAt)
internal fun memoryFrom(o: JSONObject) = MemoryItem(
    o.getLong("id"),
    runCatching { MemoryKind.valueOf(o.getString("k")) }.getOrDefault(MemoryKind.Note),
    o.optString("x"), o.optString("s").ifBlank { null }, o.optLong("c"),
)

internal fun PageSnapshot.toJson() = JSONObject().put("u", url).put("t", title).put("ts", time).put("x", text)
internal fun snapshotFrom(o: JSONObject) = PageSnapshot(o.getString("u"), o.optString("t"), o.optLong("ts"), o.optString("x"))

internal fun PriceRecord.toJson() = JSONObject().put("u", url).put("t", title).put("p", price).put("c", currency).put("ts", time)
internal fun priceFrom(o: JSONObject) = PriceRecord(o.getString("u"), o.optString("t"), o.optDouble("p"), o.optString("c"), o.optLong("ts"))

internal fun ClipItem.toJson() = JSONObject().put("id", id).put("x", text).put("k", kind).put("ts", time)
internal fun clipFrom(o: JSONObject) = ClipItem(o.getLong("id"), o.optString("x"), o.optString("k"), o.optLong("ts"))
