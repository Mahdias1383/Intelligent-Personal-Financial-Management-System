package com.example.ai

import android.util.Log
import com.example.core.JalaliCalendarEngine
import com.example.domain.AiPayoffOptimizationGoal
import com.example.domain.AiSmartDebtPayoffEngine
import com.example.domain.AiSmartDebtPayoffRecommendation
import com.example.domain.SmartDebtPayoffSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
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

private const val TAG = "AiDebtPayoffRecSvc"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val PAYOFF_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val PAYOFF_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val PAYOFF_TRANSIENT_PHRASES = listOf(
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
 * Production AI Smart Debt Payoff Recommendation Engine backed by Firebase AI Logic (`Firebase.ai`).
 *
 * - Authenticated via App Check configured in `MainActivity.onCreate()` (no API keys).
 * - Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s) with automatic failover to
 *   `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, 35s) strictly on transient errors.
 * - Uses `Schema.obj(...)` structured JSON via `generateContentStream(...)` plus live streaming Q&A.
 */
class FirebaseAiSmartDebtPayoffService {

    private val strategistSystemInstruction = content {
        text(
            "You are Tarazino's quantitative debt payoff strategist specializing in interest-cost minimization " +
                "for Iranian loans, credit cards, and BNPL installments. Always provide mathematically grounded, " +
                "concise, actionable recommendations in natural Persian (فارسی)."
        )
    }

    private val recommendationSchema = Schema.obj(
        properties = mapOf(
            "recommendedFirstLoanId" to Schema.integer(
                description = "Exact obligationId integer of the #1 loan to pay off first from the provided active loans"
            ),
            "recommendedFirstLoanTitleFa" to Schema.string(
                description = "Persian title of the #1 recommended loan to pay off first"
            ),
            "strategyNameFa" to Schema.string(
                description = "Short Persian name for the recommended payoff strategy, e.g. استراتژی بهمن هوشمند (حداقل‌سازی سود)"
            ),
            "headlineVerdictFa" to Schema.string(
                description = "Punchy 2-sentence Persian verdict stating which loan to attack first and how much total interest it saves"
            ),
            "whyThisLoanFirstFa" to Schema.string(
                description = "2-to-3 sentence Persian explanation citing the loan's APR, monthly interest burn, and mathematical impact"
            ),
            "interestSavingsExplanationFa" to Schema.string(
                description = "1-to-2 sentence Persian comparison of total interest saved vs minimum payments and vs snowball strategy"
            ),
            "orderedLoanPlan" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "obligationId" to Schema.integer(description = "Exact obligationId from input"),
                        "rank" to Schema.integer(description = "1-based payoff priority rank"),
                        "titleFa" to Schema.string(description = "Persian title of the loan"),
                        "actionBadgeFa" to Schema.string(description = "Short Persian badge e.g. هدف شماره ۱, اولویت دوم, حداقل قسط"),
                        "reasonFa" to Schema.string(description = "Concise 1-sentence Persian reason for this rank"),
                        "recommendedExtraMonthlyToman" to Schema.integer(description = "Extra monthly Toman to direct to this loan now (integer >= 0)")
                    )
                ),
                description = "Ranked payoff sequence for all active loans"
            ),
            "executionChecklistFa" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 concrete sequential Persian steps to execute this payoff strategy this month"
            ),
            "cautionNoteFa" to Schema.string(
                description = "1 concise Persian caution note regarding early settlement discount rules or overdue penalties"
            )
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recommendationSchema
        temperature = 0.25f
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun followUpConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.40f
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = strategistSystemInstruction
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = strategistSystemInstruction
        )
    }

    private val primaryFollowUpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = followUpConfig(ThinkingLevel.LOW),
            systemInstruction = strategistSystemInstruction
        )
    }

    private val fallbackFollowUpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = followUpConfig(ThinkingLevel.MINIMAL),
            systemInstruction = strategistSystemInstruction
        )
    }

    suspend fun generateSmartRecommendation(
        snapshot: SmartDebtPayoffSnapshot,
        goal: AiPayoffOptimizationGoal,
        anonymizeNames: Boolean
    ): AiSmartDebtPayoffRecommendation {
        val todayJalali = JalaliCalendarEngine.todayJalali()
        val timeDisplay = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val prompt = AiSmartDebtPayoffEngine.buildRecommendationPrompt(
            snapshot = snapshot,
            goal = goal,
            anonymizeNames = anonymizeNames
        )

        val (rawJson, modelUsed) = runWithTransientFailover(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel
        ) { model, modelName ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to modelName
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("پاسخ خالی از موتور پیشنهاد هوشمند تسویه بدهی دریافت شد.")
        }

        return AiSmartDebtPayoffEngine.parseStructuredRecommendationJson(
            rawJson = rawJson,
            snapshot = snapshot,
            goal = goal,
            generatedDateJalali = todayJalali,
            generatedTimeDisplay = timeDisplay,
            modelUsed = modelUsed
        )
    }

    suspend fun streamFollowUpStrategyAnswer(
        snapshot: SmartDebtPayoffSnapshot,
        currentRecommendation: AiSmartDebtPayoffRecommendation?,
        userQuestionFa: String,
        anonymizeNames: Boolean,
        onPartialUpdate: (String) -> Unit
    ): Pair<String, String> {
        val prompt = AiSmartDebtPayoffEngine.buildFollowUpPrompt(
            snapshot = snapshot,
            currentRecommendation = currentRecommendation,
            userQuestionFa = userQuestionFa,
            anonymizeNames = anonymizeNames
        )

        val (fullAnswer, modelUsed) = runWithTransientFailover(
            primary = primaryFollowUpModel,
            fallback = fallbackFollowUpModel
        ) { model, modelName ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialUpdate(buffer.toString())
                }
            }
            buffer.toString().trim() to modelName
        }

        if (fullAnswer.isBlank()) {
            throw IllegalStateException("پاسخ خالی از مشاور هوشمند دریافت شد.")
        }
        return fullAnswer to modelUsed
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || PAYOFF_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return PAYOFF_TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                PAYOFF_TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithTransientFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (model: GenerativeModel, modelName: String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; failing over to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallback, FALLBACK_MODEL_NAME)
        }
    }
}
