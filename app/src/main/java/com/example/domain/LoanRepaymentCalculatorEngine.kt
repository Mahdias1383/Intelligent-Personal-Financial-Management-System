package com.example.domain

import com.example.core.JalaliCalendarEngine
import kotlin.math.pow
import kotlin.math.roundToLong

enum class LoanDurationUnit(val labelFa: String) {
    MONTHS("ماه"),
    YEARS("سال")
}

data class LoanScheduleRow(
    val monthNumber: Int,
    val dueDateJalali: String,
    val monthlyPaymentToman: Long,
    val principalPartToman: Long,
    val interestPartToman: Long,
    val remainingBalanceToman: Long
)

data class LoanRepaymentSummary(
    val isValid: Boolean,
    val validationErrorFa: String? = null,
    val principalAmountToman: Long = 0L,
    val annualInterestRatePercent: Double = 0.0,
    val totalMonths: Int = 0,
    val monthlyRepaymentToman: Long = 0L,
    val totalRepaymentToman: Long = 0L,
    val totalInterestToman: Long = 0L,
    val interestToPrincipalPercent: Double = 0.0,
    val principalShareRatio: Float = 1f,
    val firstMonthPrincipalToman: Long = 0L,
    val firstMonthInterestToman: Long = 0L,
    val estimatedPayoffDateJalali: String = "",
    val schedule: List<LoanScheduleRow> = emptyList()
)

/**
 * Pure domain loan repayment calculator supporting standard amortized monthly installments
 * as well as 0% interest (Qarz-al-Hasanah) Iranian bank loans, with Persian (Jalali) payoff dates.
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
        startDateJalali: String = JalaliCalendarEngine.todayJalali()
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

        val monthlyRate = (annualInterestRatePercent / 100.0) / 12.0
        val exactMonthlyPayment: Double = if (monthlyRate == 0.0) {
            principalAmountToman.toDouble() / totalMonths.toDouble()
        } else {
            val factor = (1.0 + monthlyRate).pow(totalMonths)
            principalAmountToman.toDouble() * (monthlyRate * factor) / (factor - 1.0)
        }

        val monthlyPaymentRounded = exactMonthlyPayment.roundToLong().coerceAtLeast(1L)
        val normalizedStart = JalaliCalendarEngine.normalizeJalaliDate(startDateJalali)
        val anchorDay = JalaliCalendarEngine.parseJalali(normalizedStart).day

        var remaining = principalAmountToman.toDouble()
        var totalPaidAccum = 0L
        var totalInterestAccum = 0L
        val scheduleRows = ArrayList<LoanScheduleRow>(totalMonths)

        for (m in 1..totalMonths) {
            val interestDouble = if (monthlyRate == 0.0) 0.0 else remaining * monthlyRate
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
                    remainingBalanceToman = remaining.roundToLong().coerceAtLeast(0L)
                )
            )
        }

        val totalRepayment = totalPaidAccum.coerceAtLeast(principalAmountToman)
        val totalInterest = (totalRepayment - principalAmountToman).coerceAtLeast(0L)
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
            monthlyRepaymentToman = monthlyPaymentRounded,
            totalRepaymentToman = totalRepayment,
            totalInterestToman = totalInterest,
            interestToPrincipalPercent = interestRatioPct,
            principalShareRatio = principalShare,
            firstMonthPrincipalToman = firstRow?.principalPartToman ?: 0L,
            firstMonthInterestToman = firstRow?.interestPartToman ?: 0L,
            estimatedPayoffDateJalali = lastRow?.dueDateJalali ?: normalizedStart,
            schedule = scheduleRows
        )
    }
}
