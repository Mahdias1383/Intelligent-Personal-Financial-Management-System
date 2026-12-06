package com.example.ai

import android.util.Log
import com.example.core.JalaliCalendarEngine
import com.example.domain.DailyFinancialNewsFeed
import com.example.domain.DailyFinancialNewsFeedEngine
import com.example.domain.DailyFinancialNewsTopic
import com.example.domain.DailyFinancialNewsUserContext
import com.example.domain.GroundedSearchSource
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "GoogleSearchNewsSvc"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Fetches live daily financial news and personal finance tips grounded in **Google Search**
 * via Firebase AI Logic (`Firebase.ai` with `Tool.googleSearch()`).
 *
 * Uses lazy initialization, `gemini-4-hydrogen` (`ThinkingLevel.LOW`) as primary model with
 * split-timeout automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) strictly
 * on transient availability failures (timeouts, 429, 503/504), streaming chunk collection, and
 * full extraction of Google Search grounding citations (`groundingChunks` & `webSearchQueries`).
 */
class FirebaseAiGoogleSearchNewsService {

    private val sharedSystemInstruction = content {
        text(
            "You are a concise, accurate Persian personal finance journalist and advisor. " +
                "Always use the Google Search tool to pull real, current daily financial news and practical " +
                "personal finance tips. Write clear, helpful Persian (فارسی) copy and output strictly valid JSON " +
                "matching the requested schema without markdown code fences."
        )
    }

    private fun createGroundedModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.4f
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = sharedSystemInstruction,
        tools = listOf(Tool.googleSearch())
    )

    // Lazy initialization ensures Firebase.ai is only evaluated after MainActivity wires App Check.
    private val primaryModel: GenerativeModel by lazy {
        createGroundedModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createGroundedModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    suspend fun fetchDailyGroundedFeed(
        topic: DailyFinancialNewsTopic,
        userContext: DailyFinancialNewsUserContext
    ): DailyFinancialNewsFeed {
        val todayJalali = JalaliCalendarEngine.todayJalali()
        val timeDisplay = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val prompt = DailyFinancialNewsFeedEngine.buildGoogleSearchPrompt(
            topic = topic,
            todayJalali = todayJalali,
            userContext = userContext
        )

        val (rawPayload, modelUsed) = runWithTransientFailover { model, modelName ->
            val accumulatedText = StringBuilder()
            val collectedSources = LinkedHashMap<String, GroundedSearchSource>()
            val collectedQueries = LinkedHashSet<String>()

            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulatedText.append(delta)
                }
                val metadata = chunk.candidates.firstOrNull()?.groundingMetadata
                if (metadata != null) {
                    metadata.webSearchQueries.forEach { q ->
                        if (q.isNotBlank()) collectedQueries.add(q.trim())
                    }
                    metadata.groundingChunks.forEach { groundingChunk ->
                        val web = groundingChunk.web ?: return@forEach
                        val safeUrl = DailyFinancialNewsFeedEngine.sanitizeHttpUrl(web.uri) ?: return@forEach
                        val domain = web.domain?.trim().orEmpty()
                            .ifBlank { DailyFinancialNewsFeedEngine.extractHost(safeUrl) }
                        val title = web.title?.trim().orEmpty().ifBlank { domain }
                        collectedSources.putIfAbsent(
                            safeUrl,
                            GroundedSearchSource(title = title, domain = domain, url = safeUrl)
                        )
                    }
                }
            }

            Triple(
                accumulatedText.toString(),
                collectedSources.values.toList(),
                collectedQueries.toList()
            ) to modelName
        }

        val (rawText, sources, queries) = rawPayload
        if (rawText.isBlank()) {
            throw IllegalStateException("پاسخ خالی از سرویس جستجوی مالی گوگل دریافت شد.")
        }

        val feed = DailyFinancialNewsFeedEngine.parseGroundedResponse(
            rawText = rawText,
            topic = topic,
            todayJalali = todayJalali,
            fetchedTimeDisplay = timeDisplay,
            groundingSources = sources,
            searchQueries = queries,
            modelUsed = modelUsed
        )

        if (feed.items.isEmpty()) {
            throw IllegalStateException("اطلاعات خبری قابل نمایش از نتایج جستجو استخراج نشد. لطفاً دوباره تلاش کنید.")
        }

        return feed
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    private suspend fun <T> runWithTransientFailover(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryModel, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Google Search model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Google Search model hit transient failure; failing over", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel, FALLBACK_MODEL_NAME)
        }
    }
}
