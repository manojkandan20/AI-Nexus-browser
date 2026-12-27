package com.manoj.nexus.ai

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * A small, dependency-free client for the Claude Messages API using HttpURLConnection.
 * It's the fallback when the SDK can't run on a device, and the connection test, because it
 * always reports the exact HTTP status and error text.
 */
class RawClaude(private val apiKey: String, private val effort: String) {
    data class Http(val status: Int, val body: String, val error: String? = null)

    private fun post(body: JSONObject, beta: String? = null): Http = runCatching {
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20_000; c.readTimeout = 120_000
        c.doOutput = true
        c.setRequestProperty("x-api-key", apiKey)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.setRequestProperty("content-type", "application/json")
        if (beta != null) c.setRequestProperty("anthropic-beta", beta)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val status = c.responseCode
        val text = (if (status in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        Http(status, text)
    }.getOrElse { e -> Http(-1, "", e.javaClass.simpleName + ": " + (e.message ?: "")) }

    private fun messageBody(model: String, system: String, content: JSONArray, maxTokens: Int) = JSONObject()
        .put("model", model).put("max_tokens", maxTokens).put("system", system)
        .put("output_config", JSONObject().put("effort", effort))
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))

    fun complete(model: String, system: String, prompt: String, jpegs: List<ByteArray> = emptyList(), maxTokens: Int = 8000): AiResult {
        val content = JSONArray()
        jpegs.take(8).forEach { b ->
            content.put(JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", java.util.Base64.getEncoder().encodeToString(b))))
        }
        content.put(JSONObject().put("type", "text").put("text", prompt))
        val r = post(messageBody(model, system, content, maxTokens))
        return toResult(r).first
    }

    fun research(model: String, system: String, prompt: String): Pair<AiResult, List<Source>> {
        val body = messageBody(model, system, JSONArray().put(JSONObject().put("type", "text").put("text", prompt)), 12000)
            .put("tools", JSONArray().put(JSONObject().put("type", "web_search_20260318").put("name", "web_search").put("max_uses", 6)))
        val sources = LinkedHashMap<String, Source>()
        val texts = mutableListOf<String>()
        var rounds = 0
        while (true) {
            val r = post(body)
            if (r.status !in 200..299) return toResult(r).first to emptyList()
            val o = runCatching { JSONObject(r.body) }.getOrNull() ?: return AiResult.Failure("The AI's answer couldn't be read.", r.body.take(300)) to emptyList()
            val blocks = o.optJSONArray("content") ?: JSONArray()
            for (i in 0 until blocks.length()) {
                val b = blocks.getJSONObject(i)
                when (b.optString("type")) {
                    "text" -> texts += b.optString("text")
                    "web_search_tool_result" -> b.optJSONArray("content")?.let { arr ->
                        for (j in 0 until arr.length()) arr.optJSONObject(j)?.let { s -> if (s.has("url")) sources.putIfAbsent(s.getString("url"), Source(s.optString("title"), s.getString("url"))) }
                    }
                }
            }
            val stop = o.optString("stop_reason")
            if (stop == "refusal") return AiResult.Refused("The AI declined this request.") to emptyList()
            if (stop == "pause_turn" && rounds++ < 3) {
                body.getJSONArray("messages").put(JSONObject().put("role", "assistant").put("content", blocks)); continue
            }
            break
        }
        val text = texts.joinToString("\n").trim()
        return (if (text.isBlank()) AiResult.Failure("The research came back empty.", "No text in the answer.") else AiResult.Success(text)) to sources.values.toList()
    }

    /** Turns an HTTP answer into a result with a plain message and the exact status and error text. */
    fun toResult(r: Http): Pair<AiResult, String> {
        if (r.status == -1) return AiResult.Failure(
            "Nexus couldn't reach Anthropic. Check your internet connection, VPN or Private DNS, then try again.",
            "Network error: ${r.error}",
        ) to "network"
        val err = runCatching { JSONObject(r.body).optJSONObject("error") }.getOrNull()
        val type = err?.optString("type").orEmpty()
        val msg = err?.optString("message").orEmpty()
        val detail = "HTTP ${r.status}${if (type.isNotBlank()) " $type" else ""}: ${msg.ifBlank { r.body.take(300) }}"
        if (r.status in 200..299) {
            val o = runCatching { JSONObject(r.body) }.getOrNull() ?: return AiResult.Failure("The AI's answer couldn't be read.", r.body.take(300)) to "parse"
            if (o.optString("stop_reason") == "refusal") return AiResult.Refused("The AI declined this request.") to "refusal"
            val blocks = o.optJSONArray("content") ?: JSONArray()
            val text = (0 until blocks.length()).mapNotNull { blocks.optJSONObject(it) }.filter { it.optString("type") == "text" }.joinToString("\n") { it.optString("text") }.trim()
            return (if (text.isBlank()) AiResult.Failure("The AI returned an empty answer.", "stop_reason: ${o.optString("stop_reason")}") else AiResult.Success(text)) to "ok"
        }
        val lower = (msg + " " + r.body).lowercase()
        val plain = when {
            r.status == 401 -> "Anthropic didn't accept this API key. Copy the whole key again from console.anthropic.com (Settings, API keys) and make sure it hasn't been deleted."
            r.status == 403 -> "This key isn't allowed to make this request. Check the key's workspace and permissions in the Anthropic Console."
            r.status == 404 || "model" in lower && ("not found" in lower || "not_found" in lower) -> "This key can't use the model in Settings. Try claude-opus-5-5 or claude-sonnet-5-6."
            "credit" in lower || "billing" in lower || "balance" in lower -> "Your Anthropic account has no credit. Add credit in the Anthropic Console under Billing. A Claude.ai subscription doesn't include API credit."
            "retention" in lower || "zero data" in lower -> "This model needs 30-day data retention on your Anthropic account. Use claude-opus-5-5 instead."
            r.status == 429 -> "Too many requests or a rate limit. Wait a minute and try again."
            r.status == 529 || r.status >= 500 -> "Anthropic is busy right now. Try again in a minute."
            else -> "Anthropic couldn't accept this request."
        }
        return AiResult.Failure(plain, detail) to "http"
    }

    /** A cheap end-to-end check: the key, the network and the model, with the exact reason when it fails. */
    fun test(model: String): Pair<AiResult, String> {
        val body = JSONObject().put("model", model).put("max_tokens", 16)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply with exactly: Connected.")))
        return toResult(post(body))
    }
}

/** Cleans a pasted key: no spaces, line breaks, quotes or invisible characters. */
fun cleanApiKey(raw: String): String = raw.filter { !it.isWhitespace() && it.code in 33..126 && it != '"' && it != '\'' && it != '`' }

fun maskKey(key: String): String = if (key.length < 12) "(too short)" else key.take(10) + "…" + key.takeLast(4) + " (${key.length} characters)"
