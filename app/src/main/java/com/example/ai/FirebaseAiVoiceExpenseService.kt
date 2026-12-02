package com.example.ai

import android.util.Log
import com.example.data.BudgetCategoryIconKey
import com.example.domain.AiProviderMode
import com.example.domain.ConnectivityPrivacyEngine
import com.example.domain.OnlineServiceInputsState
import com.example.domain.ParsedVoiceExpenseResult
import com.example.domain.VoiceExpenseAiRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private const val TAG = "FirebaseAiVoiceExpense"

/**
 * Production Voice Expense AI Parser powered by Firebase AI Logic (`Firebase.ai` with Gemini 3.8 Flash).
 * Converts natural spoken English or Persian expense utterances (e.g. "Spent 500k on food"
 * or "پانصد هزار تومان برای ناهار و سوپرمارکت خرج کردم") into structured JSON via `responseSchema`
 * for automatic Room database persistence.
 */
class FirebaseAiVoiceExpenseService : VoiceExpenseAiRepository {

    private val voiceExpenseResponseSchema = Schema.obj(
        properties = mapOf(
            "amountToman" to Schema.long(
                description = "Parsed expense monetary amount normalized to Iranian Toman as a non-negative integer. Interpret 'k'/'thousand'/'هزار' as x1,000, 'm'/'million'/'میلیون' as x1,000,000, 'b'/'میلیارد' as x1,000,000,000, and explicit Rials ('ریال'/'rial') by dividing by 10. Return 0 if no monetary amount was spoken."
            ),
            "categoryKey" to Schema.enumeration(
                values = BudgetCategoryIconKey.entries.map { it.name },
                description = "The single best-matching spending category key from the allowed enum values."
            ),
            "expenseTitleFa" to Schema.string(
                description = "Concise 2 to 6 word Persian title describing the expense item (e.g., ناهار و خوراک، کرایه اسنپ، قبض برق)."
            ),
            "matchedKeyword" to Schema.string(
                description = "The short word or phrase in the spoken transcript that indicated the category."
            ),
            "confidenceScorePercent" to Schema.integer(
                description = "Model parsing confidence percentage from 0 to 100."
            ),
            "aiReasoningFa" to Schema.string(
                description = "One concise Persian sentence explaining how the amount and category were identified."
            ),
            "isValidAmount" to Schema.boolean(
                description = "True only if a clear positive monetary amount greater than zero was found in the utterance."
            )
        )
    )

    // Lazy initialization ensures Firebase.ai is evaluated on first inference after App Check is wired in MainActivity.
    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = voiceExpenseResponseSchema
                temperature = 0.2f
            }
        )
    }

    override suspend fun parseSpokenExpense(transcript: String): ParsedVoiceExpenseResult {
        return parseSpokenExpenseWithContext(
            transcript = transcript,
            existingCategoryNamesFa = emptyList(),
            inputs = ConnectivityPrivacyEngine.defaultOnlineInputs()
        )
    }

    suspend fun parseSpokenExpenseWithContext(
        transcript: String,
        existingCategoryNamesFa: List<String> = emptyList(),
        inputs: OnlineServiceInputsState = ConnectivityPrivacyEngine.defaultOnlineInputs()
    ): ParsedVoiceExpenseResult {
        val cleanTranscript = transcript.trim()
        require(cleanTranscript.isNotBlank()) {
            "متن گفتار خالی است؛ لطفاً مبلغ و شرح هزینه را بیان کنید."
        }

        val prompt = buildVoiceExpensePrompt(
            transcript = cleanTranscript,
            existingCategoryNamesFa = existingCategoryNamesFa
        )

        try {
            val rawJson = when (inputs.aiProviderMode) {
                AiProviderMode.FIREBASE_AI_BUILTIN -> {
                    val response = withTimeout(45_000L) {
                        generativeModel.generateContent(prompt)
                    }
                    response.text?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("پاسخ خالی از مدل هوش مصنوعی دریافت شد.")
                }

                AiProviderMode.CUSTOM_GEMINI_API -> {
                    callCustomGeminiRestEndpoint(
                        prompt = buildExplicitJsonSchemaPrompt(prompt),
                        inputs = inputs
                    )
                }

                AiProviderMode.OPENAI_COMPATIBLE_ENDPOINT -> {
                    callOpenAiCompatibleEndpoint(
                        prompt = buildExplicitJsonSchemaPrompt(prompt),
                        inputs = inputs
                    )
                }
            }

            val engineLabel = when (inputs.aiProviderMode) {
                AiProviderMode.FIREBASE_AI_BUILTIN -> "هوش مصنوعی Gemini"
                AiProviderMode.CUSTOM_GEMINI_API -> "سرویس اختصاصی Gemini"
                AiProviderMode.OPENAI_COMPATIBLE_ENDPOINT -> "سرور اختصاصی هوش مصنوعی"
            }

            return parseStructuredAiJson(
                rawTranscript = cleanTranscript,
                jsonString = rawJson,
                aiEngineLabelFa = engineLabel
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice expense AI parsing timed out after 45s", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI voice expense parsing failed", e)
            throw e
        }
    }

    private fun buildVoiceExpensePrompt(
        transcript: String,
        existingCategoryNamesFa: List<String>
    ): String {
        val existingHint = if (existingCategoryNamesFa.isNotEmpty()) {
            "Active user budget categories this month: ${existingCategoryNamesFa.joinToString(", ")}"
        } else {
            "Use the standard budget category keys."
        }

        return """
            You are an expert bilingual (Persian and English) personal finance voice expense parser for an Iranian budgeting app (Tarazino).
            Parse the user's spoken expense utterance into exact structured JSON.

            Rules:
            1. Normalize all monetary amounts into Iranian Toman (integer):
               - "500k", "500 thousand", "۵۰۰ هزار", "پانصد هزار تومان" -> 500000
               - "1.2m", "1.2 million", "۱.۲ میلیون", "یک میلیون و دویست" -> 1200000
               - "2b", "۲ میلیارد" -> 2000000000
               - Explicit Rials ("۶ میلیون ریال", "500000 rial") -> divide by 10 to convert to Toman (e.g., 600000 Toman).
               - Colloquial Persian shorthand like "۵۰۰ تومن ناهار" or "250 toman taxi" where number is 1..999 with تومان/تومن/toman -> treat as thousand Toman (e.g., 500000, 250000).
               - If no amount is mentioned at all, set amountToman = 0 and isValidAmount = false.
            2. Map the expense to the single best categoryKey from:
               HOUSING (rent, mortgage, apartment, مسکن و اجاره),
               FOOD (food, groceries, restaurant, cafe, coffee, lunch, dinner, خوراک و سوپرمارکت),
               TRANSPORT (taxi, snapp, uber, fuel, gas, metro, car, حمل‌ونقل و سوخت),
               UTILITIES (electricity, water, gas bill, internet, mobile bill, قبوض و اینترنت),
               HEALTH (doctor, pharmacy, medicine, hospital, dental, سلامت و درمان),
               ENTERTAINMENT (cinema, movie, gym, game, travel, concert, تفریح و رستوران),
               EDUCATION (books, courses, tuition, university, آموزش و کتاب),
               SHOPPING (clothes, shoes, gift, mall, electronics, پوشاک و خرید),
               OTHER (anything else).
            3. Provide a concise, clean Persian title in expenseTitleFa (2 to 6 words) and a 1-sentence Persian explanation in aiReasoningFa.
            4. $existingHint

            Spoken utterance:
            "$transcript"
        """.trimIndent()
    }

    private fun buildExplicitJsonSchemaPrompt(basePrompt: String): String {
        return """
            $basePrompt

            Respond strictly with a single valid JSON object containing exactly these keys:
            {
              "amountToman": 500000,
              "categoryKey": "FOOD",
              "expenseTitleFa": "هزینه خوراک و رستوران",
              "matchedKeyword": "food",
              "confidenceScorePercent": 96,
              "aiReasoningFa": "مبلغ ۵۰۰ هزار تومان بر اساس واژه food در دسته خوراک ثبت شد.",
              "isValidAmount": true
            }
        """.trimIndent()
    }

    private suspend fun callCustomGeminiRestEndpoint(
        prompt: String,
        inputs: OnlineServiceInputsState
    ): String = withContext(Dispatchers.IO) {
        val validation = ConnectivityPrivacyEngine.validateAiInputs(inputs)
        if (!validation.isValid) {
            throw IllegalStateException(validation.errorFa ?: "تنظیمات کلید Gemini معتبر نیست.")
        }
        val baseUrl = inputs.customAiEndpointUrl.trim()
            .ifBlank { ConnectivityPrivacyEngine.DEFAULT_GEMINI_BASE_URL }
            .trimEnd('/')
        val model = inputs.customAiModelName.trim()
            .ifBlank { AiProviderMode.CUSTOM_GEMINI_API.defaultModelName }
        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val endpoint = "$baseUrl/v1beta/models/$encodedModel:generateContent"

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.2)
                }
            )
        }.toString()

        withTimeout(45_000L) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 40_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", inputs.customAiApiKey.trim())
            }
            try {
                connection.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val payload = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("سرویس اختصاصی Gemini با کد خطای $code پاسخ داد.")
                }
                val root = JSONObject(payload)
                root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("پاسخ متنی معتبری از سرویس Gemini دریافت نشد.")
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun callOpenAiCompatibleEndpoint(
        prompt: String,
        inputs: OnlineServiceInputsState
    ): String = withContext(Dispatchers.IO) {
        val validation = ConnectivityPrivacyEngine.validateAiInputs(inputs)
        if (!validation.isValid) {
            throw IllegalStateException(validation.errorFa ?: "تنظیمات سرور هوش مصنوعی معتبر نیست.")
        }
        val endpoint = inputs.customAiEndpointUrl.trim()
        val model = inputs.customAiModelName.trim()
        val bodyJson = JSONObject().apply {
            put("model", model)
            put("temperature", 0.2)
            put("response_format", JSONObject().put("type", "json_object"))
            put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject().apply {
                            put("role", "system")
                            put("content", "You are a bilingual Persian/English expense parser. Respond strictly with valid JSON.")
                        }
                    )
                    .put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        }
                    )
            )
        }.toString()

        withTimeout(45_000L) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 40_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${inputs.customAiApiKey.trim()}")
            }
            try {
                connection.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val payload = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("سرور هوش مصنوعی با کد خطای $code پاسخ داد.")
                }
                val root = JSONObject(payload)
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("پاسخ معتبری از سرور هوش مصنوعی دریافت نشد.")
            } finally {
                connection.disconnect()
            }
        }
    }

    companion object {
        /**
         * Parses raw JSON returned by Firebase AI Logic (`responseMimeType = "application/json"` + `responseSchema`)
         * directly into a validated [ParsedVoiceExpenseResult].
         */
        fun parseStructuredAiJson(
            rawTranscript: String,
            jsonString: String,
            aiEngineLabelFa: String = "هوش مصنوعی Gemini"
        ): ParsedVoiceExpenseResult {
            val json = JSONObject(jsonString.trim())
            val amountToman = json.optLong("amountToman", 0L).coerceAtLeast(0L)
            val rawCategoryKey = json.optString("categoryKey", BudgetCategoryIconKey.OTHER.name)
                .trim()
                .uppercase(Locale.ROOT)
            val categoryIconKey = runCatching {
                BudgetCategoryIconKey.valueOf(rawCategoryKey)
            }.getOrDefault(BudgetCategoryIconKey.OTHER)

            val expenseTitleFa = json.optString("expenseTitleFa", "").trim()
                .ifBlank { categoryIconKey.defaultNameFa }
            val matchedKeyword = json.optString("matchedKeyword", "").trim()
            val confidence = json.optInt("confidenceScorePercent", if (amountToman > 0L) 94 else 0)
                .coerceIn(0, 100)
            val reasoningFa = json.optString("aiReasoningFa", "").trim()
            val isValidFlag = json.optBoolean("isValidAmount", amountToman > 0L)
            val isValidAmount = isValidFlag && amountToman > 0L

            return ParsedVoiceExpenseResult(
                rawTranscript = rawTranscript.trim(),
                amountToman = amountToman,
                categoryIconKey = categoryIconKey,
                categoryNameFa = categoryIconKey.defaultNameFa,
                expenseTitleFa = expenseTitleFa,
                matchedKeyword = matchedKeyword,
                isValidAmount = isValidAmount,
                isPlaceholderAiResponse = false,
                firebaseRequiredNoticeFa = "",
                aiEngineLabelFa = aiEngineLabelFa,
                aiReasoningFa = reasoningFa,
                confidenceScorePercent = confidence
            )
        }
    }
}
