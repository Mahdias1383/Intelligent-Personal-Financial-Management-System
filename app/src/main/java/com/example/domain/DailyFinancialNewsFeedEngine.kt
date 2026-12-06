package com.example.domain

import java.util.Locale

/**
 * User-selectable focus topics for the Google Search-grounded Daily Financial News & Tips feed.
 */
enum class DailyFinancialNewsTopic(
    val labelFa: String,
    val searchPromptFocusEn: String,
    val searchPromptFocusFa: String
) {
    ALL(
        labelFa = "همه اخبار و نکات",
        searchPromptFocusEn = "today's top personal finance news, inflation & interest rate trends, smart saving tips, and household budgeting context",
        searchPromptFocusFa = "مهم‌ترین اخبار اقتصادی و مالی روز، روند تورم و نرخ بهره، و نکات کاربردی مدیریت مالی شخصی"
    ),
    INFLATION_MARKET(
        labelFa = "اقتصاد و تورم",
        searchPromptFocusEn = "latest inflation news, central bank interest rates, currency & gold/market trends impacting everyday household purchasing power",
        searchPromptFocusFa = "تازه‌ترین اخبار تورم، نرخ سود، بازار ارز و طلا و اثر آن‌ها بر قدرت خرید خانوار"
    ),
    SAVINGS_BUDGET(
        labelFa = "پس‌انداز و بودجه",
        searchPromptFocusEn = "current personal savings strategies, emergency fund tips, and practical monthly household budgeting techniques",
        searchPromptFocusFa = "راهکارهای به‌روز پس‌انداز ماهانه، صندوق اضطراری و تکنیک‌های عملی کنترل بودجه خانوار"
    ),
    DEBT_CREDIT(
        labelFa = "بدهی و وام",
        searchPromptFocusEn = "latest loan interest rate news, credit card debt payoff tips, and smart installment management practices",
        searchPromptFocusFa = "اخبار نرخ سود وام‌ها، مدیریت اقساط بانکی و ترفندهای کاهش هزینه بدهی"
    ),
    PERSONAL_TIPS(
        labelFa = "نکات روزمره",
        searchPromptFocusEn = "actionable daily personal finance habits, spending psychology tips, and money-saving ideas for this week",
        searchPromptFocusFa = "عادت‌های هوشمندانه مالی روزمره، روان‌شناسی خرج کردن و ایده‌های کاربردی صرفه‌جویی"
    )
}

/**
 * Distinguishes live news briefs from practical personal finance tips inside the card feed.
 */
enum class FinancialNewsItemType(val labelFa: String) {
    NEWS("خبر روز"),
    TIP("نکته مالی")
}

/**
 * A single grounded financial news or personal finance tip card displayed on the Dashboard.
 */
data class DailyFinancialNewsItem(
    val id: String,
    val titleFa: String,
    val summaryFa: String,
    val personalFinanceTakeawayFa: String,
    val categoryTagFa: String,
    val itemType: FinancialNewsItemType,
    val sourceName: String = "",
    val sourceUrl: String? = null
)

/**
 * Verified web source returned by Gemini Grounding with Google Search (`groundingChunks`).
 */
data class GroundedSearchSource(
    val title: String,
    val domain: String,
    val url: String
)

/**
 * Complete Google Search-grounded daily financial news & tips feed payload.
 */
data class DailyFinancialNewsFeed(
    val topic: DailyFinancialNewsTopic,
    val fetchedDateJalali: String,
    val fetchedTimeDisplay: String,
    val items: List<DailyFinancialNewsItem>,
    val sources: List<GroundedSearchSource>,
    val searchQueries: List<String>,
    val modelUsed: String,
    val fromDailyCache: Boolean = false
)

/**
 * Privacy-safe, non-PII financial context flags so the daily news & tips feed stays relevant
 * to the user's current personal finance focus without transmitting sensitive amounts or names.
 */
data class DailyFinancialNewsUserContext(
    val hasActiveDebts: Boolean = false,
    val hasSavingsGoal: Boolean = false,
    val hasMonthlyBudget: Boolean = false,
    val currencyLabelFa: String = "تومان"
)

/**
 * Pure-JVM prompt builder, resilient response parser, URL sanitizer, and JSON cache codec
 * for the Google Search-grounded Daily Financial News & Tips module.
 */
object DailyFinancialNewsFeedEngine {

    private const val MAX_FEED_ITEMS = 5
    private const val MAX_SOURCES = 8

    fun buildGoogleSearchPrompt(
        topic: DailyFinancialNewsTopic,
        todayJalali: String,
        userContext: DailyFinancialNewsUserContext
    ): String {
        val contextHints = buildList {
            if (userContext.hasActiveDebts) add("debt and installment management")
            if (userContext.hasSavingsGoal) add("reaching monthly savings goals")
            if (userContext.hasMonthlyBudget) add("staying within a monthly household budget")
            if (isEmpty()) add("everyday personal finance and budgeting")
        }.joinToString(", ")

        return """
            Use Google Search to retrieve real, up-to-date daily financial news and practical personal finance tips relevant for today (Persian date: $todayJalali).
            Topic focus: ${topic.searchPromptFocusEn} (${topic.searchPromptFocusFa}).
            User personal finance context (general): $contextHints.

            Create a concise feed of 4 distinct, high-value items in fluent, natural Persian (فارسی) mixing current financial/economic news with actionable personal finance tips grounded in today's search results.

            Return ONLY a valid JSON object (no markdown fences, no extra commentary) matching this exact structure:
            {
              "items": [
                {
                  "titleFa": "تیتر کوتاه و شفاف فارسی (۵ تا ۱۲ کلمه)",
                  "summaryFa": "خلاصه دقیق و ساده در ۱ تا ۲ جمله فارسی بر اساس نتایج جستجوی امروز",
                  "personalFinanceTakeawayFa": "یک جمله عملی درباره اینکه این خبر یا نکته چه اثری بر بودجه، پس‌انداز یا بدهی شخصی کاربر دارد",
                  "categoryTagFa": "برچسب کوتاه ۲ تا ۳ کلمه‌ای مثل تورم و بازار یا مدیریت پس‌انداز",
                  "itemType": "NEWS یا TIP",
                  "sourceName": "نام کوتاه منبع خبری یا وب‌سایت در صورت وجود"
                }
              ]
            }
        """.trimIndent()
    }

    /**
     * Parses Gemini's Google Search-grounded response into structured [DailyFinancialNewsItem] cards
     * and attaches verified [GroundedSearchSource] citations.
     */
    fun parseGroundedResponse(
        rawText: String,
        topic: DailyFinancialNewsTopic,
        todayJalali: String,
        fetchedTimeDisplay: String,
        groundingSources: List<GroundedSearchSource>,
        searchQueries: List<String>,
        modelUsed: String
    ): DailyFinancialNewsFeed {
        val cleanSources = groundingSources
            .mapNotNull { src ->
                val safeUrl = sanitizeHttpUrl(src.url) ?: return@mapNotNull null
                val cleanDomain = src.domain.trim().ifBlank { extractHost(safeUrl) }
                val cleanTitle = src.title.trim().ifBlank { cleanDomain.ifBlank { "منبع وب" } }
                GroundedSearchSource(title = cleanTitle, domain = cleanDomain, url = safeUrl)
            }
            .distinctBy { it.url }
            .take(MAX_SOURCES)

        val cleanQueries = searchQueries
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)

        val parsedFromJson = parseItemsFromJsonPayload(rawText)
        val rawItems = if (parsedFromJson.isNotEmpty()) {
            parsedFromJson
        } else {
            parseItemsFromProseFallback(rawText, topic)
        }

        val enrichedItems = rawItems
            .take(MAX_FEED_ITEMS)
            .mapIndexed { idx, item ->
                val matchedSource = findMatchingSource(item.sourceName, cleanSources, idx)
                val resolvedUrl = sanitizeHttpUrl(item.sourceUrl) ?: matchedSource?.url
                val resolvedSourceName = item.sourceName.ifBlank {
                    matchedSource?.domain?.ifBlank { matchedSource.title } ?: ""
                }
                item.copy(
                    id = "news_${todayJalali}_${topic.name.lowercase(Locale.US)}_$idx",
                    sourceName = resolvedSourceName,
                    sourceUrl = resolvedUrl
                )
            }

        return DailyFinancialNewsFeed(
            topic = topic,
            fetchedDateJalali = todayJalali,
            fetchedTimeDisplay = fetchedTimeDisplay,
            items = enrichedItems,
            sources = cleanSources,
            searchQueries = cleanQueries,
            modelUsed = modelUsed,
            fromDailyCache = false
        )
    }

    /**
     * Strictly permits only valid `http://` or `https://` URLs to prevent unsafe URI schemes.
     */
    fun sanitizeHttpUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
        if (trimmed.any { it.isWhitespace() }) return null
        val afterScheme = trimmed.substringAfter("://")
        if (afterScheme.isBlank() || !afterScheme.contains('.')) return null
        return trimmed
    }

    fun extractHost(url: String): String {
        val afterScheme = url.substringAfter("://", "")
        val hostPart = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return hostPart.removePrefix("www.")
    }

    /**
     * Pure-Kotlin JSON serializer for same-day local caching (zero Android `org.json` dependency).
     */
    fun serializeFeedToCacheJson(feed: DailyFinancialNewsFeed): String {
        val sb = StringBuilder()
        sb.append("{")
        sb.append("\"topic\":").append(quoteJson(feed.topic.name)).append(",")
        sb.append("\"fetchedDateJalali\":").append(quoteJson(feed.fetchedDateJalali)).append(",")
        sb.append("\"fetchedTimeDisplay\":").append(quoteJson(feed.fetchedTimeDisplay)).append(",")
        sb.append("\"modelUsed\":").append(quoteJson(feed.modelUsed)).append(",")
        sb.append("\"searchQueries\":[")
        feed.searchQueries.forEachIndexed { idx, q ->
            if (idx > 0) sb.append(",")
            sb.append(quoteJson(q))
        }
        sb.append("],\"sources\":[")
        feed.sources.forEachIndexed { idx, s ->
            if (idx > 0) sb.append(",")
            sb.append("{")
            sb.append("\"title\":").append(quoteJson(s.title)).append(",")
            sb.append("\"domain\":").append(quoteJson(s.domain)).append(",")
            sb.append("\"url\":").append(quoteJson(s.url))
            sb.append("}")
        }
        sb.append("],\"items\":[")
        feed.items.forEachIndexed { idx, it ->
            if (idx > 0) sb.append(",")
            sb.append("{")
            sb.append("\"id\":").append(quoteJson(it.id)).append(",")
            sb.append("\"titleFa\":").append(quoteJson(it.titleFa)).append(",")
            sb.append("\"summaryFa\":").append(quoteJson(it.summaryFa)).append(",")
            sb.append("\"personalFinanceTakeawayFa\":").append(quoteJson(it.personalFinanceTakeawayFa)).append(",")
            sb.append("\"categoryTagFa\":").append(quoteJson(it.categoryTagFa)).append(",")
            sb.append("\"itemType\":").append(quoteJson(it.itemType.name)).append(",")
            sb.append("\"sourceName\":").append(quoteJson(it.sourceName)).append(",")
            sb.append("\"sourceUrl\":").append(quoteJson(it.sourceUrl.orEmpty()))
            sb.append("}")
        }
        sb.append("]}")
        return sb.toString()
    }

    /**
     * Pure-Kotlin JSON deserializer for same-day local caching. Returns `null` if invalid or empty.
     */
    fun deserializeFeedFromCacheJson(raw: String): DailyFinancialNewsFeed? {
        val root = MiniJsonParser(raw).parseValue() as? Map<*, *> ?: return null
        val topicName = (root["topic"] as? String).orEmpty()
        val topic = runCatching { DailyFinancialNewsTopic.valueOf(topicName) }.getOrNull() ?: return null
        val date = (root["fetchedDateJalali"] as? String)?.trim().orEmpty()
        if (date.isBlank()) return null
        val time = (root["fetchedTimeDisplay"] as? String)?.trim().orEmpty()
        val model = (root["modelUsed"] as? String)?.trim().orEmpty()
        val queries = (root["searchQueries"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { q -> q.isNotBlank() } }
            .orEmpty()
        val sources = (root["sources"] as? List<*>)
            ?.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val url = sanitizeHttpUrl(map["url"] as? String) ?: return@mapNotNull null
                val domain = (map["domain"] as? String)?.trim().orEmpty().ifBlank { extractHost(url) }
                val title = (map["title"] as? String)?.trim().orEmpty().ifBlank { domain }
                GroundedSearchSource(title = title, domain = domain, url = url)
            }
            .orEmpty()
        val items = (root["items"] as? List<*>)
            ?.mapIndexedNotNull { idx, entry ->
                val map = entry as? Map<*, *> ?: return@mapIndexedNotNull null
                val title = (map["titleFa"] as? String)?.trim().orEmpty()
                val summary = (map["summaryFa"] as? String)?.trim().orEmpty()
                if (title.isBlank() || summary.isBlank()) return@mapIndexedNotNull null
                val takeaway = (map["personalFinanceTakeawayFa"] as? String)?.trim().orEmpty()
                val catTag = (map["categoryTagFa"] as? String)?.trim().orEmpty().ifBlank { topic.labelFa }
                val typeRaw = (map["itemType"] as? String)?.trim().orEmpty()
                val type = parseItemType(typeRaw)
                val sourceName = (map["sourceName"] as? String)?.trim().orEmpty()
                val sourceUrl = sanitizeHttpUrl(map["sourceUrl"] as? String)
                val id = (map["id"] as? String)?.trim().orEmpty().ifBlank { "cached_$idx" }
                DailyFinancialNewsItem(
                    id = id,
                    titleFa = title,
                    summaryFa = summary,
                    personalFinanceTakeawayFa = takeaway,
                    categoryTagFa = catTag,
                    itemType = type,
                    sourceName = sourceName,
                    sourceUrl = sourceUrl
                )
            }
            .orEmpty()
        if (items.isEmpty()) return null
        return DailyFinancialNewsFeed(
            topic = topic,
            fetchedDateJalali = date,
            fetchedTimeDisplay = time,
            items = items,
            sources = sources,
            searchQueries = queries,
            modelUsed = model,
            fromDailyCache = true
        )
    }

    private fun parseItemsFromJsonPayload(rawText: String): List<DailyFinancialNewsItem> {
        val candidateJson = extractJsonPayload(rawText) ?: return emptyList()
        val parsed = MiniJsonParser(candidateJson).parseValue() ?: return emptyList()
        val listNodes: List<*> = when (parsed) {
            is Map<*, *> -> (parsed["items"] as? List<*>) ?: emptyList<Any>()
            is List<*> -> parsed
            else -> emptyList<Any>()
        }

        return listNodes.mapIndexedNotNull { idx, node ->
            val obj = node as? Map<*, *> ?: return@mapIndexedNotNull null
            val title = (obj["titleFa"] as? String)?.trim()
                ?: (obj["title"] as? String)?.trim()
                ?: ""
            val summary = (obj["summaryFa"] as? String)?.trim()
                ?: (obj["summary"] as? String)?.trim()
                ?: ""
            if (title.isBlank() || summary.isBlank()) return@mapIndexedNotNull null
            val takeaway = (obj["personalFinanceTakeawayFa"] as? String)?.trim()
                ?: (obj["takeawayFa"] as? String)?.trim()
                ?: (obj["takeaway"] as? String)?.trim()
                ?: ""
            val catTag = (obj["categoryTagFa"] as? String)?.trim()
                ?: (obj["category"] as? String)?.trim()
                ?: "مالی روز"
            val itemTypeRaw = (obj["itemType"] as? String)?.trim()
                ?: (obj["type"] as? String)?.trim()
                ?: ""
            val sourceName = (obj["sourceName"] as? String)?.trim()
                ?: (obj["source"] as? String)?.trim()
                ?: ""
            val sourceUrl = sanitizeHttpUrl(obj["sourceUrl"] as? String)

            DailyFinancialNewsItem(
                id = "parsed_$idx",
                titleFa = title,
                summaryFa = summary,
                personalFinanceTakeawayFa = takeaway,
                categoryTagFa = catTag.ifBlank { "مالی روز" },
                itemType = parseItemType(itemTypeRaw),
                sourceName = sourceName,
                sourceUrl = sourceUrl
            )
        }
    }

    private fun parseItemsFromProseFallback(
        rawText: String,
        topic: DailyFinancialNewsTopic
    ): List<DailyFinancialNewsItem> {
        val cleaned = rawText
            .replace("```json", "")
            .replace("```", "")
            .trim()
        if (cleaned.isBlank()) return emptyList()

        val blocks = cleaned
            .split(Regex("\n\\s*\n+"))
            .map { it.trim() }
            .filter { it.length >= 20 }
            .take(MAX_FEED_ITEMS)

        if (blocks.isEmpty()) return emptyList()

        return blocks.mapIndexed { idx, block ->
            val lines = block.lines().map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '4', '5', '.', ')', ' ') }.filter { it.isNotBlank() }
            val firstLine = lines.firstOrNull().orEmpty().replace("**", "").trim()
            val title = firstLine.substringBefore(':').take(90).ifBlank { "خبر و نکته مالی روز" }
            val rest = if (lines.size > 1) {
                lines.drop(1).joinToString(" ").replace("**", "").trim()
            } else {
                firstLine.substringAfter(':', firstLine).trim()
            }
            val isTip = title.contains("نکته") || title.contains("پس‌انداز") || title.contains("بودجه")
            DailyFinancialNewsItem(
                id = "prose_$idx",
                titleFa = title,
                summaryFa = rest.ifBlank { firstLine },
                personalFinanceTakeawayFa = "",
                categoryTagFa = topic.labelFa,
                itemType = if (isTip) FinancialNewsItemType.TIP else FinancialNewsItemType.NEWS
            )
        }
    }

    private fun extractJsonPayload(raw: String): String? {
        val stripped = raw
            .trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val objStart = stripped.indexOf('{')
        val objEnd = stripped.lastIndexOf('}')
        if (objStart >= 0 && objEnd > objStart) {
            return stripped.substring(objStart, objEnd + 1)
        }
        val arrStart = stripped.indexOf('[')
        val arrEnd = stripped.lastIndexOf(']')
        if (arrStart >= 0 && arrEnd > arrStart) {
            return stripped.substring(arrStart, arrEnd + 1)
        }
        return null
    }

    private fun parseItemType(raw: String): FinancialNewsItemType {
        val norm = raw.trim().uppercase(Locale.US)
        return if (norm.contains("TIP") || raw.contains("نکته")) {
            FinancialNewsItemType.TIP
        } else {
            FinancialNewsItemType.NEWS
        }
    }

    private fun findMatchingSource(
        sourceName: String,
        sources: List<GroundedSearchSource>,
        index: Int
    ): GroundedSearchSource? {
        if (sources.isEmpty()) return null
        val needle = sourceName.trim().lowercase(Locale.US)
        if (needle.isNotBlank()) {
            sources.firstOrNull { src ->
                src.domain.lowercase(Locale.US).contains(needle) ||
                    src.title.lowercase(Locale.US).contains(needle) ||
                    needle.contains(src.domain.lowercase(Locale.US).substringBefore('.'))
            }?.let { return it }
        }
        return sources.getOrNull(index % sources.size)
    }

    private fun quoteJson(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    /**
     * Minimal, self-contained pure-Kotlin JSON parser supporting objects, arrays, strings (with
     * unicode escapes), numbers, booleans, and null — works identically on Android and pure JVM tests.
     */
    private class MiniJsonParser(private val text: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= text.length) return null
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> null
            }
        }

        private fun parseObject(): Map<String, Any?>? {
            if (pos >= text.length || text[pos] != '{') return null
            pos++
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == '}') {
                pos++
                return result
            }
            while (pos < text.length) {
                skipWhitespace()
                val key = parseString() ?: return result
                skipWhitespace()
                if (pos >= text.length || text[pos] != ':') return result
                pos++
                val value = parseValue()
                result[key] = value
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') {
                    pos++
                } else if (pos < text.length && text[pos] == '}') {
                    pos++
                    return result
                } else {
                    return result
                }
            }
            return result
        }

        private fun parseArray(): List<Any?>? {
            if (pos >= text.length || text[pos] != '[') return null
            pos++
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (pos < text.length && text[pos] == ']') {
                pos++
                return result
            }
            while (pos < text.length) {
                val value = parseValue()
                result.add(value)
                skipWhitespace()
                if (pos < text.length && text[pos] == ',') {
                    pos++
                } else if (pos < text.length && text[pos] == ']') {
                    pos++
                    return result
                } else {
                    return result
                }
            }
            return result
        }

        private fun parseString(): String? {
            if (pos >= text.length || text[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) return sb.toString()
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= text.length) {
                                    val hex = text.substring(pos, pos + 4)
                                    val code = hex.toIntOrNull(16)
                                    if (code != null) sb.append(code.toChar())
                                    pos += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun parseBoolean(): Boolean? {
            return if (text.startsWith("true", pos)) {
                pos += 4
                true
            } else if (text.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                null
            }
        }

        private fun parseNull(): Any? {
            if (text.startsWith("null", pos)) pos += 4
            return null
        }

        private fun parseNumber(): Number? {
            val start = pos
            while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
            val slice = text.substring(start, pos)
            return slice.toLongOrNull() ?: slice.toDoubleOrNull()
        }

        private fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }
    }
}
