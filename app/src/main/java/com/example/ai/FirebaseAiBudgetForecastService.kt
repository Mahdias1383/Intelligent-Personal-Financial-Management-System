package com.example.ai

import com.example.core.CurrencyUnit
import com.example.domain.AiProviderMode
import com.example.domain.AiRemainingMonthBudgetForecastEngine
import com.example.domain.AiRemainingMonthBudgetForecastReport
import com.example.domain.ConnectivityPrivacyEngine
import com.example.domain.GeminiRemainingMonthForecastInsight
import com.example.domain.OnlineServiceInputsState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * AI-driven budget forecasting service powered by Firebase AI Logic (`Firebase.ai` with Gemini)
 * that analyzes historical spending patterns and remaining-month velocity to predict whether
 * the user will stay within their monthly budget for the remaining days of the current month.
 */
class FirebaseAiBudgetForecastService {

    private val forecastResponseSchema = Schema.obj(
        properties = mapOf(
            "willStayWithinBudget" to Schema.boolean(
                description = "True if the user is predicted to stay within their monthly budget for the remaining days of the current month"
            ),
            "verdictHeadlineFa" to Schema.string(
                description = "Concise 6 to 12 word Persian verdict headline predicting remaining-month budget adherence"
            ),
            "historicalPatternAnalysisFa" to Schema.string(
                description = "1 to 2 Persian sentences comparing current month daily burn velocity against historical spending patterns"
            ),
            "remainingDaysForecastFa" to Schema.string(
                description = "2 Persian sentences forecasting the exact cashflow trajectory for the remaining days of the current month"
            ),
            "recommendedDailyCapToman" to Schema.long(
                description = "Recommended safe daily spending ceiling in Toman for the remaining days of the current month"
            ),
            "topRiskCategoryFa" to Schema.string(
                description = "Persian name of the spending category posing the highest overspend risk this month"
            ),
            "actionableAdjustmentStepsFa" to Schema.array(
                items = Schema.string(
                    description = "Concrete Persian action step to stay within budget for the rest of the month"
                ),
                description = "List of 2 to 3 concrete Persian action steps for the remaining days of the month"
            ),
            "confidenceBadgeFa" to Schema.string(
                description = "Short 2 to 4 word Persian confidence badge such as اطمینان بالا • الگوی پایدار"
            )
        )
    )

    // Lazy initialization ensures Firebase.ai is evaluated on first inference after App Check initialization.
    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = forecastResponseSchema
                temperature = 0.45f
            }
        )
    }

    suspend fun generateRemainingMonthForecast(
        report: AiRemainingMonthBudgetForecastReport,
        currencyUnit: CurrencyUnit,
        inputs: OnlineServiceInputsState = ConnectivityPrivacyEngine.defaultOnlineInputs()
    ): GeminiRemainingMonthForecastInsight {
        val basePrompt = AiRemainingMonthBudgetForecastEngine.buildGeminiPrompt(
            report = report,
            currencyUnit = currencyUnit
        )

        val rawJson = when (inputs.aiProviderMode) {
            AiProviderMode.FIREBASE_AI_BUILTIN -> {
                val response = withTimeout(60_000L) {
                    generativeModel.generateContent(basePrompt)
                }
                response.text?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("پاسخ خالی از مدل پیش‌بینی هوش مصنوعی دریافت شد.")
            }

            AiProviderMode.CUSTOM_GEMINI_API -> {
                callCustomGeminiRestEndpoint(
                    prompt = buildExplicitJsonSchemaPrompt(basePrompt),
                    inputs = inputs
                )
            }

            AiProviderMode.OPENAI_COMPATIBLE_ENDPOINT -> {
                callOpenAiCompatibleEndpoint(
                    prompt = buildExplicitJsonSchemaPrompt(basePrompt),
                    inputs = inputs
                )
            }
        }

        return parseForecastJson(rawJson = rawJson, report = report)
    }

    private fun buildExplicitJsonSchemaPrompt(basePrompt: String): String {
        return """
            $basePrompt

            پاسخ را فقط و فقط به صورت یک شیء JSON معتبر (بدون Markdown یا توضیح اضافه) با دقیقاً این کلیدها برگردان:
            {
              "willStayWithinBudget": true,
              "verdictHeadlineFa": "تیتر کوتاه ۶ تا ۱۲ کلمه‌ای پیش‌بینی وضعیت بودجه تا پایان ماه",
              "historicalPatternAnalysisFa": "تحلیل مقایسه سرعت خرج فعلی با الگوی تاریخی در ۱ تا ۲ جمله فارسی",
              "remainingDaysForecastFa": "پیش‌بینی دقیق مسیر مخارج در روزهای باقیمانده ماه در ۲ جمله فارسی",
              "recommendedDailyCapToman": 500000,
              "topRiskCategoryFa": "نام پرریسک‌ترین دسته هزینه به فارسی",
              "actionableAdjustmentStepsFa": [
                "اقدام عملی اول برای روزهای باقیمانده ماه",
                "اقدام عملی دوم برای کنترل سقف بودجه"
              ],
              "confidenceBadgeFa": "برچسب کوتاه اطمینان مدل به فارسی"
            }
        """.trimIndent()
    }

    private suspend fun callCustomGeminiRestEndpoint(
        prompt: String,
        inputs: OnlineServiceInputsState
    ): String = withContext(Dispatchers.IO) {
        val validation = ConnectivityPrivacyEngine.validateAiInputs(inputs)
        if (!validation.isValid) {
            throw IllegalStateException(validation.errorFa ?: "ورودی‌های کلید Gemini معتبر نیست.")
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
                    put("temperature", 0.45)
                }
            )
        }.toString()

        withTimeout(60_000L) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", inputs.customAiApiKey.trim())
            }
            try {
                connection.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val responseStream = if (code in 200..299) connection.inputStream else connection.errorStream
                val payload = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException(
                        "سرویس اختصاصی Gemini با کد خطای $code پاسخ داد. کلید API و نام مدل را بررسی کنید."
                    )
                }
                val root = JSONObject(payload)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) {
                    throw IllegalStateException("پاسخ متنی معتبری از سرویس Gemini دریافت نشد.")
                }
                text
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
            throw IllegalStateException(validation.errorFa ?: "ورودی‌های سرور هوش مصنوعی معتبر نیست.")
        }
        val endpoint = inputs.customAiEndpointUrl.trim()
        val model = inputs.customAiModelName.trim()
        val bodyJson = JSONObject().apply {
            put("model", model)
            put("temperature", 0.45)
            put("response_format", JSONObject().put("type", "json_object"))
            put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject().apply {
                            put("role", "system")
                            put("content", "You are a Persian financial forecasting AI. Respond strictly with valid JSON matching the requested schema.")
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

        withTimeout(60_000L) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${inputs.customAiApiKey.trim()}")
            }
            try {
                connection.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val responseStream = if (code in 200..299) connection.inputStream else connection.errorStream
                val payload = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException(
                        "سرور هوش مصنوعی با کد خطای $code پاسخ داد. آدرس سرور، کلید دسترسی و نام مدل را بررسی کنید."
                    )
                }
                val root = JSONObject(payload)
                val text = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) {
                    throw IllegalStateException("پاسخ معتبری از سرور اختصاصی هوش مصنوعی دریافت نشد.")
                }
                text
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun parseForecastJson(
        rawJson: String,
        report: AiRemainingMonthBudgetForecastReport
    ): GeminiRemainingMonthForecastInsight {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        val slice = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            cleaned.substring(jsonStart, jsonEnd + 1)
        } else {
            cleaned
        }

        val json = JSONObject(slice)
        val willStay = if (json.has("willStayWithinBudget")) {
            json.optBoolean("willStayWithinBudget", report.willStayWithinBudget)
        } else {
            report.willStayWithinBudget
        }
        val headline = json.optString("verdictHeadlineFa", "").trim()
            .ifBlank { report.summaryHeadlineFa }
        val histAnalysis = json.optString("historicalPatternAnalysisFa", "").trim()
            .ifBlank { report.historicalComparisonInsightFa }
        val remForecast = json.optString("remainingDaysForecastFa", "").trim()
            .ifBlank { report.summaryHeadlineFa }
        val recommendedCap = json.optLong("recommendedDailyCapToman", report.safeDailyAllowanceRemainingDaysToman)
            .coerceAtLeast(0L)
        val topRiskCat = json.optString("topRiskCategoryFa", "").trim()
            .ifBlank {
                report.categoryVelocityDrivers.firstOrNull()?.categoryNameFa ?: "مخارج متغیر روزانه"
            }
        val confidenceBadge = json.optString("confidenceBadgeFa", "").trim()
            .ifBlank { "تحلیل هوش مصنوعی Gemini" }

        val stepsArray = json.optJSONArray("actionableAdjustmentStepsFa")
        val steps = mutableListOf<String>()
        if (stepsArray != null) {
            for (i in 0 until stepsArray.length()) {
                val step = stepsArray.optString(i, "").trim()
                if (step.isNotBlank()) steps.add(step)
            }
        }
        if (steps.isEmpty()) {
            steps.addAll(report.actionableRecommendationsFa)
        }

        return GeminiRemainingMonthForecastInsight(
            willStayWithinBudget = willStay,
            verdictHeadlineFa = headline,
            historicalPatternAnalysisFa = histAnalysis,
            remainingDaysForecastFa = remForecast,
            recommendedDailyCapToman = recommendedCap,
            topRiskCategoryFa = topRiskCat,
            actionableAdjustmentStepsFa = steps.take(3),
            confidenceBadgeFa = confidenceBadge,
            generatedDateJalali = report.todayJalali
        )
    }
}
