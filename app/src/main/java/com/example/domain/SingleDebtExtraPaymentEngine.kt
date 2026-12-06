package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Input parameters for calculating time & interest savings from paying a fixed extra monthly
 * amount above the minimum monthly payment on a single specific debt.
 */
data class SingleDebtExtraPaymentInput(
    val debtName: String,
    val principalBalanceToman: Long,
    val annualInterestRatePercent: Double,
    val minimumMonthlyPaymentToman: Long,
    val extraMonthlyPaymentToman: Long,
    val startDateJalali: String = JalaliCalendarEngine.todayJalali()
)

/**
 * Single month row in the amortization schedule of a single debt.
 */
data class SingleDebtAmortizationRow(
    val monthIndex: Int,
    val dateJalali: String,
    val monthLabelFa: String,
    val startingBalanceToman: Long,
    val interestPaidToman: Long,
    val principalPaidToman: Long,
    val extraPrincipalAppliedToman: Long,
    val totalPaymentToman: Long,
    val endingBalanceToman: Long,
    val cumulativeInterestToman: Long
)

/**
 * Complete payoff projection for either the baseline (minimum-only) or accelerated (minimum + extra) plan.
 */
data class SingleDebtPayoffPlan(
    val monthlyPaymentToman: Long,
    val monthsToPayoff: Int,
    val payoffDateJalali: String,
    val payoffMonthLabelFa: String,
    val totalInterestPaidToman: Long,
    val totalAmountPaidToman: Long,
    val firstMonthInterestToman: Long,
    val reachedSimulationCap: Boolean,
    val isNegativeAmortization: Boolean,
    val schedule: List<SingleDebtAmortizationRow>
)

/**
 * Pre-calculated comparison row for the interactive "What-If" extra monthly payment sensitivity ladder.
 */
data class ExtraPaymentTierComparison(
    val extraMonthlyPaymentToman: Long,
    val monthsToPayoff: Int,
    val monthsSaved: Int,
    val interestSavedToman: Long,
    val interestReductionPercent: Int,
    val payoffMonthLabelFa: String,
    val breaksDebtTrap: Boolean
)

/**
 * Side-by-side time & interest savings report for a single debt when adding a fixed extra
 * monthly payment on top of its minimum payment.
 */
data class SingleDebtExtraPaymentReport(
    val input: SingleDebtExtraPaymentInput,
    val baseline: SingleDebtPayoffPlan,
    val accelerated: SingleDebtPayoffPlan,
    val monthsSaved: Int,
    val yearsSavedPart: Int,
    val remainingMonthsSavedPart: Int,
    val timeSavedLabelFa: String,
    val interestSavedToman: Long,
    val interestReductionPercent: Int,
    val totalPaymentReductionToman: Long,
    val minimumBreakEvenPaymentToman: Long,
    val breaksNegativeAmortizationTrap: Boolean,
    val extraPaymentSensitivityLadder: List<ExtraPaymentTierComparison>,
    val summaryHeadlineFa: String,
    val summaryDetailFa: String
)

/**
 * Pure-JVM amortization & savings calculation engine for paying an extra fixed monthly amount
 * above the minimum payment on one specific debt.
 *
 * Uses exact monthly compounding (`monthlyRate = (APR / 100) / 12`), caps final-month payment to
 * exact remaining principal + interest, detects negative amortization traps, and generates a
 * Jalali-dated month-by-month amortization schedule plus an extra-payment sensitivity ladder.
 */
object SingleDebtExtraPaymentEngine {

    const val MAX_SIMULATION_MONTHS = 600 // 50 years cap
    const val MAX_BALANCE_TOMAN = 500_000_000_000L

    fun calculate(input: SingleDebtExtraPaymentInput): SingleDebtExtraPaymentReport {
        val safeBalance = input.principalBalanceToman.coerceIn(0L, MAX_BALANCE_TOMAN)
        val safeApr = input.annualInterestRatePercent.coerceIn(0.0, 200.0)
        val safeMin = input.minimumMonthlyPaymentToman.coerceAtLeast(0L)
        val safeExtra = input.extraMonthlyPaymentToman.coerceAtLeast(0L)
        val normalizedInput = input.copy(
            principalBalanceToman = safeBalance,
            annualInterestRatePercent = safeApr,
            minimumMonthlyPaymentToman = safeMin,
            extraMonthlyPaymentToman = safeExtra
        )

        val monthlyRate = (safeApr / 100.0) / 12.0
        val firstMonthInterest = (safeBalance.toDouble() * monthlyRate).roundToLong()
        val breakEvenMinPayment = if (safeBalance <= 0L) {
            0L
        } else if (monthlyRate <= 0.0) {
            1L
        } else {
            floor(safeBalance.toDouble() * monthlyRate).toLong() + 1L
        }

        val baseline = simulatePlan(
            principalBalanceToman = safeBalance,
            annualInterestRatePercent = safeApr,
            minimumMonthlyPaymentToman = safeMin,
            extraMonthlyPaymentToman = 0L,
            startDateJalali = normalizedInput.startDateJalali
        )

        val accelerated = simulatePlan(
            principalBalanceToman = safeBalance,
            annualInterestRatePercent = safeApr,
            minimumMonthlyPaymentToman = safeMin,
            extraMonthlyPaymentToman = safeExtra,
            startDateJalali = normalizedInput.startDateJalali
        )

        val breaksTrap = baseline.isNegativeAmortization && !accelerated.isNegativeAmortization && !accelerated.reachedSimulationCap

        val monthsSaved = if (baseline.isNegativeAmortization && accelerated.isNegativeAmortization) {
            0
        } else {
            (baseline.monthsToPayoff - accelerated.monthsToPayoff).coerceAtLeast(0)
        }
        val yearsSavedPart = monthsSaved / 12
        val remMonthsSavedPart = monthsSaved % 12
        val timeSavedLabel = formatDurationFa(monthsSaved)

        val interestSaved = if (baseline.isNegativeAmortization && accelerated.isNegativeAmortization) {
            0L
        } else {
            (baseline.totalInterestPaidToman - accelerated.totalInterestPaidToman).coerceAtLeast(0L)
        }

        val interestReductionPct = if (baseline.totalInterestPaidToman > 0L && interestSaved > 0L) {
            ((interestSaved.toDouble() / baseline.totalInterestPaidToman.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        val totalPaymentReduction = (baseline.totalAmountPaidToman - accelerated.totalAmountPaidToman).coerceAtLeast(0L)

        // Build 4-tier Extra Payment Sensitivity Ladder dynamically scaled to debt size / minimum payment
        val tierAmounts = buildSensitivityTiers(
            balanceToman = safeBalance,
            minimumPaymentToman = safeMin,
            currentExtraToman = safeExtra
        )
        val ladder = tierAmounts.map { tierExtra ->
            val sim = simulatePlan(
                principalBalanceToman = safeBalance,
                annualInterestRatePercent = safeApr,
                minimumMonthlyPaymentToman = safeMin,
                extraMonthlyPaymentToman = tierExtra,
                startDateJalali = normalizedInput.startDateJalali
            )
            val tMonthsSaved = if (baseline.isNegativeAmortization && sim.isNegativeAmortization) {
                0
            } else {
                (baseline.monthsToPayoff - sim.monthsToPayoff).coerceAtLeast(0)
            }
            val tInterestSaved = if (baseline.isNegativeAmortization && sim.isNegativeAmortization) {
                0L
            } else {
                (baseline.totalInterestPaidToman - sim.totalInterestPaidToman).coerceAtLeast(0L)
            }
            val tInterestPct = if (baseline.totalInterestPaidToman > 0L && tInterestSaved > 0L) {
                ((tInterestSaved.toDouble() / baseline.totalInterestPaidToman.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }
            ExtraPaymentTierComparison(
                extraMonthlyPaymentToman = tierExtra,
                monthsToPayoff = sim.monthsToPayoff,
                monthsSaved = tMonthsSaved,
                interestSavedToman = tInterestSaved,
                interestReductionPercent = tInterestPct,
                payoffMonthLabelFa = sim.payoffMonthLabelFa,
                breaksDebtTrap = baseline.isNegativeAmortization && !sim.isNegativeAmortization && !sim.reachedSimulationCap
            )
        }

        val (headlineFa, detailFa) = when {
            safeBalance <= 0L ->
                "بدهی انتخاب‌شده کاملاً تسویه شده است" to
                    "مبلغ مانده بدهی را وارد کنید تا صرفه‌جویی زمان و سود محاسبه شود."
            accelerated.isNegativeAmortization ->
                "مجموع پرداخت ماهانه کمتر از سود ماه اول است" to
                    "برای شروع کاهش اصل بدهی، مجموع پرداخت ماهانه باید بیش از ${PersianCurrencyEngine.formatAmount(firstMonthInterest, com.example.core.CurrencyUnit.TOMAN, false)} باشد."
            breaksTrap ->
                "پرداخت مازاد شما بدهی را از تله سود نجات می‌دهد!" to
                    "با حداقل قسط فعلی بدهی کاهش نمی‌یافت، اما با پرداخت مازاد جدید در ${formatDurationFa(accelerated.monthsToPayoff)} (${accelerated.payoffMonthLabelFa}) تسویه می‌شود."
            safeExtra <= 0L ->
                "مبلغ ثابت مازاد ماهانه را وارد کنید" to
                    "با حداقل قسط فعلی، این بدهی در ${formatDurationFa(baseline.monthsToPayoff)} (${baseline.payoffMonthLabelFa}) تسویه می‌شود."
            monthsSaved > 0 && interestSaved > 0L ->
                "$timeSavedLabel زودتر تسویه می‌شود و ${PersianCurrencyEngine.toPersianDigits(interestReductionPct.toString())}٪ از سود حذف می‌گردد" to
                    "به‌جای ${baseline.payoffMonthLabelFa}، این بدهی در ${accelerated.payoffMonthLabelFa} به صفر می‌رسد."
            monthsSaved > 0 ->
                "$timeSavedLabel سریع‌تر از برنامه عادی تسویه می‌شود" to
                    "به‌جای ${baseline.payoffMonthLabelFa}، بدهی شما در ${accelerated.payoffMonthLabelFa} به پایان می‌رسد."
            else ->
                "بدهی در همان ماه اول یا با کاهش جزئی سود تسویه می‌شود" to
                    "تاریخ پایان بدهی: ${accelerated.payoffMonthLabelFa}"
        }

        return SingleDebtExtraPaymentReport(
            input = normalizedInput,
            baseline = baseline,
            accelerated = accelerated,
            monthsSaved = monthsSaved,
            yearsSavedPart = yearsSavedPart,
            remainingMonthsSavedPart = remMonthsSavedPart,
            timeSavedLabelFa = timeSavedLabel,
            interestSavedToman = interestSaved,
            interestReductionPercent = interestReductionPct,
            totalPaymentReductionToman = totalPaymentReduction,
            minimumBreakEvenPaymentToman = breakEvenMinPayment,
            breaksNegativeAmortizationTrap = breaksTrap,
            extraPaymentSensitivityLadder = ladder,
            summaryHeadlineFa = headlineFa,
            summaryDetailFa = detailFa
        )
    }

    fun simulatePlan(
        principalBalanceToman: Long,
        annualInterestRatePercent: Double,
        minimumMonthlyPaymentToman: Long,
        extraMonthlyPaymentToman: Long,
        startDateJalali: String
    ): SingleDebtPayoffPlan {
        val safeBalance = principalBalanceToman.coerceAtLeast(0L)
        val totalMonthlyPayment = (minimumMonthlyPaymentToman.coerceAtLeast(0L) + extraMonthlyPaymentToman.coerceAtLeast(0L))
        val monthlyRate = (annualInterestRatePercent.coerceAtLeast(0.0) / 100.0) / 12.0
        val firstMonthInterest = (safeBalance.toDouble() * monthlyRate).roundToLong()

        if (safeBalance == 0L) {
            val parsed = JalaliCalendarEngine.parseJalali(startDateJalali)
            return SingleDebtPayoffPlan(
                monthlyPaymentToman = totalMonthlyPayment,
                monthsToPayoff = 0,
                payoffDateJalali = startDateJalali,
                payoffMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsed.year, parsed.month),
                totalInterestPaidToman = 0L,
                totalAmountPaidToman = 0L,
                firstMonthInterestToman = 0L,
                reachedSimulationCap = false,
                isNegativeAmortization = false,
                schedule = emptyList()
            )
        }

        // Detect negative amortization (payment does not exceed monthly accrued interest, or payment is 0)
        val rawFirstInterestDouble = safeBalance.toDouble() * monthlyRate
        if (totalMonthlyPayment <= 0L || (monthlyRate > 0.0 && totalMonthlyPayment.toDouble() <= rawFirstInterestDouble + 0.01)) {
            val capDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, MAX_SIMULATION_MONTHS)
            val parsedCap = JalaliCalendarEngine.parseJalali(capDate)
            // Estimate cumulative interest up to cap for display transparency
            val approxCapInterest = (firstMonthInterest.toDouble() * MAX_SIMULATION_MONTHS.toDouble())
                .coerceAtMost(Long.MAX_VALUE.toDouble() / 4.0)
                .roundToLong()
            return SingleDebtPayoffPlan(
                monthlyPaymentToman = totalMonthlyPayment,
                monthsToPayoff = MAX_SIMULATION_MONTHS,
                payoffDateJalali = capDate,
                payoffMonthLabelFa = "بیش از ۵۰ سال (${JalaliCalendarEngine.formatJalaliMonthYear(parsedCap.year, parsedCap.month)})",
                totalInterestPaidToman = approxCapInterest,
                totalAmountPaidToman = safeBalance + approxCapInterest,
                firstMonthInterestToman = firstMonthInterest,
                reachedSimulationCap = true,
                isNegativeAmortization = true,
                schedule = emptyList()
            )
        }

        val schedule = mutableListOf<SingleDebtAmortizationRow>()
        var remainingLong = safeBalance
        var cumulativeInterest = 0L
        var totalPaid = 0L
        var monthIndex = 0

        while (remainingLong > 0L && monthIndex < MAX_SIMULATION_MONTHS) {
            monthIndex++
            val startBalLong = remainingLong
            val interestLong = (startBalLong.toDouble() * monthlyRate).roundToLong()
            val fullPayoffNeededLong = startBalLong + interestLong
            val actualPaymentLong = minOf(totalMonthlyPayment, fullPayoffNeededLong)
            val principalLong = (actualPaymentLong - interestLong).coerceIn(0L, startBalLong)
            val paymentLong = principalLong + interestLong
            val endBalLong = (startBalLong - principalLong).coerceAtLeast(0L)

            val baselinePrincipalPortion = (minimumMonthlyPaymentToman - interestLong).coerceAtLeast(0L)
            val extraApplied = if (extraMonthlyPaymentToman > 0L) {
                (principalLong - baselinePrincipalPortion).coerceIn(0L, extraMonthlyPaymentToman.coerceAtMost(principalLong))
            } else {
                0L
            }

            cumulativeInterest += interestLong
            totalPaid += paymentLong
            remainingLong = endBalLong

            val rowDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, monthIndex)
            val parsedRowDate = JalaliCalendarEngine.parseJalali(rowDate)
            schedule += SingleDebtAmortizationRow(
                monthIndex = monthIndex,
                dateJalali = rowDate,
                monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsedRowDate.year, parsedRowDate.month),
                startingBalanceToman = startBalLong,
                interestPaidToman = interestLong,
                principalPaidToman = principalLong,
                extraPrincipalAppliedToman = extraApplied,
                totalPaymentToman = paymentLong,
                endingBalanceToman = endBalLong,
                cumulativeInterestToman = cumulativeInterest
            )
        }

        val reachedCap = remainingLong > 0L
        val payoffDate = schedule.lastOrNull()?.dateJalali ?: startDateJalali
        val payoffMonthLabel = schedule.lastOrNull()?.monthLabelFa ?: run {
            val p = JalaliCalendarEngine.parseJalali(startDateJalali)
            JalaliCalendarEngine.formatJalaliMonthYear(p.year, p.month)
        }

        return SingleDebtPayoffPlan(
            monthlyPaymentToman = totalMonthlyPayment,
            monthsToPayoff = monthIndex,
            payoffDateJalali = payoffDate,
            payoffMonthLabelFa = payoffMonthLabel,
            totalInterestPaidToman = cumulativeInterest,
            totalAmountPaidToman = totalPaid,
            firstMonthInterestToman = firstMonthInterest,
            reachedSimulationCap = reachedCap,
            isNegativeAmortization = false,
            schedule = schedule
        )
    }

    fun validateInput(
        principalBalanceToman: Long,
        annualInterestRatePercent: Double,
        minimumMonthlyPaymentToman: Long,
        extraMonthlyPaymentToman: Long
    ): DebtInputValidationResult {
        if (principalBalanceToman <= 0L) {
            return DebtInputValidationResult(false, "مانده بدهی باید بزرگ‌تر از صفر باشد.")
        }
        if (principalBalanceToman > MAX_BALANCE_TOMAN) {
            return DebtInputValidationResult(false, "مبلغ مانده بدهی از سقف مجاز محاسبه بیشتر است.")
        }
        if (annualInterestRatePercent < 0.0 || annualInterestRatePercent > 200.0) {
            return DebtInputValidationResult(false, "نرخ سود سالانه باید بین ۰ تا ۲۰۰ درصد باشد.")
        }
        if (minimumMonthlyPaymentToman <= 0L) {
            return DebtInputValidationResult(false, "حداقل پرداخت ماهانه باید بزرگ‌تر از صفر باشد.")
        }
        if (extraMonthlyPaymentToman < 0L) {
            return DebtInputValidationResult(false, "مبلغ مازاد ماهانه نمی‌تواند منفی باشد.")
        }
        return DebtInputValidationResult(true, null)
    }

    fun formatDurationFa(months: Int): String {
        val safe = months.coerceAtLeast(0)
        if (safe == 0) return "۰ ماه"
        val years = safe / 12
        val remMonths = safe % 12
        val yearsFa = PersianCurrencyEngine.toPersianDigits(years.toString())
        val monthsFa = PersianCurrencyEngine.toPersianDigits(remMonths.toString())
        return when {
            years > 0 && remMonths > 0 -> "$yearsFa سال و $monthsFa ماه"
            years > 0 -> "$yearsFa سال"
            else -> "$monthsFa ماه"
        }
    }

    private fun buildSensitivityTiers(
        balanceToman: Long,
        minimumPaymentToman: Long,
        currentExtraToman: Long
    ): List<Long> {
        if (balanceToman <= 0L) return emptyList()
        val baseUnit = when {
            minimumPaymentToman >= 10_000_000L -> 2_000_000L
            minimumPaymentToman >= 4_000_000L -> 1_000_000L
            minimumPaymentToman >= 1_500_000L -> 500_000L
            else -> 250_000L
        }
        val candidates = linkedSetOf(
            baseUnit,
            baseUnit * 2L,
            baseUnit * 4L,
            baseUnit * 8L
        )
        if (currentExtraToman > 0L && currentExtraToman !in candidates) {
            candidates.add(currentExtraToman)
        }
        return candidates
            .filter { it in 1L..balanceToman }
            .sorted()
            .take(5)
            .ifEmpty { listOf(ceil(balanceToman / 6.0).toLong().coerceAtLeast(100_000L)) }
    }
}
