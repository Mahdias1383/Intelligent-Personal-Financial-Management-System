package com.example.domain

import com.example.core.PersianCurrencyEngine
import kotlin.math.roundToInt

/**
 * Primary automated rule governing how debts are prioritized in the Debt Snowball
 * visualization, Strategy Calculator, and Debt Payoff Progress Tracker.
 */
enum class DebtPriorityPrimaryRule(
    val labelFa: String,
    val shortLabelFa: String,
    val descriptionFa: String,
    val accentColorHex: Long
) {
    SMALLEST_BALANCE_FIRST(
        labelFa = "کمترین مانده بدهی (گلوله برفی کلاسیک)",
        shortLabelFa = "کمترین مانده",
        descriptionFa = "تمرکز بر کوچک‌ترین مانده‌ها برای حذف سریع اولین بدهی‌ها و ایجاد انگیزه بالا",
        accentColorHex = 0xFF35B8AB
    ),
    HIGHEST_INTEREST_RATE_FIRST(
        labelFa = "بیشترین نرخ سود سالانه (بهمن مالی)",
        shortLabelFa = "بیشترین نرخ سود",
        descriptionFa = "هدف‌گیری گران‌ترین بدهی‌ها از نظر درصد سود برای کمترین هزینه سود کل",
        accentColorHex = 0xFFDAB978
    ),
    HIGHEST_MONTHLY_PAYMENT_FIRST(
        labelFa = "بیشترین قسط ماهانه (آزادسازی نقدینگی)",
        shortLabelFa = "بیشترین قسط ماهانه",
        descriptionFa = "تسویه بدهی‌هایی با سنگین‌ترین قسط ماهانه برای افزایش سریع قدرت سرریز گلوله برفی",
        accentColorHex = 0xFF4DA3B8
    ),
    HYBRID_BALANCED_SCORE(
        labelFa = "امتیاز ترکیبی هوشمند (سود + مانده)",
        shortLabelFa = "ترکیبی هوشمند",
        descriptionFa = "ترکیب وزن‌دار نرخ سود بالا و مانده کوچک با نسبت دلخواه شما",
        accentColorHex = 0xFFA78BFA
    ),
    LARGEST_BALANCE_FIRST(
        labelFa = "بیشترین مانده بدهی (حذف بدهی‌های سنگین)",
        shortLabelFa = "بیشترین مانده",
        descriptionFa = "شروع از بزرگ‌ترین اصل بدهی برای کاهش سریع‌تر حجم کل بدهی‌ها",
        accentColorHex = 0xFFF59E0B
    );

    companion object {
        fun fromName(raw: String): DebtPriorityPrimaryRule {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: SMALLEST_BALANCE_FIRST
        }
    }
}

/**
 * Secondary tie-breaker criterion applied when two debts have equal primary priority.
 */
enum class DebtPriorityTieBreakerRule(
    val labelFa: String
) {
    HIGHEST_INTEREST_RATE("بیشترین نرخ سود"),
    SMALLEST_BALANCE("کوچک‌ترین مانده"),
    HIGHEST_MINIMUM_PAYMENT("بیشترین قسط ماهانه"),
    ALPHABETICAL_TITLE("ترتیب عنوان");

    companion object {
        fun fromName(raw: String): DebtPriorityTieBreakerRule {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: HIGHEST_INTEREST_RATE
        }
    }
}

/**
 * User-configurable automated ruleset that directly controls the Debt Snowball
 * visualization ordering, rollover behavior, and live payoff tracker targeting.
 */
data class DebtPriorityConfig(
    val primaryRule: DebtPriorityPrimaryRule = DebtPriorityPrimaryRule.SMALLEST_BALANCE_FIRST,
    val tieBreakerRule: DebtPriorityTieBreakerRule = DebtPriorityTieBreakerRule.HIGHEST_INTEREST_RATE,
    val boostSmallQuickWinDebts: Boolean = false,
    val quickWinThresholdToman: Long = 5_000_000L,
    val prioritizeHighAprAlertDebts: Boolean = false,
    val highAprThresholdPercent: Double = 22.0,
    val hybridInterestWeightPercent: Int = 60,
    val autoRolloverFreedPayments: Boolean = true
) {
    val hybridBalanceWeightPercent: Int
        get() = (100 - hybridInterestWeightPercent.coerceIn(0, 100)).coerceIn(0, 100)

    val activeOverrideRulesCount: Int
        get() = (if (boostSmallQuickWinDebts) 1 else 0) +
            (if (prioritizeHighAprAlertDebts) 1 else 0) +
            (if (!autoRolloverFreedPayments) 1 else 0)
}

/**
 * Pure domain engine applying automated [DebtPriorityConfig] rules to order debts,
 * explain prioritization reasoning, and persist configurations offline.
 */
object DebtPriorityRulesEngine {

    fun orderCalculatorDebts(
        debts: List<CalculatorDebtItem>,
        config: DebtPriorityConfig
    ): List<CalculatorDebtItem> {
        if (debts.size <= 1) return debts

        val maxBalance = debts.maxOf { it.balanceToman }.coerceAtLeast(1L).toDouble()
        val maxApr = debts.maxOf { it.annualInterestRatePercent }.coerceAtLeast(1.0)
        val interestWeight = config.hybridInterestWeightPercent.coerceIn(0, 100) / 100.0
        val balanceWeight = 1.0 - interestWeight

        fun overrideTier(item: CalculatorDebtItem): Int {
            // Tier 0 = Quick-win small balance override (if enabled)
            // Tier 1 = High APR alert override (if enabled)
            // Tier 2 = Standard primary rule ordering
            val isQuickWin = config.boostSmallQuickWinDebts &&
                item.balanceToman in 1L..config.quickWinThresholdToman.coerceAtLeast(1L)
            val isHighApr = config.prioritizeHighAprAlertDebts &&
                item.annualInterestRatePercent >= config.highAprThresholdPercent
            return when {
                isQuickWin && isHighApr -> 0
                isHighApr && config.primaryRule == DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST -> 0
                isQuickWin -> 0
                isHighApr -> 1
                else -> 2
            }
        }

        fun hybridScore(item: CalculatorDebtItem): Double {
            val normalizedApr = (item.annualInterestRatePercent.coerceAtLeast(0.0) / maxApr).coerceIn(0.0, 1.0)
            val normalizedSmallBalance = (1.0 - (item.balanceToman.toDouble() / maxBalance)).coerceIn(0.0, 1.0)
            return (normalizedApr * interestWeight) + (normalizedSmallBalance * balanceWeight)
        }

        val primaryComparator: Comparator<CalculatorDebtItem> = when (config.primaryRule) {
            DebtPriorityPrimaryRule.SMALLEST_BALANCE_FIRST -> compareBy { it.balanceToman }
            DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST -> compareByDescending { it.annualInterestRatePercent }
            DebtPriorityPrimaryRule.HIGHEST_MONTHLY_PAYMENT_FIRST -> compareByDescending { it.minimumPaymentToman }
            DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE -> compareByDescending { hybridScore(it) }
            DebtPriorityPrimaryRule.LARGEST_BALANCE_FIRST -> compareByDescending { it.balanceToman }
        }

        val tieBreakerComparator: Comparator<CalculatorDebtItem> = when (config.tieBreakerRule) {
            DebtPriorityTieBreakerRule.HIGHEST_INTEREST_RATE -> compareByDescending { it.annualInterestRatePercent }
            DebtPriorityTieBreakerRule.SMALLEST_BALANCE -> compareBy { it.balanceToman }
            DebtPriorityTieBreakerRule.HIGHEST_MINIMUM_PAYMENT -> compareByDescending { it.minimumPaymentToman }
            DebtPriorityTieBreakerRule.ALPHABETICAL_TITLE -> compareBy { it.name }
        }

        return debts.sortedWith(
            compareBy<CalculatorDebtItem> { overrideTier(it) }
                .then(primaryComparator)
                .then(tieBreakerComparator)
                .thenBy { it.name }
                .thenBy { it.id }
        )
    }

    /**
     * Generates a clear Persian explanation tag telling the user why a debt received its rank
     * under the active [DebtPriorityConfig].
     */
    fun explainRuleReasonForDebt(
        debt: CalculatorDebtItem,
        rank: Int,
        config: DebtPriorityConfig
    ): String {
        val rankFa = PersianCurrencyEngine.toPersianDigits(rank.toString())
        val isQuickWin = config.boostSmallQuickWinDebts &&
            debt.balanceToman in 1L..config.quickWinThresholdToman.coerceAtLeast(1L)
        val isHighApr = config.prioritizeHighAprAlertDebts &&
            debt.annualInterestRatePercent >= config.highAprThresholdPercent

        return when {
            isQuickWin && isHighApr ->
                "اولویت ویژه #$rankFa • هم سود بالا و هم مانده کوچک"
            isQuickWin ->
                "قانون پیروزی سریع #$rankFa • مانده زیر سقف تعریف‌شده"
            isHighApr ->
                "قانون هشدار سود بالا #$rankFa • نرخ سود ${PersianCurrencyEngine.toPersianDigits(debt.annualInterestRatePercent.roundToInt().toString())}٪"
            config.primaryRule == DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST ->
                "رتبه #$rankFa • بر اساس بیشترین نرخ سود"
            config.primaryRule == DebtPriorityPrimaryRule.HIGHEST_MONTHLY_PAYMENT_FIRST ->
                "رتبه #$rankFa • آزادسازی بیشترین قسط ماهانه"
            config.primaryRule == DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE ->
                "رتبه #$rankFa • امتیاز ترکیبی (${PersianCurrencyEngine.toPersianDigits(config.hybridInterestWeightPercent.toString())}٪ سود / ${PersianCurrencyEngine.toPersianDigits(config.hybridBalanceWeightPercent.toString())}٪ مانده)"
            config.primaryRule == DebtPriorityPrimaryRule.LARGEST_BALANCE_FIRST ->
                "رتبه #$rankFa • بر اساس بیشترین مانده بدهی"
            else ->
                "رتبه #$rankFa • کوچک‌ترین مانده (گلوله برفی)"
        }
    }

    /**
     * Compact status badge label displayed inside the Debt Snowball visualization header.
     */
    fun activeRuleSummaryBadgeFa(config: DebtPriorityConfig): String {
        val base = config.primaryRule.shortLabelFa
        val extras = mutableListOf<String>()
        if (config.boostSmallQuickWinDebts) extras += "پیروزی سریع"
        if (config.prioritizeHighAprAlertDebts) extras += "سود بالا"
        if (!config.autoRolloverFreedPayments) extras += "بدون سرریز"
        return if (extras.isEmpty()) {
            "قانون فعال: $base"
        } else {
            "قانون فعال: $base + ${extras.joinToString("، ")}"
        }
    }

    /**
     * Maps the primary rule to the closest strategy label for comparison views.
     */
    fun preferredStrategyForConfig(config: DebtPriorityConfig): DebtPayoffStrategy {
        return when (config.primaryRule) {
            DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST -> DebtPayoffStrategy.AVALANCHE
            else -> DebtPayoffStrategy.SNOWBALL
        }
    }

    fun serializeConfig(config: DebtPriorityConfig): String {
        return listOf(
            config.primaryRule.name,
            config.tieBreakerRule.name,
            config.boostSmallQuickWinDebts.toString(),
            config.quickWinThresholdToman.coerceAtLeast(500_000L).toString(),
            config.prioritizeHighAprAlertDebts.toString(),
            config.highAprThresholdPercent.coerceIn(1.0, 60.0).toString(),
            config.hybridInterestWeightPercent.coerceIn(0, 100).toString(),
            config.autoRolloverFreedPayments.toString()
        ).joinToString(separator = "|")
    }

    fun deserializeConfig(raw: String?): DebtPriorityConfig {
        if (raw.isNullOrBlank()) return DebtPriorityConfig()
        return try {
            val parts = raw.split("|")
            if (parts.size < 8) return DebtPriorityConfig()
            DebtPriorityConfig(
                primaryRule = DebtPriorityPrimaryRule.fromName(parts[0]),
                tieBreakerRule = DebtPriorityTieBreakerRule.fromName(parts[1]),
                boostSmallQuickWinDebts = parts[2].toBooleanStrictOrNull() ?: false,
                quickWinThresholdToman = (parts[3].toLongOrNull() ?: 5_000_000L).coerceIn(500_000L, 100_000_000L),
                prioritizeHighAprAlertDebts = parts[4].toBooleanStrictOrNull() ?: false,
                highAprThresholdPercent = (parts[5].toDoubleOrNull() ?: 22.0).coerceIn(1.0, 60.0),
                hybridInterestWeightPercent = (parts[6].toIntOrNull() ?: 60).coerceIn(0, 100),
                autoRolloverFreedPayments = parts[7].toBooleanStrictOrNull() ?: true
            )
        } catch (_: Exception) {
            DebtPriorityConfig()
        }
    }
}
