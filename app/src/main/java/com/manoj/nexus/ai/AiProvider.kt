package com.manoj.nexus.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaImageBlockParam
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.BetaUrlImageSource
import com.anthropic.models.beta.messages.BetaWebSearchTool20260318
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration

/** What an AI call can come back with. Screens show each case honestly; nothing is faked. */
sealed interface AiResult {
    data class Success(val text: String) : AiResult
    /** No key yet, or the person has not agreed to send page text. The feature falls back to on-device tools. */
    data object NotConfigured : AiResult
    data class Refused(val reason: String) : AiResult
    /** [detail] is the technical reason (status code and the service's own message), shown under "Details". */
    data class Failure(val message: String, val detail: String? = null) : AiResult
}

/**
 * Pluggable AI provider. The app ships one implementation (Claude). Another provider can be
 * added by implementing this interface and returning it from [AiProviders.current].
 */
interface AiProvider {
    val name: String
    suspend fun complete(system: String, prompt: String, imageUrl: String? = null): AiResult

    /** Web research with the provider's own search tool. Returns the answer and the sites it used. */
    suspend fun research(system: String, prompt: String): Pair<AiResult, List<Source>> = AiResult.NotConfigured to emptyList()

    /** Looks at several pictures together with text (16. Visual Search Canvas). JPEG bytes, small sizes. */
    suspend fun completeImages(system: String, prompt: String, jpegs: List<ByteArray>): AiResult = AiResult.NotConfigured
}

data class Source(val title: String, val url: String)

/** Used when there is no key. Every AI feature checks for this and uses its offline path. */
object OfflineProvider : AiProvider {
    override val name = "On-device"
    override suspend fun complete(system: String, prompt: String, imageUrl: String?): AiResult = AiResult.NotConfigured
}

/**
 * Claude through the official Anthropic Java SDK.
 * Uses the beta Messages endpoint so server-side refusal fallbacks can be on.
 */
const val FALLBACK_MODEL = "claude-opus-5-5"

class ClaudeProvider(
    private val apiKey: String,
    private val model: String,
    private val effort: String,
) : AiProvider {
    override val name = "Claude"

    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofSeconds(120))
            .build()
    }

    /** The model actually used last, which can differ from [model] after a fallback. */
    var usedModel: String = model
        private set

    override suspend fun complete(system: String, prompt: String, imageUrl: String?): AiResult = withContext(Dispatchers.IO) {
        val first = completeWith(model, system, prompt, imageUrl)
        // Some accounts can't use the newest model (for example without 30-day data retention).
        // Try the previous model once before giving up, and say so in the answer.
        if (first is AiResult.Failure && shouldTryFallback(first) && model != FALLBACK_MODEL) {
            when (val second = completeWith(FALLBACK_MODEL, system, prompt, imageUrl)) {
                is AiResult.Success -> { usedModel = FALLBACK_MODEL; AiResult.Success(second.text) }
                else -> first
            }
        } else {
            if (first is AiResult.Success) usedModel = model
            first
        }
    }

    private fun shouldTryFallback(f: AiResult.Failure): Boolean {
        val d = (f.detail ?: "").lowercase()
        return d.startsWith("http 404") || (d.startsWith("http 400") && (d.contains("retention") || d.contains("model") || d.contains("zero data")))
    }

    override suspend fun completeImages(system: String, prompt: String, jpegs: List<ByteArray>): AiResult = withContext(Dispatchers.IO) {
        completeWith(model, system, prompt, null, jpegs)
    }

    private fun completeWith(modelId: String, system: String, prompt: String, imageUrl: String?, jpegs: List<ByteArray> = emptyList()): AiResult {
        return try {
            val builder = MessageCreateParams.builder()
                .model(modelId)
                .maxTokens(16000L)
                .system(system)
                .outputConfig(BetaOutputConfig.builder().effort(effortValue()).build())
                // Server-side fallbacks: if a safety classifier declines, the API retries on a suitable model.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
            if (jpegs.isNotEmpty()) {
                builder.addUserMessageOfContentBlockParams(
                    jpegs.take(8).map { bytes ->
                        BetaContentBlockParam.ofImage(
                            BetaImageBlockParam.builder()
                                .source(
                                    com.anthropic.models.beta.messages.BetaBase64ImageSource.builder()
                                        .mediaType(com.anthropic.models.beta.messages.BetaBase64ImageSource.MediaType.IMAGE_JPEG)
                                        .data(java.util.Base64.getEncoder().encodeToString(bytes))
                                        .build(),
                                )
                                .build(),
                        )
                    } + BetaContentBlockParam.ofText(prompt),
                )
            } else if (imageUrl != null) {
                builder.addUserMessageOfContentBlockParams(
                    listOf(
                        BetaContentBlockParam.ofImage(
                            BetaImageBlockParam.builder()
                                .source(BetaUrlImageSource.builder().url(imageUrl).build())
                                .build(),
                        ),
                        BetaContentBlockParam.ofText(prompt),
                    ),
                )
            } else {
                builder.addUserMessage(prompt)
            }
            val response = client.beta().messages().create(builder.build())
            if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
                return AiResult.Refused("The AI declined this request.")
            }
            val text = response.content().mapNotNull { block -> block.text().orElse(null)?.text() }
                .joinToString("\n").trim()
            if (text.isBlank()) AiResult.Failure("The AI returned an empty answer.", "stop reason: ${response.stopReason().orElse(null)}")
            else AiResult.Success(text)
        } catch (e: AnthropicServiceException) {
            serviceFailure(e)
        } catch (e: Throwable) {
            // Catch everything (including Errors). If the SDK can't run on this phone, use plain HTTP instead.
            val sdk = ioFailure(e)
            when (val raw = RawClaude(apiKey, effort).complete(modelId, system, prompt, jpegs)) {
                is AiResult.Failure -> raw.copy(detail = (raw.detail ?: "") + " · SDK: " + (sdk.detail ?: ""))
                else -> raw
            }
        }
    }

    override suspend fun research(system: String, prompt: String): Pair<AiResult, List<Source>> = withContext(Dispatchers.IO) {
        try {
            val builder = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(system)
                .outputConfig(BetaOutputConfig.builder().effort(effortValue()).build())
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .addTool(BetaWebSearchTool20260318.builder().maxUses(6L).build())
                .addUserMessage(prompt)
            val sources = LinkedHashMap<String, Source>()
            val texts = mutableListOf<String>()
            var rounds = 0
            while (true) {
                val response = client.beta().messages().create(builder.build())
                response.content().forEach { block ->
                    block.text().orElse(null)?.let { texts += it.text() }
                    block.webSearchToolResult().orElse(null)?.content()?.resultBlocks()?.orElse(null)?.forEach { r ->
                        sources.putIfAbsent(r.url(), Source(r.title(), r.url()))
                    }
                }
                val stop = response.stopReason().orElse(null)
                if (stop == BetaStopReason.REFUSAL) return@withContext AiResult.Refused("The AI declined this request.") to emptyList()
                // A long search can pause; send the turn back so the server carries on.
                if (stop == BetaStopReason.PAUSE_TURN && rounds++ < 3) { builder.addMessage(response); continue }
                break
            }
            val text = texts.joinToString("\n").trim()
            (if (text.isBlank()) AiResult.Failure("The research came back empty.", "No text in the answer.") else AiResult.Success(text)) to sources.values.toList()
        } catch (e: AnthropicServiceException) {
            serviceFailure(e) to emptyList()
        } catch (e: Throwable) {
            val sdk = ioFailure(e)
            val (raw, src) = RawClaude(apiKey, effort).research(model, system, prompt)
            (if (raw is AiResult.Failure) raw.copy(detail = (raw.detail ?: "") + " · SDK: " + (sdk.detail ?: "")) else raw) to src
        }
    }

    private fun serviceFailure(e: AnthropicServiceException): AiResult.Failure {
        val code = e.statusCode()
        val detail = "HTTP $code: " + (e.message ?: "").take(400)
        val msg = when (code) {
            401 -> "Your API key wasn't accepted. Check that you copied the whole key from console.anthropic.com."
            403 -> "Your Anthropic account doesn't allow this request. Check the key's workspace and permissions."
            404 -> "The model in Settings wasn't found. Try claude-opus-5-5."
            400 -> if ((e.message ?: "").contains("credit", true) || (e.message ?: "").contains("billing", true))
                "Your Anthropic account has no credit left. Add credit at console.anthropic.com."
            else "The AI service couldn't accept this request."
            402 -> "Your Anthropic account has no credit left. Add credit at console.anthropic.com."
            413 -> "This page is too long to send. Try a shorter page or a summary first."
            429 -> "Too many requests right now. Wait a minute and try again."
            529, 503 -> "The AI service is busy. Try again shortly."
            in 500..599 -> "The AI service had a problem. Try again shortly."
            else -> "The AI request failed."
        }
        return AiResult.Failure(msg, detail)
    }

    private fun ioFailure(e: Throwable): AiResult.Failure {
        val name = e.javaClass.simpleName
        val msg = when {
            e is java.net.UnknownHostException -> "No internet connection, or the AI service can't be found."
            e is java.net.SocketTimeoutException || name.contains("Timeout", true) -> "The AI took too long to answer. Try again, or set effort to Fast."
            e is javax.net.ssl.SSLException -> "A secure connection to the AI service couldn't be made."
            e is LinkageError -> "This phone couldn't load part of the AI library."
            else -> "Couldn't reach the AI service."
        }
        return AiResult.Failure(msg, "$name: ${e.message ?: ""}".take(400) + (e.cause?.let { " · cause ${it.javaClass.simpleName}: ${it.message}".take(300) } ?: ""))
    }

    private fun effortValue(): BetaOutputConfig.Effort = when (effort.lowercase()) {
        "low" -> BetaOutputConfig.Effort.LOW
        "high" -> BetaOutputConfig.Effort.HIGH
        else -> BetaOutputConfig.Effort.MEDIUM
    }
}
