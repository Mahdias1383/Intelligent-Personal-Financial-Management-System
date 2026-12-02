package com.example.domain

import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Structured result produced by the AI Voice Expense parser from a spoken microphone transcript
 * (e.g., "Spent 500k on food" or "۵۰۰ هزار تومان برای خوراک خرج کردم").
 */
data class ParsedVoiceExpenseResult(
    val rawTranscript: String,
    val amountToman: Long,
    val categoryIconKey: BudgetCategoryIconKey,
    val categoryNameFa: String,
    val expenseTitleFa: String,
    val matchedKeyword: String,
    val isValidAmount: Boolean,
    val isPlaceholderAiResponse: Boolean,
    val firebaseRequiredNoticeFa: String,
    val aiEngineLabelFa: String = if (isPlaceholderAiResponse) "پردازشگر نمونه محلی" else "هوش مصنوعی Gemini",
    val aiReasoningFa: String = "",
    val confidenceScorePercent: Int = if (isValidAmount) 92 else 0
)

/**
 * Sealed UI state representing the lifecycle of microphone voice expense AI parsing and persistence.
 */
sealed interface VoiceExpenseUiState {
    data object Idle : VoiceExpenseUiState
    data class Parsing(val transcript: String) : VoiceExpenseUiState
    data class Saved(val record: VoiceExpenseAutoSavedRecord) : VoiceExpenseUiState
    data class Error(val messageFa: String, val lastTranscript: String) : VoiceExpenseUiState
}

/**
 * Confirmation record returned after a voice-parsed expense is persisted automatically
 * into the local Room database (`budget_categories` + transaction ledger).
 */
data class VoiceExpenseAutoSavedRecord(
    val parsed: ParsedVoiceExpenseResult,
    val updatedCategory: BudgetCategoryEntity,
    val wasNewCategoryCreated: Boolean,
    val previousSpentToman: Long
)

/**
 * Clean abstraction for parsing spoken expense transcripts into structured amount + budget category.
 * Implemented by [com.example.ai.FirebaseAiVoiceExpenseService] via Firebase AI Logic (`Firebase.ai`).
 */
interface VoiceExpenseAiRepository {
    suspend fun parseSpokenExpense(transcript: String): ParsedVoiceExpenseResult
}

/**
 * Placeholder repository implementation used when the user declines Firebase setup.
 * Routes spoken transcripts through [VoiceExpenseAiParserEngine] and attaches a clear notice
 * stating that cloud Gemini AI features require Firebase.
 */
class PlaceholderVoiceExpenseAiRepository : VoiceExpenseAiRepository {
    override suspend fun parseSpokenExpense(transcript: String): ParsedVoiceExpenseResult {
        return VoiceExpenseAiParserEngine.parseSpokenTranscript(
            transcript = transcript,
            isPlaceholderAiResponse = true
        )
    }
}

data class VoiceSamplePhrasePreset(
    val id: String,
    val labelFa: String,
    val transcript: String
)

/**
 * Bilingual (Persian & English) AI-style natural-language parser for spoken expense commands.
 */
object VoiceExpenseAiParserEngine {

    const val FIREBASE_REQUIRED_NOTICE_FA =
        "نکته: قابلیت هوش مصنوعی ابری Gemini نیازمند فعال‌سازی Firebase است؛ این نتیجه توسط پردازشگر نمونه محلی استخراج شد."

    val samplePhrases: List<VoiceSamplePhrasePreset> = listOf(
        VoiceSamplePhrasePreset(
            id = "en_food_500k",
            labelFa = "نمونه انگلیسی (500k Food)",
            transcript = "Spent 500k on food"
        ),
        VoiceSamplePhrasePreset(
            id = "fa_food_500k",
            labelFa = "۵۰۰ هزار خوراک",
            transcript = "۵۰۰ هزار تومان برای خوراک و رستوران خرج کردم"
        ),
        VoiceSamplePhrasePreset(
            id = "fa_transport_250k",
            labelFa = "۲۵۰ هزار اسنپ",
            transcript = "۲۵۰ هزار تومن کرایه اسنپ و تاکسی"
        ),
        VoiceSamplePhrasePreset(
            id = "fa_utilities_800k",
            labelFa = "۸۰۰ هزار قبوض",
            transcript = "۸۰۰ هزار تومان قبض برق و اینترنت"
        ),
        VoiceSamplePhrasePreset(
            id = "en_shopping_1_2m",
            labelFa = "1.2m Shopping",
            transcript = "Spent 1.2m on shopping and clothes"
        ),
        VoiceSamplePhrasePreset(
            id = "fa_health_650k",
            labelFa = "۶۵۰ هزار داروخانه",
            transcript = "۶۵۰ هزار تومان داروخانه و ویزیت پزشک"
        )
    )

    private data class CategoryKeywordRule(
        val iconKey: BudgetCategoryIconKey,
        val keywords: List<String>
    )

    private val categoryRules: List<CategoryKeywordRule> = listOf(
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.FOOD,
            keywords = listOf(
                "food", "grocery", "groceries", "supermarket", "restaurant", "lunch",
                "dinner", "breakfast", "coffee", "cafe", "snack", "meal", "pizza", "burger",
                "خوراک", "غذا", "سوپرمارکت", "رستوران", "کافه", "قهوه", "شام", "ناهار",
                "صبحانه", "نان", "نانوایی", "میوه", "پروتئین", "لبنیات", "آشپزخانه"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.HOUSING,
            keywords = listOf(
                "housing", "rent", "mortgage", "apartment", "home", "house", "landlord",
                "مسکن", "اجاره", "خانه", "منزل", "آپارتمان", "شارژ ساختمان", "رهن", "تعمیرات خانه"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.TRANSPORT,
            keywords = listOf(
                "transport", "transportation", "taxi", "uber", "snapp", "tapsi", "bus",
                "metro", "subway", "train", "fuel", "gas", "petrol", "parking", "car",
                "حمل و نقل", "حمل‌ونقل", "حمل", "تاکسی", "اسنپ", "تپسی", "آژانس", "بنزین",
                "سوخت", "مترو", "اتوبوس", "پارکینگ", "تعویض روغن", "خودرو", "ماشین"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.UTILITIES,
            keywords = listOf(
                "utilities", "utility", "bill", "bills", "electricity", "electric", "water",
                "internet", "wifi", "phone", "mobile", "cellular",
                "قبوض", "قبض", "برق", "آب", "گاز", "اینترنت", "موبایل", "تلفن", "بسته اینترنت", "شارژ سیم"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.HEALTH,
            keywords = listOf(
                "health", "healthcare", "medical", "doctor", "hospital", "clinic",
                "pharmacy", "medicine", "drug", "dental", "dentist", "therapy",
                "سلامت", "درمان", "پزشک", "دکتر", "دارو", "داروخانه", "بیمارستان",
                "درمانگاه", "دندانپزشک", "آزمایش", "ویزیت"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.ENTERTAINMENT,
            keywords = listOf(
                "entertainment", "movie", "cinema", "theater", "game", "gaming", "sport",
                "gym", "concert", "trip", "travel", "vacation", "fun",
                "تفریح", "سرگرمی", "سینما", "تئاتر", "ورزش", "باشگاه", "استخر", "بازی",
                "کنسرت", "سفر", "مسافرت", "گردش"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.EDUCATION,
            keywords = listOf(
                "education", "school", "university", "college", "tuition", "course",
                "class", "book", "books", "study", "training",
                "آموزش", "تحصیل", "کتاب", "کلاس", "دوره", "دانشگاه", "مدرسه", "شهریه", "زبان"
            )
        ),
        CategoryKeywordRule(
            iconKey = BudgetCategoryIconKey.SHOPPING,
            keywords = listOf(
                "shopping", "shop", "clothes", "clothing", "shirt", "shoes", "dress",
                "jacket", "gift", "mall", "cosmetics", "electronics",
                "خرید", "پوشاک", "لباس", "کفش", "مانتو", "شلوار", "کیف", "هدیه", "کادو", "لوازم"
            )
        )
    )

    private val persianSpokenWordNumbers: List<Pair<String, Double>> = listOf(
        "یک و نیم" to 1.5,
        "دو و نیم" to 2.5,
        "سه و نیم" to 3.5,
        "نیم" to 0.5,
        "نهصد" to 900.0,
        "هشتصد" to 800.0,
        "هفتصد" to 700.0,
        "ششصد" to 600.0,
        "پانصد" to 500.0,
        "پونصد" to 500.0,
        "چهارصد" to 400.0,
        "سیصد" to 300.0,
        "دویست و پنجاه" to 250.0,
        "دویست" to 200.0,
        "صد و پنجاه" to 150.0,
        "یکصد" to 100.0,
        "صد" to 100.0,
        "نود" to 90.0,
        "هشتاد" to 80.0,
        "هفتاد" to 70.0,
        "شصت" to 60.0,
        "پنجاه" to 50.0,
        "چهل" to 40.0,
        "سی" to 30.0,
        "بیست" to 20.0,
        "ده" to 10.0,
        "نه" to 9.0,
        "هشت" to 8.0,
        "هفت" to 7.0,
        "شش" to 6.0,
        "پنج" to 5.0,
        "چهار" to 4.0,
        "سه" to 3.0,
        "دو" to 2.0,
        "یک" to 1.0
    )

    private fun normalizeToAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseSpokenTranscript(
        transcript: String,
        isPlaceholderAiResponse: Boolean = true
    ): ParsedVoiceExpenseResult {
        val cleaned = normalizeToAsciiDigits(transcript)
            .replace('٫', '.')
            .replace('،', ',')
            .trim()
        val lower = cleaned.lowercase(Locale.ROOT)

        val amountToman = extractAmountToman(lower)
        val (matchedIconKey, matchedKeyword) = detectCategory(lower)
        val summaryTitleFa = buildSummaryTitleFa(
            rawTranscript = transcript.trim(),
            iconKey = matchedIconKey,
            matchedKeyword = matchedKeyword
        )

        return ParsedVoiceExpenseResult(
            rawTranscript = transcript.trim(),
            amountToman = amountToman,
            categoryIconKey = matchedIconKey,
            categoryNameFa = matchedIconKey.defaultNameFa,
            expenseTitleFa = summaryTitleFa,
            matchedKeyword = matchedKeyword,
            isValidAmount = amountToman > 0L,
            isPlaceholderAiResponse = isPlaceholderAiResponse,
            firebaseRequiredNoticeFa = if (isPlaceholderAiResponse) FIREBASE_REQUIRED_NOTICE_FA else ""
        )
    }

    /**
     * Extracts a Toman amount from bilingual English/Persian natural language.
     * Supports:
     * - "500k", "500 k", "500 thousand", "500 هزار" -> 500,000
     * - "1.5m", "1.5 million", "1.5 میلیون" -> 1,500,000
     * - "2b", "2 میلیارد" -> 2,000,000,000
     * - Explicit "rial" / "ریال" -> divides by 10 to convert to Toman
     * - Spoken Persian number words ("پانصد هزار تومان" -> 500,000)
     */
    fun extractAmountToman(normalizedLowerText: String): Long {
        if (normalizedLowerText.isBlank()) return 0L

        val isExplicitRial = Regex("""(\brial\b|\brials\b|ریال)""").containsMatchIn(normalizedLowerText) &&
            !normalizedLowerText.contains("تومان") &&
            !normalizedLowerText.contains("تومن") &&
            !normalizedLowerText.contains("toman")

        // 1. Check numeric token with optional multiplier suffix
        val numberWithUnitRegex = Regex(
            pattern = """(\d+(?:,\d{3})+|\d+(?:\.\d+)?)\s*(k\b|thousand\b|هزار|m\b|mil\b|million\b|میلیون|ملیون|b\b|billion\b|میلیارد)?""",
            option = RegexOption.IGNORE_CASE
        )

        val matches = numberWithUnitRegex.findAll(normalizedLowerText).toList()
        if (matches.isNotEmpty()) {
            // Choose the most meaningful financial number match (prefer one with unit suffix or largest value)
            var bestValue = 0L
            for (match in matches) {
                val rawNumStr = match.groupValues[1].replace(",", "")
                val baseNumber = rawNumStr.toDoubleOrNull() ?: continue
                val unitToken = match.groupValues[2].lowercase(Locale.ROOT).trim()

                val multiplier = when {
                    unitToken in setOf("b", "billion", "میلیارد") -> 1_000_000_000.0
                    unitToken in setOf("m", "mil", "million", "میلیون", "ملیون") -> 1_000_000.0
                    unitToken in setOf("k", "thousand", "هزار") -> 1_000.0
                    else -> {
                        // Also check if the text immediately after has a multiplier word separated by extra word
                        val tailAfter = normalizedLowerText.substring(match.range.last + 1).trimStart()
                        when {
                            tailAfter.startsWith("میلیارد") || tailAfter.startsWith("billion") -> 1_000_000_000.0
                            tailAfter.startsWith("میلیون") || tailAfter.startsWith("ملیون") || tailAfter.startsWith("million") -> 1_000_000.0
                            tailAfter.startsWith("هزار") || tailAfter.startsWith("thousand") -> 1_000.0
                            // If a bare small integer like "500" is spoken in Persian/Iranian context without suffix,
                            // e.g. "500 تومن خوراک", in colloquial speech < 1000 often means thousand Toman,
                            // whereas >= 1000 is already full Toman.
                            baseNumber in 1.0..999.0 && (
                                normalizedLowerText.contains("تومن") ||
                                    normalizedLowerText.contains("تومان") ||
                                    normalizedLowerText.contains("toman")
                                ) -> 1_000.0
                            else -> 1.0
                        }
                    }
                }

                val computed = (baseNumber * multiplier).roundToLong()
                if (computed > bestValue) {
                    bestValue = computed
                }
            }

            if (bestValue > 0L) {
                return if (isExplicitRial) (bestValue / 10L).coerceAtLeast(1L) else bestValue
            }
        }

        // 2. Fallback: Check Persian spoken number words (e.g., "پانصد هزار تومان" or "یک و نیم میلیون")
        for ((word, numValue) in persianSpokenWordNumbers) {
            if (containsWholePersianKeyword(normalizedLowerText, word)) {
                val multiplier = when {
                    normalizedLowerText.contains("میلیارد") -> 1_000_000_000.0
                    normalizedLowerText.contains("میلیون") || normalizedLowerText.contains("ملیون") -> 1_000_000.0
                    normalizedLowerText.contains("هزار") -> 1_000.0
                    numValue < 1000.0 -> 1_000.0
                    else -> 1.0
                }
                val raw = (numValue * multiplier).roundToLong()
                return if (isExplicitRial) (raw / 10L).coerceAtLeast(1L) else raw
            }
        }

        return 0L
    }

    private fun detectCategory(normalizedLowerText: String): Pair<BudgetCategoryIconKey, String> {
        if (normalizedLowerText.isBlank()) {
            return BudgetCategoryIconKey.OTHER to ""
        }

        // Flatten and sort by keyword length descending so specific compounds like "داروخانه"
        // are always evaluated before shorter roots like "خانه" or "نان".
        val allCandidates = categoryRules
            .flatMap { rule -> rule.keywords.map { kw -> rule.iconKey to kw } }
            .sortedByDescending { (_, kw) -> kw.length }

        for ((iconKey, kw) in allCandidates) {
            val isAsciiWord = kw.all { it.code < 128 }
            val matched = if (isAsciiWord) {
                Regex("""\b${Regex.escape(kw)}(s|es|ing)?\b""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(normalizedLowerText)
            } else {
                containsWholePersianKeyword(normalizedLowerText, kw)
            }
            if (matched) {
                return iconKey to kw
            }
        }
        return BudgetCategoryIconKey.OTHER to ""
    }

    private fun containsWholePersianKeyword(text: String, keyword: String): Boolean {
        var startIndex = text.indexOf(keyword)
        while (startIndex >= 0) {
            val endIndex = startIndex + keyword.length
            val prevOk = startIndex == 0 || !text[startIndex - 1].isLetter()
            val nextOk = endIndex >= text.length || !text[endIndex].isLetter()
            if (prevOk && nextOk) {
                return true
            }
            startIndex = text.indexOf(keyword, startIndex + 1)
        }
        return false
    }

    private fun buildSummaryTitleFa(
        rawTranscript: String,
        iconKey: BudgetCategoryIconKey,
        matchedKeyword: String
    ): String {
        if (rawTranscript.isBlank()) return "ثبت هزینه صوتی (${iconKey.defaultNameFa})"
        val compact = rawTranscript.replace(Regex("""\s+"""), " ").trim()
        return if (compact.length <= 42) {
            compact
        } else {
            val kwSuffix = if (matchedKeyword.isNotBlank()) " ($matchedKeyword)" else ""
            "ثبت صوتی ${iconKey.defaultNameFa}$kwSuffix"
        }
    }
}
