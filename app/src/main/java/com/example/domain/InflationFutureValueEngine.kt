package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Single yearly snapshot along an inflation projection timeline (Year 0 .. N).
 */
data class InflationYearPoint(
    val yearOffset: Int,
    val jalaliYear: Int,
    val futureEquivalentToman: Long,
    val purchasingPowerToman: Long,
    val annualNominalJumpToman: Long,
    val cumulativeMultiplier: Double,
    val cumulativeInflationPercent: Double,
    val retainedPurchasingPowerPercent: Double,
    val erodedPurchasingPowerPercent: Double
)

/**
 * Sensitivity scenario comparing optimistic, user-defined, and stress inflation rates
 * over the exact same amount and time horizon.
 */
data class InflationScenarioComparison(
    val id: String,
    val labelFa: String,
    val annualInflationRatePercent: Double,
    val futureEquivalentToman: Long,
    val purchasingPowerToman: Long,
    val cumulativeMultiplier: Double,
    val retainedPurchasingPowerPercent: Double,
    val isUserSelected: Boolean
)

/**
 * Complete result produced by [InflationFutureValueEngine.estimate].
 */
data class InflationFutureValueResult(
    val isValid: Boolean,
    val validationErrorFa: String? = null,
    val presentAmountToman: Long = 0L,
    val years: Int = 0,
    val annualInflationRatePercent: Double = 0.0,
    val startJalaliYear: Int = 1405,
    val targetJalaliYear: Int = 1405,
    /** Required future nominal amount to match today's purchasing power: PV * (1 + r)^n */
    val futureEquivalentToman: Long = 0L,
    /** Additional nominal money needed purely due to inflation: FV - PV */
    val totalNominalIncreaseToman: Long = 0L,
    /** Real future purchasing power of holding today's cash uninvested: PV / (1 + r)^n */
    val futurePurchasingPowerToman: Long = 0L,
    /** Purchasing power lost in today's Toman terms: PV - RealValue */
    val purchasingPowerLossToman: Long = 0L,
    /** Compound multiplier: (1 + r)^n */
    val cumulativeMultiplier: Double = 1.0,
    /** Cumulative inflation rate percentage: ((1 + r)^n - 1) * 100 */
    val cumulativeInflationPercent: Double = 0.0,
    /** Share of purchasing power retained after N years: 100 / (1 + r)^n */
    val retainedPurchasingPowerPercent: Double = 100.0,
    /** Share of purchasing power eroded after N years: 100 - retained */
    val erodedPurchasingPowerPercent: Double = 0.0,
    /** Exact years for prices to double at the given annual rate: ln(2) / ln(1 + r), null if rate == 0 */
    val priceDoublingYears: Double? = null,
    /** True when extreme inputs (e.g. 200% for 50 years) were safely clamped to prevent Long overflow */
    val overflowCapped: Boolean = false,
    val yearlySchedule: List<InflationYearPoint> = emptyList(),
    val scenarios: List<InflationScenarioComparison> = emptyList()
)

/**
 * Pure-JVM compound annual inflation future value and purchasing power estimator.
 *
 * Computes both:
 * 1. **Future Equivalent Nominal Value**: `FV = PV * (1 + r)^n` (how much money will be needed
 *    in `n` years to afford what `PV` buys today).
 * 2. **Future Real Purchasing Power**: `Real = PV / (1 + r)^n` (what holding `PV` in cash today
 *    will effectively be worth in today's purchasing power after `n` years).
 */
object InflationFutureValueEngine {

    const val MIN_YEARS: Int = 1
    const val MAX_YEARS: Int = 50
    const val MIN_INFLATION_RATE_PERCENT: Double = 0.0
    const val MAX_INFLATION_RATE_PERCENT: Double = 200.0

    /** Safe upper cap (~9 quadrillion Toman) so Long multiplication/display never wraps negative. */
    const val MAX_SAFE_TOMAN: Long = 9_000_000_000_000_000L

    fun estimate(
        presentAmountToman: Long,
        years: Int,
        annualInflationRatePercent: Double,
        startJalaliYear: Int = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali()).year
    ): InflationFutureValueResult {
        if (presentAmountToman <= 0L) {
            return InflationFutureValueResult(
                isValid = false,
                validationErrorFa = "لطفاً مبلغ فعلی را بزرگ‌تر از صفر وارد کنید.",
                presentAmountToman = presentAmountToman,
                years = years,
                annualInflationRatePercent = annualInflationRatePercent,
                startJalaliYear = startJalaliYear,
                targetJalaliYear = startJalaliYear
            )
        }
        if (years !in MIN_YEARS..MAX_YEARS) {
            return InflationFutureValueResult(
                isValid = false,
                validationErrorFa = "مدت زمان باید بین ۱ تا ۵۰ سال باشد.",
                presentAmountToman = presentAmountToman,
                years = years,
                annualInflationRatePercent = annualInflationRatePercent,
                startJalaliYear = startJalaliYear,
                targetJalaliYear = startJalaliYear
            )
        }
        if (!annualInflationRatePercent.isFinite() ||
            annualInflationRatePercent < MIN_INFLATION_RATE_PERCENT ||
            annualInflationRatePercent > MAX_INFLATION_RATE_PERCENT
        ) {
            return InflationFutureValueResult(
                isValid = false,
                validationErrorFa = "نرخ تورم سالانه باید عددی بین ۰ تا ۲۰۰ درصد باشد.",
                presentAmountToman = presentAmountToman,
                years = years,
                annualInflationRatePercent = annualInflationRatePercent,
                startJalaliYear = startJalaliYear,
                targetJalaliYear = startJalaliYear
            )
        }

        val rate = annualInflationRatePercent / 100.0
        val schedule = ArrayList<InflationYearPoint>(years + 1)
        var anyOverflowCapped = false
        var previousFuture = presentAmountToman

        for (yearOffset in 0..years) {
            val rawMultiplier = (1.0 + rate).pow(yearOffset.toDouble())
            val safeMultiplier = if (rawMultiplier.isFinite() && rawMultiplier > 0.0) {
                rawMultiplier
            } else {
                anyOverflowCapped = true
                Double.MAX_VALUE
            }

            val rawFutureDouble = presentAmountToman.toDouble() * safeMultiplier
            val futureVal = if (!rawFutureDouble.isFinite() || rawFutureDouble >= MAX_SAFE_TOMAN.toDouble()) {
                anyOverflowCapped = true
                MAX_SAFE_TOMAN
            } else {
                rawFutureDouble.roundToLong().coerceAtLeast(presentAmountToman)
            }

            val realPower = if (safeMultiplier == Double.MAX_VALUE) {
                0L
            } else {
                (presentAmountToman.toDouble() / safeMultiplier)
                    .roundToLong()
                    .coerceIn(0L, presentAmountToman)
            }

            val retainedPct = if (safeMultiplier == Double.MAX_VALUE) {
                0.0
            } else {
                (100.0 / safeMultiplier).coerceIn(0.0, 100.0)
            }
            val erodedPct = (100.0 - retainedPct).coerceIn(0.0, 100.0)
            val cumulativeInflPct = if (safeMultiplier == Double.MAX_VALUE) {
                999_999.0
            } else {
                ((safeMultiplier - 1.0) * 100.0).coerceAtLeast(0.0)
            }
            val jump = if (yearOffset == 0) 0L else (futureVal - previousFuture).coerceAtLeast(0L)
            previousFuture = futureVal

            schedule.add(
                InflationYearPoint(
                    yearOffset = yearOffset,
                    jalaliYear = startJalaliYear + yearOffset,
                    futureEquivalentToman = futureVal,
                    purchasingPowerToman = realPower,
                    annualNominalJumpToman = jump,
                    cumulativeMultiplier = safeMultiplier,
                    cumulativeInflationPercent = cumulativeInflPct,
                    retainedPurchasingPowerPercent = retainedPct,
                    erodedPurchasingPowerPercent = erodedPct
                )
            )
        }

        val finalPoint = schedule.last()
        val doublingYears = if (rate > 0.0) {
            ln(2.0) / ln(1.0 + rate)
        } else {
            null
        }

        val scenarios = buildScenarioComparisons(
            presentAmountToman = presentAmountToman,
            years = years,
            baseRatePercent = annualInflationRatePercent
        )

        return InflationFutureValueResult(
            isValid = true,
            presentAmountToman = presentAmountToman,
            years = years,
            annualInflationRatePercent = annualInflationRatePercent,
            startJalaliYear = startJalaliYear,
            targetJalaliYear = startJalaliYear + years,
            futureEquivalentToman = finalPoint.futureEquivalentToman,
            totalNominalIncreaseToman = (finalPoint.futureEquivalentToman - presentAmountToman).coerceAtLeast(0L),
            futurePurchasingPowerToman = finalPoint.purchasingPowerToman,
            purchasingPowerLossToman = (presentAmountToman - finalPoint.purchasingPowerToman).coerceAtLeast(0L),
            cumulativeMultiplier = finalPoint.cumulativeMultiplier,
            cumulativeInflationPercent = finalPoint.cumulativeInflationPercent,
            retainedPurchasingPowerPercent = finalPoint.retainedPurchasingPowerPercent,
            erodedPurchasingPowerPercent = finalPoint.erodedPurchasingPowerPercent,
            priceDoublingYears = doublingYears,
            overflowCapped = anyOverflowCapped,
            yearlySchedule = schedule,
            scenarios = scenarios
        )
    }

    private fun buildScenarioComparisons(
        presentAmountToman: Long,
        years: Int,
        baseRatePercent: Double
    ): List<InflationScenarioComparison> {
        val lowDelta = if (baseRatePercent <= 10.0) 2.0 else 8.0
        val highDelta = if (baseRatePercent <= 10.0) 3.0 else 10.0

        val optimisticRate = (baseRatePercent - lowDelta)
            .coerceIn(MIN_INFLATION_RATE_PERCENT, MAX_INFLATION_RATE_PERCENT)
        val stressRate = (baseRatePercent + highDelta)
            .coerceIn(MIN_INFLATION_RATE_PERCENT, MAX_INFLATION_RATE_PERCENT)

        val candidates = listOf(
            Triple("optimistic", "سناریوی خوش‌بینانه", optimisticRate to false),
            Triple("selected", "نرخ انتخابی شما", baseRatePercent to true),
            Triple("stress", "سناریوی تورم بالاتر", stressRate to false)
        )

        return candidates.map { (id, label, pair) ->
            val ratePct = pair.first
            val isSelected = pair.second
            val multRaw = (1.0 + ratePct / 100.0).pow(years.toDouble())
            val mult = if (multRaw.isFinite() && multRaw > 0.0) multRaw else Double.MAX_VALUE
            val fvDouble = presentAmountToman.toDouble() * mult
            val fv = if (!fvDouble.isFinite() || fvDouble >= MAX_SAFE_TOMAN.toDouble()) {
                MAX_SAFE_TOMAN
            } else {
                fvDouble.roundToLong().coerceAtLeast(presentAmountToman)
            }
            val pp = if (mult == Double.MAX_VALUE) {
                0L
            } else {
                (presentAmountToman.toDouble() / mult).roundToLong().coerceIn(0L, presentAmountToman)
            }
            val retained = if (mult == Double.MAX_VALUE) 0.0 else (100.0 / mult).coerceIn(0.0, 100.0)

            InflationScenarioComparison(
                id = id,
                labelFa = label,
                annualInflationRatePercent = ratePct,
                futureEquivalentToman = fv,
                purchasingPowerToman = pp,
                cumulativeMultiplier = mult,
                retainedPurchasingPowerPercent = retained,
                isUserSelected = isSelected
            )
        }
    }

    fun formatPercentFa(value: Double, decimals: Int = 1): String {
        if (!value.isFinite()) return "∞٪"
        val formatted = if (decimals == 0 || value % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.${decimals}f", value)
        }
        return "${PersianCurrencyEngine.toPersianDigits(formatted.replace(".", "٫"))}٪"
    }

    fun formatMultiplierFa(multiplier: Double): String {
        if (!multiplier.isFinite() || multiplier > 1_000_000.0) return "بیش از ۱ میلیون برابر"
        val formatted = if (multiplier >= 100.0) {
            String.format(Locale.US, "%.0f", multiplier)
        } else {
            String.format(Locale.US, "%.2f", multiplier).trimEnd('0').trimEnd('.')
        }
        return "${PersianCurrencyEngine.toPersianDigits(formatted.replace(".", "٫"))}×"
    }

    fun formatDoublingYearsFa(years: Double?): String {
        if (years == null || !years.isFinite()) return "بدون دوبرابرشدن"
        val formatted = String.format(Locale.US, "%.1f", years).trimEnd('0').trimEnd('.')
        return "هر ${PersianCurrencyEngine.toPersianDigits(formatted.replace(".", "٫"))} سال"
    }

    fun formatSummaryForShare(
        result: InflationFutureValueResult,
        unit: CurrencyUnit
    ): String {
        if (!result.isValid) return ""
        val sb = StringBuilder()
        sb.appendLine("گزارش تخمین تورم و ارزش آینده پول — ترازینو")
        sb.appendLine("────────────────────────")
        sb.appendLine("مبلغ فعلی: ${PersianCurrencyEngine.formatAmount(result.presentAmountToman, unit)}")
        sb.appendLine("بازه زمانی: ${PersianCurrencyEngine.toPersianDigits(result.years.toString())} سال (${PersianCurrencyEngine.toPersianDigits(result.startJalaliYear.toString())} تا ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())})")
        sb.appendLine("میانگین نرخ تورم سالانه: ${formatPercentFa(result.annualInflationRatePercent)}")
        sb.appendLine()
        sb.appendLine("ارزش اسمی معادل در سال ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())}:")
        sb.appendLine(PersianCurrencyEngine.formatAmount(result.futureEquivalentToman, unit))
        sb.appendLine("ضریب رشد قیمت‌ها: ${formatMultiplierFa(result.cumulativeMultiplier)}")
        sb.appendLine()
        sb.appendLine("قدرت خرید واقعی همین مبلغ نقد در آینده:")
        sb.appendLine("${PersianCurrencyEngine.formatAmount(result.futurePurchasingPowerToman, unit)} (${formatPercentFa(result.retainedPurchasingPowerPercent)} حفظ شده)")
        sb.appendLine("دوره دوبرابر شدن قیمت‌ها: ${formatDoublingYearsFa(result.priceDoublingYears)}")
        return sb.toString().trim()
    }
}
