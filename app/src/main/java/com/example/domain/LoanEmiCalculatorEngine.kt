package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Duration input mode supported by the standalone EMI calculator.
 */
enum class EmiDurationUnit(val labelFa: String) {
    MONTHS("ماه"),
    YEARS("سال")
}

/**
 * Quick loan rate & duration presets reflecting common Iranian financing structures.
 */
data class EmiLoanPreset(
    val id: String,
    val labelFa: String,
    val annualInterestRatePercent: Double,
    val durationMonths: Int
)

/**
 * Single monthly installment entry in the amortization schedule.
 */
data class EmiAmortizationRow(
    val monthIndex: Int,
    val dueDateJalali: String,
    val dueDateShortFa: String,
    val openingBalanceToman: Long,
    val emiPaymentToman: Long,
    val principalComponentToman: Long,
    val interestComponentToman: Long,
    val closingBalanceToman: Long,
    val cumulativePrincipalToman: Long,
    val cumulativeInterestToman: Long
) {
    val principalRatio: Float
        get() = if (emiPaymentToman <= 0L) 0f else (principalComponentToman.toFloat() / emiPaymentToman.toFloat()).coerceIn(0f, 1f)
}

/**
 * Yearly rollup aggregating monthly principal/interest payments for quick visual scanning.
 */
data class EmiYearlySummary(
    val yearIndex: Int,
    val monthsCovered: Int,
    val totalPaymentToman: Long,
    val principalPaidToman: Long,
    val interestPaidToman: Long,
    val endingBalanceToman: Long
) {
    val principalShareRatio: Float
        get() = if (totalPaymentToman <= 0L) 0f else (principalPaidToman.toFloat() / totalPaymentToman.toFloat()).coerceIn(0f, 1f)
}

/**
 * Complete output of the Equated Monthly Installment (EMI) calculation engine.
 */
data class LoanEmiResult(
    val principalToman: Long,
    val annualInterestRatePercent: Double,
    val durationMonths: Int,
    val monthlyEmiToman: Long,
    val exactMonthlyEmi: Double,
    val totalPayableToman: Long,
    val totalInterestToman: Long,
    val principalSharePercent: Double,
    val interestSharePercent: Double,
    val effectiveInterestCostPercent: Double,
    val firstMonthPrincipalToman: Long,
    val firstMonthInterestToman: Long,
    val startDateJalali: String,
    val payoffDateJalali: String,
    val payoffMonthYearFa: String,
    val schedule: List<EmiAmortizationRow>,
    val yearlySummaries: List<EmiYearlySummary>
) {
    val isValid: Boolean
        get() = principalToman > 0L && durationMonths > 0
}

/**
 * Pure-JVM Equated Monthly Installment (EMI) mathematical engine.
 *
 * Implements the standard reducing-balance annuity formula:
 *   EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)
 * where P is principal, r = annualRate / (12 * 100), and n is total monthly installments.
 * Handles 0% interest loans cleanly and enforces exact principal conservation across
 * the amortization schedule (final installment absorbs integer rounding dust).
 */
object LoanEmiCalculatorEngine {

    const val MIN_DURATION_MONTHS = 1
    const val MAX_DURATION_MONTHS = 360
    const val MAX_ANNUAL_RATE_PERCENT = 100.0

    val defaultPresets: List<EmiLoanPreset> = listOf(
        EmiLoanPreset(
            id = "qarz_4",
            labelFa = "قرض‌الحسنه ۴٪",
            annualInterestRatePercent = 4.0,
            durationMonths = 36
        ),
        EmiLoanPreset(
            id = "bank_18",
            labelFa = "بانکی ۱۸٪",
            annualInterestRatePercent = 18.0,
            durationMonths = 36
        ),
        EmiLoanPreset(
            id = "facility_23",
            labelFa = "تسهیلات ۲۳٪",
            annualInterestRatePercent = 23.0,
            durationMonths = 48
        ),
        EmiLoanPreset(
            id = "bnpl_30",
            labelFa = "خرید اقساطی ۳۰٪",
            annualInterestRatePercent = 30.0,
            durationMonths = 24
        )
    )

    fun toMonths(value: Int, unit: EmiDurationUnit): Int {
        val raw = when (unit) {
            EmiDurationUnit.MONTHS -> value
            EmiDurationUnit.YEARS -> value * 12
        }
        return raw.coerceIn(MIN_DURATION_MONTHS, MAX_DURATION_MONTHS)
    }

    fun calculate(
        principalToman: Long,
        annualInterestRatePercent: Double,
        durationMonths: Int,
        startDateJalali: String = JalaliCalendarEngine.todayJalali()
    ): LoanEmiResult {
        val safePrincipal = principalToman.coerceAtLeast(0L)
        val safeRate = if (annualInterestRatePercent.isFinite()) {
            annualInterestRatePercent.coerceIn(0.0, MAX_ANNUAL_RATE_PERCENT)
        } else {
            0.0
        }
        val safeMonths = durationMonths.coerceIn(MIN_DURATION_MONTHS, MAX_DURATION_MONTHS)

        val normalizedStart = JalaliCalendarEngine.normalizeJalaliDate(startDateJalali)
        val payoffDate = JalaliCalendarEngine.addJalaliMonths(normalizedStart, safeMonths)
        val payoffParsed = JalaliCalendarEngine.parseJalali(payoffDate)
        val payoffMonthYearFa = JalaliCalendarEngine.formatJalaliMonthYear(payoffParsed.year, payoffParsed.month)

        if (safePrincipal == 0L) {
            return LoanEmiResult(
                principalToman = 0L,
                annualInterestRatePercent = safeRate,
                durationMonths = safeMonths,
                monthlyEmiToman = 0L,
                exactMonthlyEmi = 0.0,
                totalPayableToman = 0L,
                totalInterestToman = 0L,
                principalSharePercent = 100.0,
                interestSharePercent = 0.0,
                effectiveInterestCostPercent = 0.0,
                firstMonthPrincipalToman = 0L,
                firstMonthInterestToman = 0L,
                startDateJalali = normalizedStart,
                payoffDateJalali = payoffDate,
                payoffMonthYearFa = payoffMonthYearFa,
                schedule = emptyList(),
                yearlySummaries = emptyList()
            )
        }

        val monthlyRate = safeRate / 1200.0
        val exactEmi = if (monthlyRate == 0.0) {
            safePrincipal.toDouble() / safeMonths.toDouble()
        } else {
            val growthFactor = (1.0 + monthlyRate).pow(safeMonths.toDouble())
            safePrincipal.toDouble() * monthlyRate * growthFactor / (growthFactor - 1.0)
        }
        val roundedEmi = exactEmi.roundToLong().coerceAtLeast(1L)

        val rows = ArrayList<EmiAmortizationRow>(safeMonths)
        var remainingBalance = safePrincipal
        var cumulativePrincipal = 0L
        var cumulativeInterest = 0L

        for (month in 1..safeMonths) {
            val opening = remainingBalance
            val dueDate = JalaliCalendarEngine.addJalaliMonths(normalizedStart, month)
            val dueShortFa = JalaliCalendarEngine.formatJalaliShortText(dueDate)

            val interestForMonth = if (monthlyRate == 0.0) {
                0L
            } else {
                (opening.toDouble() * monthlyRate).roundToLong().coerceAtLeast(0L)
            }

            val principalForMonth: Long
            val paymentForMonth: Long

            if (month == safeMonths || remainingBalance <= 0L) {
                principalForMonth = opening
                paymentForMonth = principalForMonth + interestForMonth
            } else {
                val tentativePrincipal = (roundedEmi - interestForMonth).coerceAtLeast(0L)
                principalForMonth = tentativePrincipal.coerceAtMost(opening)
                paymentForMonth = principalForMonth + interestForMonth
            }

            remainingBalance = (opening - principalForMonth).coerceAtLeast(0L)
            cumulativePrincipal += principalForMonth
            cumulativeInterest += interestForMonth

            rows += EmiAmortizationRow(
                monthIndex = month,
                dueDateJalali = dueDate,
                dueDateShortFa = dueShortFa,
                openingBalanceToman = opening,
                emiPaymentToman = paymentForMonth,
                principalComponentToman = principalForMonth,
                interestComponentToman = interestForMonth,
                closingBalanceToman = remainingBalance,
                cumulativePrincipalToman = cumulativePrincipal,
                cumulativeInterestToman = cumulativeInterest
            )
        }

        val totalInterest = cumulativeInterest
        val totalPayable = safePrincipal + totalInterest
        val principalSharePct = if (totalPayable > 0L) {
            (safePrincipal.toDouble() / totalPayable.toDouble()) * 100.0
        } else {
            100.0
        }
        val interestSharePct = (100.0 - principalSharePct).coerceIn(0.0, 100.0)
        val effectiveInterestCostPct = (totalInterest.toDouble() / safePrincipal.toDouble()) * 100.0

        val yearlySummaries = rows.chunked(12).mapIndexed { index, yearRows ->
            EmiYearlySummary(
                yearIndex = index + 1,
                monthsCovered = yearRows.size,
                totalPaymentToman = yearRows.sumOf { it.emiPaymentToman },
                principalPaidToman = yearRows.sumOf { it.principalComponentToman },
                interestPaidToman = yearRows.sumOf { it.interestComponentToman },
                endingBalanceToman = yearRows.last().closingBalanceToman
            )
        }

        val firstRow = rows.firstOrNull()

        return LoanEmiResult(
            principalToman = safePrincipal,
            annualInterestRatePercent = safeRate,
            durationMonths = safeMonths,
            monthlyEmiToman = roundedEmi,
            exactMonthlyEmi = exactEmi,
            totalPayableToman = totalPayable,
            totalInterestToman = totalInterest,
            principalSharePercent = principalSharePct,
            interestSharePercent = interestSharePct,
            effectiveInterestCostPercent = effectiveInterestCostPct,
            firstMonthPrincipalToman = firstRow?.principalComponentToman ?: 0L,
            firstMonthInterestToman = firstRow?.interestComponentToman ?: 0L,
            startDateJalali = normalizedStart,
            payoffDateJalali = payoffDate,
            payoffMonthYearFa = payoffMonthYearFa,
            schedule = rows,
            yearlySummaries = yearlySummaries
        )
    }

    fun formatPercentFa(percent: Double, decimals: Int = 1): String {
        val pattern = "%.${decimals.coerceIn(0, 2)}f"
        val raw = String.format(Locale.US, pattern, percent)
            .trimEnd('0')
            .trimEnd('.')
        return "${PersianCurrencyEngine.toPersianDigits(raw)}٪"
    }

    fun formatDurationFa(durationMonths: Int): String {
        val safe = durationMonths.coerceAtLeast(1)
        val years = safe / 12
        val remMonths = safe % 12
        return when {
            years == 0 -> "${PersianCurrencyEngine.toPersianDigits(safe.toString())} ماه"
            remMonths == 0 -> "${PersianCurrencyEngine.toPersianDigits(years.toString())} سال (${PersianCurrencyEngine.toPersianDigits(safe.toString())} قسط)"
            else -> "${PersianCurrencyEngine.toPersianDigits(years.toString())} سال و ${PersianCurrencyEngine.toPersianDigits(remMonths.toString())} ماه"
        }
    }

    fun formatShareSummary(
        result: LoanEmiResult,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): String = buildString {
        appendLine("محاسبه قسط ماهانه وام (EMI) — ترازینو")
        appendLine("مبلغ اصل وام: ${PersianCurrencyEngine.formatAmount(result.principalToman, currencyUnit, includeUnit = true)}")
        appendLine("نرخ سود سالانه: ${formatPercentFa(result.annualInterestRatePercent)}")
        appendLine("مدت بازپرداخت: ${formatDurationFa(result.durationMonths)}")
        appendLine("قسط ماهانه (EMI): ${PersianCurrencyEngine.formatAmount(result.monthlyEmiToman, currencyUnit, includeUnit = true)}")
        appendLine("مجموع سود پرداختی: ${PersianCurrencyEngine.formatAmount(result.totalInterestToman, currencyUnit, includeUnit = true)}")
        appendLine("کل مبلغ بازپرداخت: ${PersianCurrencyEngine.formatAmount(result.totalPayableToman, currencyUnit, includeUnit = true)}")
        append("تسویه نهایی: ${result.payoffMonthYearFa}")
    }
}
