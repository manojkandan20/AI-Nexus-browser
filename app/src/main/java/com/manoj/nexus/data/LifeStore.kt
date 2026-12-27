package com.manoj.nexus.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.manoj.nexus.ai.SkillStep
import com.manoj.nexus.ai.SkillStepType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/* Data for the AI Life Workspace modules. Like everything else, it stays on the phone. */

data class CheckItem(val text: String, val done: Boolean = false)
data class BudgetLine(val label: String, val amount: Double = 0.0)

/** 1. A goal the browser keeps across sessions: research, checklist, budget and progress in one place. */
data class Goal(
    val id: Long,
    val title: String,
    val area: String,
    val sections: List<String>,
    val checklist: List<CheckItem>,
    val budget: List<BudgetLine>,
    val notes: String,
    val links: List<SavedLink>,
    val createdAt: Long,
    val lastActive: Long,
    val archived: Boolean = false,
) {
    val progress: Int get() = if (checklist.isEmpty()) 0 else checklist.count { it.done } * 100 / checklist.size
}

/** 15. A page (or one part of it) the person asked to watch. */
data class Watch(val id: Long, val url: String, val title: String, val focus: String, val lastText: String, val lastChecked: Long, val lastChange: String = "", val lastChangeKind: String = "")

/** 12. A reusable workflow. {input} in a step is filled in when it runs. */
data class Skill(val id: Long, val name: String, val steps: List<SkillStep>, val createdAt: Long)

/** 11. A room: shared notes, options to vote on, action items and decisions. */
data class RoomNote(val author: String, val text: String, val url: String, val time: Long)
data class RoomOption(val text: String, val votes: List<String>)
data class Room(val id: Long, val name: String, val people: List<String>, val notes: List<RoomNote>, val options: List<RoomOption>, val actions: List<CheckItem>, val decisions: List<String>, val createdAt: Long)

/** 16. A canvas of images, notes and links that are understood together. */
data class CanvasItem(val id: Long, val kind: String, val content: String, val x: Float, val y: Float)
data class Canvas(val id: Long, val name: String, val items: List<CanvasItem>, val createdAt: Long)

/** 19. A focus session and its objective. */
data class FocusSession(val id: Long, val objective: String, val start: Long, val minutes: Int, val completed: Boolean, val savedForLater: List<SavedLink>)

/** 17. A learning path with stages done and quiz scores. */
data class LearningPath(val id: Long, val topic: String, val done: List<Int>, val scores: Map<Int, Int>, val createdAt: Long)

/** 14. Saved answers for a form, keyed by field id. Sensitive fields are never saved. */
data class FormDraft(val url: String, val values: Map<String, String>, val time: Long)

/** 7. The Digital Twin's explicit profile: only what the person types here. */
data class TwinProfile(
    val enabled: Boolean = true,
    val budgetLimit: String = "",
    val brands: String = "",
    val design: String = "",
    val learning: String = "",
    val travel: String = "",
    val work: String = "",
    val criteria: String = "",
)

class LifeStore(context: Context) {
    private val dir = File(context.filesDir, "nexus").apply { mkdirs() }
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pending = mutableMapOf<String, Job>()

    val goals: SnapshotStateList<Goal> = mutableStateListOf()
    val watches: SnapshotStateList<Watch> = mutableStateListOf()
    val skills: SnapshotStateList<Skill> = mutableStateListOf()
    val rooms: SnapshotStateList<Room> = mutableStateListOf()
    val canvases: SnapshotStateList<Canvas> = mutableStateListOf()
    val focus: SnapshotStateList<FocusSession> = mutableStateListOf()
    val paths: SnapshotStateList<LearningPath> = mutableStateListOf()
    val drafts: SnapshotStateList<FormDraft> = mutableStateListOf()
    val interests: SnapshotStateList<String> = mutableStateListOf()
    var twin: TwinProfile = TwinProfile()
        private set

    init {
        load("goals", goals, ::goalFrom)
        load("watches", watches, ::watchFrom)
        load("skills", skills, ::skillFrom)
        load("rooms", rooms, ::roomFrom)
        load("canvases", canvases, ::canvasFrom)
        load("focus", focus, ::focusFrom)
        load("paths", paths, ::pathFrom)
        load("drafts", drafts, ::draftFrom)
        load("interests", interests) { it.optString("x") }
        runCatching { File(dir, "twin.json").takeIf { it.exists() }?.readText()?.let { twin = twinFrom(JSONObject(it)) } }
        if (skills.isEmpty()) STARTER_SKILLS.forEach { skills.add(it) }
    }

    private fun <T> load(name: String, into: MutableList<T>, parse: (JSONObject) -> T) {
        val f = File(dir, "$name.json")
        if (!f.exists()) return
        runCatching {
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) runCatching { into.add(parse(arr.getJSONObject(i))) }
        }
    }

    private fun write(name: String, text: String) {
        pending[name]?.cancel()
        pending[name] = io.launch {
            delay(300)
            val tmp = File(dir, "$name.json.tmp")
            tmp.writeText(text)
            tmp.renameTo(File(dir, "$name.json"))
        }
    }

    private fun <T> save(name: String, items: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray(); items.toList().forEach { arr.put(toJson(it)) }
        write(name, arr.toString())
    }

    private fun <T> upsert(list: SnapshotStateList<T>, item: T, idOf: (T) -> Long) {
        val i = list.indexOfFirst { idOf(it) == idOf(item) }
        if (i >= 0) list[i] = item else list.add(0, item)
    }

    fun saveGoal(g: Goal) { upsert(goals, g) { it.id }; goals.sortByDescending { it.lastActive }; save("goals", goals) { it.toJson() } }
    fun deleteGoal(g: Goal) { goals.removeAll { it.id == g.id }; save("goals", goals) { it.toJson() } }
    fun saveWatch(w: Watch) { upsert(watches, w) { it.id }; save("watches", watches) { it.toJson() } }
    fun deleteWatch(w: Watch) { watches.removeAll { it.id == w.id }; save("watches", watches) { it.toJson() } }
    fun saveSkill(s: Skill) { upsert(skills, s) { it.id }; save("skills", skills) { it.toJson() } }
    fun deleteSkill(s: Skill) { skills.removeAll { it.id == s.id }; save("skills", skills) { it.toJson() } }
    fun saveRoom(r: Room) { upsert(rooms, r) { it.id }; save("rooms", rooms) { it.toJson() } }
    fun deleteRoom(r: Room) { rooms.removeAll { it.id == r.id }; save("rooms", rooms) { it.toJson() } }
    fun saveCanvas(c: Canvas) { upsert(canvases, c) { it.id }; save("canvases", canvases) { it.toJson() } }
    fun deleteCanvas(c: Canvas) { canvases.removeAll { it.id == c.id }; save("canvases", canvases) { it.toJson() } }
    fun saveFocus(f: FocusSession) { upsert(focus, f) { it.id }; while (focus.size > 200) focus.removeAt(focus.lastIndex); save("focus", focus) { it.toJson() } }
    fun savePath(p: LearningPath) { upsert(paths, p) { it.id }; save("paths", paths) { it.toJson() } }
    fun deletePath(p: LearningPath) { paths.removeAll { it.id == p.id }; save("paths", paths) { it.toJson() } }
    fun saveDraft(d: FormDraft) {
        drafts.removeAll { it.url == d.url }; drafts.add(0, d)
        while (drafts.size > 30) drafts.removeAt(drafts.lastIndex)
        save("drafts", drafts) { it.toJson() }
    }
    fun deleteDraft(url: String) { drafts.removeAll { it.url == url }; save("drafts", drafts) { it.toJson() } }
    fun addInterest(text: String) {
        val t = text.trim(); if (t.isBlank() || interests.any { it.equals(t, true) }) return
        interests.add(t); save("interests", interests) { JSONObject().put("x", it) }
    }
    fun removeInterest(text: String) { interests.remove(text); save("interests", interests) { JSONObject().put("x", it) } }
    fun saveTwin(t: TwinProfile) { twin = t; write("twin", t.toJson().toString()) }

    fun wipe() {
        goals.clear(); watches.clear(); rooms.clear(); canvases.clear(); focus.clear(); paths.clear(); drafts.clear(); interests.clear()
        listOf("goals", "watches", "rooms", "canvases", "focus", "paths", "drafts", "interests").forEach { write(it, "[]") }
        saveTwin(TwinProfile())
    }

    companion object {
        val STARTER_SKILLS = listOf(
            Skill(1, "Find UX jobs", listOf(
                SkillStep(SkillStepType.Search, "{input} UX designer jobs Bangalore"),
                SkillStep(SkillStepType.Read, "Job titles, companies, salary"),
                SkillStep(SkillStepType.IfContains, "salary"),
                SkillStep(SkillStepType.Ask, "List each role with company, location and salary. Mark the best three for a senior designer."),
                SkillStep(SkillStepType.Checkpoint, "Check the shortlist before saving"),
                SkillStep(SkillStepType.Save, "Job search"),
            ), 0),
            Skill(2, "Compare a product", listOf(
                SkillStep(SkillStepType.Search, "{input} review"),
                SkillStep(SkillStepType.Read, "Pros, cons, price"),
                SkillStep(SkillStepType.Ask, "Summarise pros, cons and the price range."),
                SkillStep(SkillStepType.Checkpoint, "Decide whether to keep it on the shortlist"),
                SkillStep(SkillStepType.Save, "Shopping"),
            ), 0),
        )
    }
}

// ---- JSON ----

private fun List<CheckItem>.checksJson() = JSONArray().also { a -> forEach { a.put(JSONObject().put("t", it.text).put("d", it.done)) } }
private fun JSONArray?.checks(): List<CheckItem> = if (this == null) emptyList() else List(length()) { getJSONObject(it).let { o -> CheckItem(o.optString("t"), o.optBoolean("d")) } }
private fun List<SavedLink>.linksJson() = JSONArray().also { a -> forEach { a.put(it.toJson()) } }
private fun JSONArray?.links(): List<SavedLink> = if (this == null) emptyList() else List(length()) { linkFrom(getJSONObject(it)) }

internal fun Goal.toJson() = JSONObject().put("id", id).put("t", title).put("a", area).put("s", sections.toJson())
    .put("c", checklist.checksJson())
    .put("b", JSONArray().also { a -> budget.forEach { a.put(JSONObject().put("l", it.label).put("v", it.amount)) } })
    .put("n", notes).put("k", links.linksJson()).put("ca", createdAt).put("la", lastActive).put("ar", archived)

internal fun goalFrom(o: JSONObject) = Goal(
    o.getLong("id"), o.optString("t"), o.optString("a"), o.optJSONArray("s").strings(), o.optJSONArray("c").checks(),
    o.optJSONArray("b").let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).let { b -> BudgetLine(b.optString("l"), b.optDouble("v", 0.0)) } } },
    o.optString("n"), o.optJSONArray("k").links(), o.optLong("ca"), o.optLong("la"), o.optBoolean("ar"),
)

internal fun Watch.toJson() = JSONObject().put("id", id).put("u", url).put("t", title).put("f", focus).put("x", lastText.take(30_000)).put("c", lastChecked).put("g", lastChange).put("k", lastChangeKind)
internal fun watchFrom(o: JSONObject) = Watch(o.getLong("id"), o.optString("u"), o.optString("t"), o.optString("f"), o.optString("x"), o.optLong("c"), o.optString("g"), o.optString("k"))

internal fun Skill.toJson() = JSONObject().put("id", id).put("n", name).put("c", createdAt)
    .put("s", JSONArray().also { a -> steps.forEach { a.put(JSONObject().put("t", it.type.name).put("v", it.value)) } })
internal fun skillFrom(o: JSONObject) = Skill(o.getLong("id"), o.optString("n"),
    o.optJSONArray("s").let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it) }.mapNotNull { s ->
        runCatching { SkillStep(SkillStepType.valueOf(s.getString("t")), s.optString("v")) }.getOrNull() } }, o.optLong("c"))

internal fun Room.toJson() = JSONObject().put("id", id).put("n", name).put("p", people.toJson()).put("c", createdAt)
    .put("no", JSONArray().also { a -> notes.forEach { a.put(JSONObject().put("a", it.author).put("t", it.text).put("u", it.url).put("ts", it.time)) } })
    .put("o", JSONArray().also { a -> options.forEach { a.put(JSONObject().put("t", it.text).put("v", it.votes.toJson())) } })
    .put("ac", actions.checksJson()).put("d", decisions.toJson())
internal fun roomFrom(o: JSONObject) = Room(o.getLong("id"), o.optString("n"), o.optJSONArray("p").strings(),
    o.optJSONArray("no").let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).let { n -> RoomNote(n.optString("a"), n.optString("t"), n.optString("u"), n.optLong("ts")) } } },
    o.optJSONArray("o").let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).let { n -> RoomOption(n.optString("t"), n.optJSONArray("v").strings()) } } },
    o.optJSONArray("ac").checks(), o.optJSONArray("d").strings(), o.optLong("c"))

internal fun Canvas.toJson() = JSONObject().put("id", id).put("n", name).put("c", createdAt)
    .put("i", JSONArray().also { a -> items.forEach { a.put(JSONObject().put("id", it.id).put("k", it.kind).put("x", it.content).put("px", it.x.toDouble()).put("py", it.y.toDouble())) } })
internal fun canvasFrom(o: JSONObject) = Canvas(o.getLong("id"), o.optString("n"),
    o.optJSONArray("i").let { a -> if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).let { n -> CanvasItem(n.getLong("id"), n.optString("k"), n.optString("x"), n.optDouble("px").toFloat(), n.optDouble("py").toFloat()) } } },
    o.optLong("c"))

internal fun FocusSession.toJson() = JSONObject().put("id", id).put("o", objective).put("s", start).put("m", minutes).put("d", completed).put("l", savedForLater.linksJson())
internal fun focusFrom(o: JSONObject) = FocusSession(o.getLong("id"), o.optString("o"), o.optLong("s"), o.optInt("m"), o.optBoolean("d"), o.optJSONArray("l").links())

internal fun LearningPath.toJson() = JSONObject().put("id", id).put("t", topic).put("c", createdAt)
    .put("d", JSONArray().also { a -> done.forEach { a.put(it) } })
    .put("s", JSONObject().also { j -> scores.forEach { (k, v) -> j.put(k.toString(), v) } })
internal fun pathFrom(o: JSONObject) = LearningPath(o.getLong("id"), o.optString("t"),
    o.optJSONArray("d").let { a -> if (a == null) emptyList() else List(a.length()) { a.getInt(it) } },
    o.optJSONObject("s").let { j -> if (j == null) emptyMap() else j.keys().asSequence().associate { it.toInt() to j.getInt(it) } }, o.optLong("c"))

internal fun FormDraft.toJson() = JSONObject().put("u", url).put("ts", time).put("v", JSONObject().also { j -> values.forEach { (k, v) -> j.put(k, v) } })
internal fun draftFrom(o: JSONObject) = FormDraft(o.optString("u"), o.optJSONObject("v").let { j -> if (j == null) emptyMap() else j.keys().asSequence().associateWith { j.optString(it) } }, o.optLong("ts"))

internal fun TwinProfile.toJson() = JSONObject().put("e", enabled).put("b", budgetLimit).put("br", brands).put("d", design).put("l", learning).put("t", travel).put("w", work).put("c", criteria)
internal fun twinFrom(o: JSONObject) = TwinProfile(o.optBoolean("e", true), o.optString("b"), o.optString("br"), o.optString("d"), o.optString("l"), o.optString("t"), o.optString("w"), o.optString("c"))
