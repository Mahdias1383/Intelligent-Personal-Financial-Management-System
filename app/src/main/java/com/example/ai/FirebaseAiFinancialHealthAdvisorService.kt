package com.example.ai

import android.util.Log
import com.example.core.JalaliCalendarEngine
import com.example.domain.AiAdvisorFocusMode
import com.example.domain.AiFinancialHealthAdvice
import com.example.domain.AiFinancialHealthAdvisorEngine
import com.example.domain.FinancialHealthScoreSnapshot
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

private const val TAG = "AiHealthAdvisorSvc"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_PHRASES = listOf(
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
 * Production AI Financial Health Score & DTI Advisor powered by Firebase AI Logic (`Firebase.ai`).
 *
 * Strictly follows Firebase AI Logic best practices:
 * - Zero API keys (authenticated via Firebase App Check configured in `MainActivity.onCreate()`).
 * - Primary model `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout automatic failover
 *   (25s primary -> 35s fallback) to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) strictly on
 *   transient availability failures (timeouts, 429, 503/504).
 * - Strict `Schema.obj(...)` structured JSON output (`responseMimeType = "application/json"`)
 *   collected via `generateContentStream(...)`.
 * - Live streaming follow-up Q&A grounded in the user's real DTI & debt snapshot.
 */
class FirebaseAiFinancialHealthAdvisorService {

    private val adviceSystemInstruction = content {
        text(
            "You are Tarazino's senior certified personal financial advisor specializing in Iranian household " +
                "debt-to-income (DTI) optimization, loan payoff sequencing, and practical monthly money-saving strategies. " +
                "Always respond in clear, actionable, encouraging Persian (فارسی) with realistic Iranian Toman amounts."
        )
    }

    private val structuredAdviceSchema = Schema.obj(
        properties = mapOf(
            "executiveVerdictFa" to Schema.string(
                description = "2-sentence Persian executive summary of the user's financial health score and overall debt posture"
            ),
            "dtiAnalysisFa" to Schema.string(
                description = "Concise 2-to-3 sentence Persian explanation evaluating the user's exact DTI percentage and free monthly cashflow"
            ),
            "targetDtiPercent" to Schema.integer(
                description = "Realistic target DTI percentage (integer between 15 and 40) for the next 90 days"
            ),
            "estimatedMonthlySavingsToman" to Schema.integer(
                description = "Estimated total realistic monthly savings in Iranian Toman if recommendations are applied"
            ),
            "moneySavingInsights" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "titleFa" to Schema.string(description = "Short Persian title for this money-saving insight"),
                        "categoryFa" to Schema.string(description = "Short Persian category badge e.g. کاهش بهره, مدیریت بودجه, تسویه هوشمند, قبوض ثابت"),
                        "descriptionFa" to Schema.string(description = "Personalized 1-to-2 sentence Persian explanation citing the user's numbers"),
                        "estimatedMonthlySavingToman" to Schema.integer(description = "Estimated monthly saving in Toman (integer >= 0)"),
                        "difficultyFa" to Schema.string(description = "One of: آسان, متوسط, پیشرفته"),
                        "actionStepFa" to Schema.string(description = "One concrete, immediately executable Persian action step")
                    )
                ),
                description = "3 to 5 personalized money-saving insights ordered by impact"
            ),
            "thirtyDayActionPlanFa" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 concrete sequential Persian action steps for the next 30 days"
            ),
            "riskWatchoutFa" to Schema.string(
                description = "1 concise Persian warning highlighting the top financial risk to monitor this month"
            )
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = structuredAdviceSchema
        temperature = 0.35f
        // Shared with internal thinking tokens; 4096 safely covers rich Persian structured JSON lists.
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun followUpConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.45f
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Lazy initialization ensures Firebase.ai is only evaluated after MainActivity wires App Check.
    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = adviceSystemInstruction
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = adviceSystemInstruction
        )
    }

    private val primaryFollowUpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = followUpConfig(ThinkingLevel.LOW),
            systemInstruction = adviceSystemInstruction
        )
    }

    private val fallbackFollowUpModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = followUpConfig(ThinkingLevel.MINIMAL),
            systemInstruction = adviceSystemInstruction
        )
    }

    /**
     * Generates a structured personalized financial health & money-saving advisory report via
     * `generateContentStream(...)` with automatic split-timeout failover.
     */
    suspend fun generateStructuredHealthAdvice(
        snapshot: FinancialHealthScoreSnapshot,
        focusMode: AiAdvisorFocusMode,
        anonymizeNames: Boolean
    ): AiFinancialHealthAdvice {
        val todayJalali = JalaliCalendarEngine.todayJalali()
        val timeDisplay = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val prompt = AiFinancialHealthAdvisorEngine.buildAdvisorPrompt(
            snapshot = snapshot,
            focusMode = focusMode,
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
            throw IllegalStateException("پاسخ خالی از سرویس تحلیل هوشمند سلامت مالی دریافت شد.")
        }

        return AiFinancialHealthAdvisorEngine.parseStructuredAdviceJson(
            rawJson = rawJson,
            focusMode = focusMode,
            generatedDateJalali = todayJalali,
            generatedTimeDisplay = timeDisplay,
            modelUsed = modelUsed,
            fallbackTargetDti = snapshot.targetDtiPercent
        )
    }

    /**
     * Streams a personalized Persian answer to a user's follow-up financial question grounded in
     * their live DTI & debt snapshot. Emits incremental accumulated text via [onStreamingUpdate].
     */
    suspend fun streamFollowUpQuestion(
        snapshot: FinancialHealthScoreSnapshot,
        questionFa: String,
        anonymizeNames: Boolean,
        onStreamingUpdate: (String) -> Unit
    ): Pair<String, String> {
        val prompt = AiFinancialHealthAdvisorEngine.buildFollowUpQuestionPrompt(
            snapshot = snapshot,
            questionFa = questionFa,
            anonymizeNames = anonymizeNames
        )

        val (fullReply, modelUsed) = runWithTransientFailover(
            primary = primaryFollowUpModel,
            fallback = fallbackFollowUpModel
        ) { model, modelName ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamingUpdate(accumulated.toString())
                }
            }
            accumulated.toString() to modelName
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("پاسخ خالی از مشاور هوشمند دریافت شد.")
        }
        return fullReply.trim() to modelUsed
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithTransientFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI health advisor model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI health advisor model hit transient failure; falling back", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallback, FALLBACK_MODEL_NAME)
        }
    }
}
