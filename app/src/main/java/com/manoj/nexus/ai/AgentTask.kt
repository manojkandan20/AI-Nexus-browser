package com.manoj.nexus.ai

import org.json.JSONArray
import org.json.JSONObject

/** One thing to do. [query] is the web search that starts it. */
data class TaskStep(val label: String, val query: String, val done: Boolean = false)

/**
 * A plan the person is working through, one step at a time. It is saved on the phone, so closing the app
 * doesn't lose their place. Pure data, so the rules can be unit tested.
 */
data class AgentTask(val goal: String, val steps: List<TaskStep>, val budget: String? = null) {
    /** The first step not done yet, or -1 when everything is done. */
    val current: Int get() = steps.indexOfFirst { !it.done }
    val finished: Boolean get() = current < 0
    val doneCount: Int get() = steps.count { it.done }

    fun mark(index: Int, done: Boolean): AgentTask = copy(steps = steps.mapIndexed { i, s -> if (i == index) s.copy(done = done) else s })

    /** One line for Home, Tasks and the strip on a page. */
    val status: String get() = if (finished) "All ${steps.size} steps done" else "Step ${current + 1} of ${steps.size}: ${steps[current].label}"

    fun toJson(): String = JSONObject()
        .put("goal", goal).put("budget", budget ?: "")
        .put("steps", JSONArray(steps.map { JSONObject().put("label", it.label).put("query", it.query).put("done", it.done) }))
        .toString()

    companion object {
        fun of(plan: IntentPlan) = AgentTask(plan.goal, plan.steps.map { TaskStep(it.label, it.query?.takeIf { q -> q.isNotBlank() } ?: it.label) }, plan.budget)

        fun fromJson(text: String): AgentTask? = runCatching {
            val o = JSONObject(text)
            val a = o.getJSONArray("steps")
            AgentTask(
                o.getString("goal"),
                List(a.length()) { i -> a.getJSONObject(i).let { TaskStep(it.getString("label"), it.getString("query"), it.optBoolean("done")) } },
                o.optString("budget").takeIf { it.isNotBlank() },
            ).takeIf { it.steps.isNotEmpty() }
        }.getOrNull()
    }
}
