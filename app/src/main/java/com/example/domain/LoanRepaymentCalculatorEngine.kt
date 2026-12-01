package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

enum class LoanDurationUnit(val labelFa: String) {
    MONTHS("ماه"),
    YEARS("سال")
}

enum class LoanInterestCalculationMode(val labelFa: String, val subtitleFa: String) {
    REDUCING_BALANCE_ANNUITY(
        labelFa = "فرمول بانکی (کاهش مانده)",
        subtitleFa = "سود ماهانه بر اساس مانده اصل بدهی محاسبه می‌شود"
    ),
    FLAT_SIMPLE_INTEREST(
        labelFa = "سود ثابت سالانه (قرض‌الحسنه/بازاری)",
        subtitleFa = "کارمزد یا سود سالانه روی کل مبلغ اصل وام محاسبه می‌شود"
    )
}

data class LoanScheduleRow(
    val monthNumber: Int,
    val dueDateJalali: String,
    val monthlyPaymentToman: Long,
    val principalPartToman: Long,
    val interestPartToman: Long,
    val remainingBalanceToman: Long,
    val cumulativeInterestPaidToman: Long = 0L,
    val cumulativePrincipalPaidToman: Long = 0L
)

data class LoanRepaymentSummary(
    val isValid: Boolean,
    val validationErrorFa: String? = null,
    val principalAmountToman: Long = 0L,
    val annualInterestRatePercent: Double = 0.0,
    val totalMonths: Int = 0,
    val calculationMode: LoanInterestCalculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY,
    val startDateJalali: String = "",
    val monthlyRepaymentToman: Long = 0L,
    val totalRepaymentToman: Long = 0L,
    val totalInterestToman: Long = 0L,
    val averageMonthlyInterestToman: Long = 0L,
    val dailyInterestCostToman: Long = 0L,
    val interestToPrincipalPercent: Double = 0.0,
    val principalShareRatio: Float = 1f,
    val firstMonthPrincipalToman: Long = 0L,
    val firstMonthInterestToman: Long = 0L,
    val estimatedPayoffDateJalali: String = "",
    val schedule: List<LoanScheduleRow> = emptyList()
)

/**
 * Pure domain loan interest & repayment calculator supporting:
 * 1. Standard amortized reducing-balance bank installments (`REDUCING_BALANCE_ANNUITY`)
 * 2. Flat / simple annual interest & Qarz-al-Hasaneh fee loans (`FLAT_SIMPLE_INTEREST`)
 * 3. Zero-interest (0%) loans, with exact Persian (Jalali) monthly payment schedules.
 */
object LoanRepaymentCalculatorEngine {

    const val MAX_PRINCIPAL_TOMAN = 100_000_000_000L // 100 billion Toman cap
    const val MAX_ANNUAL_RATE_PERCENT = 100.0
    const val MAX_DURATION_MONTHS = 360

    fun calculate(
        principalAmountToman: Long,
        annualInterestRatePercent: Double,
        durationValue: Int,
        durationUnit: LoanDurationUnit = LoanDurationUnit.MONTHS,
        startDateJalali: String = JalaliCalendarEngine.todayJalali(),
        calculationMode: LoanInterestCalculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
    ): LoanRepaymentSummary {
        if (principalAmountToman <= 0L) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "لطفاً مبلغ اصل وام را بزرگ‌تر از صفر وارد کنید."
            )
        }
        if (principalAmountToman > MAX_PRINCIPAL_TOMAN) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "مبلغ واردشده بیش از سقف مجاز محاسبه‌گر است."
            )
        }
        if (annualInterestRatePercent.isNaN() || annualInterestRatePercent < 0.0 || annualInterestRatePercent > MAX_ANNUAL_RATE_PERCENT) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "نرخ سود سالانه باید بین ۰ تا ۱۰۰ درصد باشد."
            )
        }
        val totalMonths = when (durationUnit) {
            LoanDurationUnit.MONTHS -> durationValue
            LoanDurationUnit.YEARS -> durationValue * 12
        }
        if (totalMonths !in 1..MAX_DURATION_MONTHS) {
            return LoanRepaymentSummary(
                isValid = false,
                validationErrorFa = "مدت بازپرداخت باید بین ۱ تا ۳۶۰ ماه (حداکثر ۳۰ سال) باشد."
            )
        }

        val normalizedStart = JalaliCalendarEngine.normalizeJalaliDate(startDateJalali)
        val anchorDay = JalaliCalendarEngine.parseJalali(normalizedStart).day

        val scheduleRows = ArrayList<LoanScheduleRow>(totalMonths)
        var totalPaidAccum = 0L
        var totalInterestAccum = 0L
        var totalPrincipalAccum = 0L
        val monthlyPaymentRounded: Long

        if (annualInterestRatePercent <= 1e-6) {
            // 0% interest loan
            val basePrincipal = principalAmountToman / totalMonths
            val remainder = principalAmountToman % totalMonths
            var remaining = principalAmountToman
            monthlyPaymentRounded = basePrincipal.coerceAtLeast(1L)

            for (m in 1..totalMonths) {
                val isLastMonth = m == totalMonths
                val principalToman = if (isLastMonth) basePrincipal + remainder else basePrincipal
                val paymentToman = principalToman
                remaining = (remaining - principalToman).coerceAtLeast(0L)

                totalPaidAccum += paymentToman
                totalPrincipalAccum += principalToman

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = principalToman,
                        interestPartToman = 0L,
                        remainingBalanceToman = remaining,
                        cumulativeInterestPaidToman = 0L,
                        cumulativePrincipalPaidToman = totalPrincipalAccum
                    )
                )
            }
        } else if (calculationMode == LoanInterestCalculationMode.FLAT_SIMPLE_INTEREST) {
            // Flat / simple interest across loan duration: Total Interest = P * (R / 100) * (months / 12)
            val rawTotalInterest = (principalAmountToman.toDouble() * (annualInterestRatePercent / 100.0) * (totalMonths.toDouble() / 12.0))
                .roundToLong()
                .coerceAtLeast(0L)
            val basePrincipal = principalAmountToman / totalMonths
            val principalRemainder = principalAmountToman % totalMonths
            val baseInterest = rawTotalInterest / totalMonths
            val interestRemainder = rawTotalInterest % totalMonths
            var remaining = principalAmountToman
            monthlyPaymentRounded = (basePrincipal + baseInterest).coerceAtLeast(1L)

            for (m in 1..totalMonths) {
                val isLastMonth = m == totalMonths
                val principalToman = if (isLastMonth) basePrincipal + principalRemainder else basePrincipal
                val interestToman = if (isLastMonth) baseInterest + interestRemainder else baseInterest
                val paymentToman = principalToman + interestToman
                remaining = (remaining - principalToman).coerceAtLeast(0L)

                totalPaidAccum += paymentToman
                totalInterestAccum += interestToman
                totalPrincipalAccum += principalToman

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = principalToman,
                        interestPartToman = interestToman,
                        remainingBalanceToman = remaining,
                        cumulativeInterestPaidToman = totalInterestAccum,
                        cumulativePrincipalPaidToman = totalPrincipalAccum
                    )
                )
            }
        } else {
            // Standard Reducing-Balance Compound Annuity
            val monthlyRate = (annualInterestRatePercent / 100.0) / 12.0
            val factor = (1.0 + monthlyRate).pow(totalMonths)
            val exactMonthlyPayment = principalAmountToman.toDouble() * (monthlyRate * factor) / (factor - 1.0)
            monthlyPaymentRounded = exactMonthlyPayment.roundToLong().coerceAtLeast(1L)

            var remaining = principalAmountToman.toDouble()

            for (m in 1..totalMonths) {
                val interestDouble = remaining * monthlyRate
                val interestToman = interestDouble.roundToLong().coerceAtLeast(0L)
                val isLastMonth = m == totalMonths

                val principalToman: Long
                val paymentToman: Long
                if (isLastMonth) {
                    principalToman = remaining.roundToLong().coerceAtLeast(0L)
                    paymentToman = principalToman + interestToman
                    remaining = 0.0
                } else {
                    val rawPrincipal = (monthlyPaymentRounded - interestToman).coerceAtLeast(0L)
                    principalToman = rawPrincipal.coerceAtMost(remaining.roundToLong())
                    paymentToman = principalToman + interestToman
                    remaining = (remaining - principalToman.toDouble()).coerceAtLeast(0.0)
                }

                totalPaidAccum += paymentToman
                totalInterestAccum += interestToman
                totalPrincipalAccum += principalToman

                val dueDate = JalaliCalendarEngine.addJalaliMonths(
                    jalaliDateStr = normalizedStart,
                    monthsToAdd = m,
                    anchorDay = anchorDay
                )
                scheduleRows.add(
                    LoanScheduleRow(
                        monthNumber = m,
                        dueDateJalali = dueDate,
                        monthlyPaymentToman = paymentToman,
                        principalPartToman = principalToman,
                        interestPartToman = interestToman,
                        remainingBalanceToman = remaining.roundToLong().coerceAtLeast(0L),
                        cumulativeInterestPaidToman = totalInterestAccum,
                        cumulativePrincipalPaidToman = totalPrincipalAccum
                    )
                )
            }
        }

        val totalRepayment = totalPaidAccum.coerceAtLeast(principalAmountToman)
        val totalInterest = (totalRepayment - principalAmountToman).coerceAtLeast(0L)
        val avgMonthlyInterest = if (totalMonths > 0) (totalInterest / totalMonths) else 0L
        val dailyInterestCost = if (totalMonths > 0) (totalInterest / (totalMonths * 30L).coerceAtLeast(1L)) else 0L
        val principalShare = if (totalRepayment > 0L) {
            (principalAmountToman.toDouble() / totalRepayment.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }
        val interestRatioPct = if (principalAmountToman > 0L) {
            (totalInterest.toDouble() / principalAmountToman.toDouble()) * 100.0
        } else {
            0.0
        }
        val firstRow = scheduleRows.firstOrNull()
        val lastRow = scheduleRows.lastOrNull()

        return LoanRepaymentSummary(
            isValid = true,
            validationErrorFa = null,
            principalAmountToman = principalAmountToman,
            annualInterestRatePercent = annualInterestRatePercent,
            totalMonths = totalMonths,
            calculationMode = calculationMode,
            startDateJalali = normalizedStart,
            monthlyRepaymentToman = monthlyPaymentRounded,
            totalRepaymentToman = totalRepayment,
            totalInterestToman = totalInterest,
            averageMonthlyInterestToman = avgMonthlyInterest,
            dailyInterestCostToman = dailyInterestCost,
            interestToPrincipalPercent = interestRatioPct,
            principalShareRatio = principalShare,
            firstMonthPrincipalToman = firstRow?.principalPartToman ?: 0L,
            firstMonthInterestToman = firstRow?.interestPartToman ?: 0L,
            estimatedPayoffDateJalali = lastRow?.dueDateJalali ?: normalizedStart,
            schedule = scheduleRows
        )
    }

    /**
     * Formats the calculated loan interest summary and monthly payment schedule into a clean Persian shareable report.
     */
    fun formatScheduleSummaryForShare(
        summary: LoanRepaymentSummary,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): String {
        if (!summary.isValid) return ""
        val sb = StringBuilder()
        val rateFa = PersianCurrencyEngine.toPersianDigits(
            if (summary.annualInterestRatePercent % 1.0 == 0.0) {
                summary.annualInterestRatePercent.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", summary.annualInterestRatePercent)
            }
        )
        val monthsFa = PersianCurrencyEngine.toPersianDigits(summary.totalMonths.toString())
        val surchargeFa = PersianCurrencyEngine.toPersianDigits(
            String.format(Locale.US, "%.1f", summary.interestToPrincipalPercent)
        )

        sb.appendLine("📊 گزارش محاسبه سود و جدول اقساط وام — ترازینو")
        sb.appendLine("────────────────────────────")
        sb.appendLine("• مبلغ اصل وام: ${PersianCurrencyEngine.formatAmount(summary.principalAmountToman, currencyUnit)}")
        sb.appendLine("• نرخ سود سالانه: $rateFa٪ (${summary.calculationMode.labelFa})")
        sb.appendLine("• مدت بازپرداخت: $monthsFa ماه")
        sb.appendLine("• مبلغ هر قسط ماهانه: ${PersianCurrencyEngine.formatAmount(summary.monthlyRepaymentToman, currencyUnit)}")
        sb.appendLine("• کل سود پرداختی: ${PersianCurrencyEngine.formatAmount(summary.totalInterestToman, currencyUnit)} ($surchargeFa٪ اصل وام)")
        sb.appendLine("• جمع کل بازپرداخت: ${PersianCurrencyEngine.formatAmount(summary.totalRepaymentToman, currencyUnit)}")
        sb.appendLine("• تاریخ تسویه نهایی: ${JalaliCalendarEngine.formatJalaliShortText(summary.estimatedPayoffDateJalali)}")
        sb.appendLine("────────────────────────────")
        sb.appendLine("📅 جدول زمان‌بندی پرداخت ماهانه:")
        summary.schedule.forEach { row ->
            val mFa = PersianCurrencyEngine.toPersianDigits(row.monthNumber.toString())
            sb.appendLine(
                "قسط $mFa (${row.dueDateJalali}): قسط ${PersianCurrencyEngine.formatAmount(row.monthlyPaymentToman, currencyUnit)} | " +
                    "اصل: ${PersianCurrencyEngine.formatAmount(row.principalPartToman, currencyUnit)} | " +
                    "سود: ${PersianCurrencyEngine.formatAmount(row.interestPartToman, currencyUnit)} | " +
                    "مانده: ${PersianCurrencyEngine.formatAmount(row.remainingBalanceToman, currencyUnit)}"
            )
        }
        return sb.toString().trim()
    }

    /**
     * Generates a UTF-8 CSV table of the monthly payment schedule for financial auditing.
     */
    fun exportScheduleToCsvText(summary: LoanRepaymentSummary): String {
        if (!summary.isValid) return ""
        val sb = StringBuilder()
        sb.appendLine("شماره قسط,تاریخ سررسید شمسی,مبلغ قسط (تومان),سهم اصل (تومان),سهم سود (تومان),سود تجمعی پرداختی (تومان),مانده اصل وام (تومان)")
        summary.schedule.forEach { row ->
            sb.appendLine(
                "${row.monthNumber},${row.dueDateJalali},${row.monthlyPaymentToman},${row.principalPartToman},${row.interestPartToman},${row.cumulativeInterestPaidToman},${row.remainingBalanceToman}"
            )
        }
        return sb.toString().trim()
    }
}
