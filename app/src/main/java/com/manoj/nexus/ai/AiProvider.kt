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
    data class Failure(val message: String) : AiResult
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

    override suspend fun complete(system: String, prompt: String, imageUrl: String?): AiResult = withContext(Dispatchers.IO) {
        try {
            val builder = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(system)
                .outputConfig(BetaOutputConfig.builder().effort(effortValue()).build())
                // Server-side fallbacks: if a safety classifier declines, the API retries on a suitable model.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
            if (imageUrl != null) {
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
                return@withContext AiResult.Refused("The AI declined this request.")
            }
            val text = response.content().mapNotNull { block -> block.text().orElse(null)?.text() }
                .joinToString("\n").trim()
            if (text.isBlank()) AiResult.Failure("The AI returned an empty answer.") else AiResult.Success(text)
        } catch (e: AnthropicServiceException) {
            AiResult.Failure(
                when (e.statusCode()) {
                    401, 403 -> "The API key was not accepted. Check it in Settings."
                    404 -> "The model name in Settings was not found."
                    429 -> "Too many requests right now. Try again in a minute."
                    in 500..599 -> "The AI service is busy. Try again shortly."
                    else -> "The AI request failed (${e.statusCode()})."
                },
            )
        } catch (e: Exception) {
            AiResult.Failure("Couldn't reach the AI service. Check your connection.")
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
            (if (text.isBlank()) AiResult.Failure("The research came back empty.") else AiResult.Success(text)) to sources.values.toList()
        } catch (e: AnthropicServiceException) {
            AiResult.Failure("The research request failed (${e.statusCode()}).") to emptyList()
        } catch (e: Exception) {
            AiResult.Failure("Couldn't reach the AI service. Check your connection.") to emptyList()
        }
    }

    private fun effortValue(): BetaOutputConfig.Effort = when (effort.lowercase()) {
        "low" -> BetaOutputConfig.Effort.LOW
        "high" -> BetaOutputConfig.Effort.HIGH
        else -> BetaOutputConfig.Effort.MEDIUM
    }
}
