package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Configurable parameters for a single candidate refinancing / consolidation loan offer.
 */
data class RefinancingOfferSpec(
    val id: String,
    val labelFa: String,
    val annualRatePercent: Double,
    val termMonths: Int,
    val originationFeePercent: Double = 1.5,
    val fixedClosingCostToman: Long = 0L,
    val earlyPrepaymentPenaltyPercent: Double = 0.0
)

/**
 * Single month snapshot comparing cumulative cash outflow of keeping current debts
 * versus switching to a consolidated refinancing loan.
 */
data class RefinancingCumulativeCostPoint(
    val monthIndex: Int,
    val statusQuoCumulativeOutflowToman: Long,
    val refinancedCumulativeOutflowToman: Long,
    val cumulativeNetSavingsToman: Long
)

/**
 * Full mathematical evaluation for one candidate refinancing offer against the user's selected debts.
 */
data class RefinancingOfferEvaluation(
    val spec: RefinancingOfferSpec,
    val verdict: ConsolidationVerdict,
    val principalConsolidatedToman: Long,
    val originationFeeToman: Long,
    val prepaymentPenaltyToman: Long,
    val totalUpfrontFeesToman: Long,
    val newMonthlyPaymentToman: Long,
    val newTotalInterestToman: Long,
    val newTotalCostToman: Long,
    val netTotalSavingsToman: Long,
    val netInterestSavingsToman: Long,
    val monthlyPaymentDeltaToman: Long, // positive = monthly relief (lower payment)
    val rateSpreadPercent: Double,
    val breakEvenMonth: Int?,
    val debtFreeDateJalali: String,
    val debtFreeMonthLabelFa: String,
    val cumulativeCurve: List<RefinancingCumulativeCostPoint>
)

/**
 * Multi-offer side-by-side loan refinancing comparison report comparing Status Quo against
 * one or more candidate lower-rate consolidation offers.
 */
data class LoanRefinancingComparisonReport(
    val selectedDebts: List<ConsolidatableDebtItem>,
    val currentTotalPrincipalToman: Long,
    val currentTotalRemainingInterestToman: Long,
    val currentTotalRemainingCostToman: Long,
    val currentCombinedMonthlyPaymentToman: Long,
    val currentWeightedAnnualRatePercent: Double,
    val currentLongestRemainingMonths: Int,
    val offerEvaluations: List<RefinancingOfferEvaluation>,
    val bestOffer: RefinancingOfferEvaluation?,
    val recommendationHeadlineFa: String,
    val recommendationDetailFa: String
)

/**
 * Pure JVM mathematical engine for comparing multiple lower-rate loan refinancing offers
 * when consolidating high-interest debts, including origination fees, fixed closing costs,
 * early prepayment penalties, monthly cashflow impact, exact break-even horizon, and
 * cumulative outflow trajectories.
 */
object LoanRefinancingComparisonEngine {

    val DEFAULT_OFFER_A = RefinancingOfferSpec(
        id = "offer_a",
        labelFa = "پیشنهاد الف (وام بانکی کم‌بهره)",
        annualRatePercent = 14.0,
        termMonths = 24,
        originationFeePercent = 1.5,
        fixedClosingCostToman = 0L,
        earlyPrepaymentPenaltyPercent = 0.0
    )

    val DEFAULT_OFFER_B = RefinancingOfferSpec(
        id = "offer_b",
        labelFa = "پیشنهاد ب (قرض‌الحسنه / مدت بیشتر)",
        annualRatePercent = 8.0,
        termMonths = 36,
        originationFeePercent = 2.5,
        fixedClosingCostToman = 0L,
        earlyPrepaymentPenaltyPercent = 0.0
    )

    /**
     * Evaluates a list of candidate [offers] against [selectedDebtIds] from [allDebts].
     */
    fun compareOffers(
        allDebts: List<ConsolidatableDebtItem>,
        selectedDebtIds: Set<Long>,
        offers: List<RefinancingOfferSpec>,
        startDateJalali: String = JalaliCalendarEngine.todayJalali()
    ): LoanRefinancingComparisonReport {
        val selected = allDebts.filter { it.id in selectedDebtIds }
        if (selected.isEmpty() || offers.isEmpty()) {
            return LoanRefinancingComparisonReport(
                selectedDebts = emptyList(),
                currentTotalPrincipalToman = 0L,
                currentTotalRemainingInterestToman = 0L,
                currentTotalRemainingCostToman = 0L,
                currentCombinedMonthlyPaymentToman = 0L,
                currentWeightedAnnualRatePercent = 0.0,
                currentLongestRemainingMonths = 0,
                offerEvaluations = emptyList(),
                bestOffer = null,
                recommendationHeadlineFa = "حداقل یک بدهی پُرسود را برای مقایسه بازتأمین مالی انتخاب کنید",
                recommendationDetailFa = "بدهی‌های با نرخ سود بالا را انتخاب کنید تا میزان صرفه‌جویی کل، کاهش قسط ماهانه و ماه سربه‌سر محاسبه شود."
            )
        }

        val currentPrincipal = selected.sumOf { it.remainingPrincipalToman }
        val currentInterest = selected.sumOf { it.remainingEmbeddedInterestToman }
        val currentTotalCost = selected.sumOf { it.remainingScheduledPayableToman }
        val currentMonthly = selected.sumOf { it.currentMonthlyPaymentToman }
        val longestRemaining = selected.maxOf { it.remainingMonths }.coerceAtLeast(1)

        val weightedApr = if (currentPrincipal > 0L) {
            val weightedSum = selected.sumOf { it.effectiveAnnualRatePercent * it.remainingPrincipalToman.toDouble() }
            ((weightedSum / currentPrincipal.toDouble()) * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }

        val evaluations = offers.map { rawSpec ->
            evaluateSingleOffer(
                selectedDebts = selected,
                currentPrincipal = currentPrincipal,
                currentInterest = currentInterest,
                currentTotalCost = currentTotalCost,
                currentMonthly = currentMonthly,
                currentWeightedApr = weightedApr,
                currentLongestMonths = longestRemaining,
                rawSpec = rawSpec,
                startDateJalali = startDateJalali
            )
        }

        val bestAdvantageous = evaluations
            .filter { it.netTotalSavingsToman > 0L }
            .maxByOrNull { it.netTotalSavingsToman }

        val topOffer = bestAdvantageous ?: evaluations.maxByOrNull { it.netTotalSavingsToman }

        val headlineFa = when {
            bestAdvantageous != null -> {
                "بهترین گزینه: ${bestAdvantageous.spec.labelFa} با ${PersianCurrencyEngine.formatAmount(bestAdvantageous.netTotalSavingsToman)} صرفه‌جویی خالص"
            }
            topOffer != null && topOffer.monthlyPaymentDeltaToman > 0L -> {
                "کاهش قسط ماهانه به میزان ${PersianCurrencyEngine.formatAmount(topOffer.monthlyPaymentDeltaToman)} (هزینه کل بیشتر)"
            }
            topOffer != null -> {
                "تجمیع با نرخ‌های فعلی صرفه‌جویی کل ایجاد نمی‌کند (${PersianCurrencyEngine.formatAmount(-topOffer.netTotalSavingsToman)} هزینه بیشتر)"
            }
            else -> "پیشنهادی برای مقایسه وجود ندارد"
        }

        val detailFa = when {
            bestAdvantageous != null -> {
                val breakEvenPart = bestAdvantageous.breakEvenMonth?.let { m ->
                    " و هزینه‌های تشکیل پرونده در ماه ${PersianCurrencyEngine.toPersianDigits(m.toString())}ام جبران می‌شود."
                } ?: "."
                "تجمیع ${PersianCurrencyEngine.toPersianDigits(selected.size.toString())} بدهی با میانگین نرخ ${PersianCurrencyEngine.toPersianDigits(weightedApr.toString())}٪ در وام ${PersianCurrencyEngine.toPersianDigits(bestAdvantageous.spec.annualRatePercent.toString())}٪ حدود ${PersianCurrencyEngine.formatAmount(bestAdvantageous.netInterestSavingsToman)} از سود پرداختی کم می‌کند$breakEvenPart"
            }
            topOffer != null && topOffer.monthlyPaymentDeltaToman > 0L -> {
                "قسط ماهانه شما سبک‌تر می‌شود، اما به دلیل کارمزد یا طولانی‌تر شدن بازپرداخت، کل مبلغ پرداختی از ادامه وضعیت فعلی بیشتر خواهد شد."
            }
            else -> {
                "نرخ میانگین بدهی‌های فعلی شما (${PersianCurrencyEngine.toPersianDigits(weightedApr.toString())}٪) کمتر یا نزدیک به نرخ وام جایگزین است. حفظ وام‌های فعلی به‌صرفه‌تر است."
            }
        }

        return LoanRefinancingComparisonReport(
            selectedDebts = selected,
            currentTotalPrincipalToman = currentPrincipal,
            currentTotalRemainingInterestToman = currentInterest,
            currentTotalRemainingCostToman = currentTotalCost,
            currentCombinedMonthlyPaymentToman = currentMonthly,
            currentWeightedAnnualRatePercent = weightedApr,
            currentLongestRemainingMonths = longestRemaining,
            offerEvaluations = evaluations,
            bestOffer = bestAdvantageous,
            recommendationHeadlineFa = headlineFa,
            recommendationDetailFa = detailFa
        )
    }

    private fun evaluateSingleOffer(
        selectedDebts: List<ConsolidatableDebtItem>,
        currentPrincipal: Long,
        currentInterest: Long,
        currentTotalCost: Long,
        currentMonthly: Long,
        currentWeightedApr: Double,
        currentLongestMonths: Int,
        rawSpec: RefinancingOfferSpec,
        startDateJalali: String
    ): RefinancingOfferEvaluation {
        val safeRate = rawSpec.annualRatePercent.coerceIn(0.0, 60.0)
        val safeTerm = rawSpec.termMonths.coerceIn(3, 120)
        val safeOrigFeePct = rawSpec.originationFeePercent.coerceIn(0.0, 15.0)
        val safeFixedClosing = rawSpec.fixedClosingCostToman.coerceAtLeast(0L)
        val safePenaltyPct = rawSpec.earlyPrepaymentPenaltyPercent.coerceIn(0.0, 10.0)

        val cleanSpec = rawSpec.copy(
            annualRatePercent = safeRate,
            termMonths = safeTerm,
            originationFeePercent = safeOrigFeePct,
            fixedClosingCostToman = safeFixedClosing,
            earlyPrepaymentPenaltyPercent = safePenaltyPct
        )

        val origFee = (currentPrincipal.toDouble() * (safeOrigFeePct / 100.0)).roundToLong()
        val prepayPenalty = (currentPrincipal.toDouble() * (safePenaltyPct / 100.0)).roundToLong()
        val totalFees = origFee + prepayPenalty + safeFixedClosing

        val newMonthly = DebtConsolidationEngine.calculateMonthlyPaymentPmt(
            principalToman = currentPrincipal,
            annualRatePercent = safeRate,
            termMonths = safeTerm
        )
        val newTotalRepayment = newMonthly * safeTerm.toLong()
        val newTotalInterest = (newTotalRepayment - currentPrincipal).coerceAtLeast(0L)
        val newTotalCost = currentPrincipal + newTotalInterest + totalFees

        val netInterestSavings = currentInterest - newTotalInterest
        val netTotalSavings = currentTotalCost - newTotalCost
        val monthlyDelta = currentMonthly - newMonthly
        val rateSpread = (((currentWeightedApr - safeRate) * 10.0).roundToInt() / 10.0)

        val endDateJalali = JalaliCalendarEngine.addJalaliMonths(startDateJalali, safeTerm)
        val parsedEnd = JalaliCalendarEngine.parseJalali(endDateJalali)
        val endMonthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedEnd.year, parsedEnd.month)

        // Build month-by-month cumulative cash outflow curves for status quo vs refinanced loan
        val horizonMonths = maxOf(currentLongestMonths, safeTerm)
        val curve = ArrayList<RefinancingCumulativeCostPoint>(horizonMonths + 1)
        var statusQuoCum = 0L
        var refinancedCum = totalFees // Upfront origination + closing + prepayment fees at month 0
        curve.add(
            RefinancingCumulativeCostPoint(
                monthIndex = 0,
                statusQuoCumulativeOutflowToman = 0L,
                refinancedCumulativeOutflowToman = refinancedCum,
                cumulativeNetSavingsToman = -refinancedCum
            )
        )

        var breakEvenFromCurve: Int? = if (totalFees == 0L && netTotalSavings > 0L) 1 else null
        for (m in 1..horizonMonths) {
            // Each existing debt pays its monthly amount while m <= debt.remainingMonths
            val sqThisMonth = selectedDebts.sumOf { debt ->
                if (m <= debt.remainingMonths) debt.currentMonthlyPaymentToman else 0L
            }
            statusQuoCum = (statusQuoCum + sqThisMonth).coerceAtMost(currentTotalCost)
            if (m == currentLongestMonths) {
                statusQuoCum = currentTotalCost
            }

            val refThisMonth = if (m <= safeTerm) newMonthly else 0L
            refinancedCum = (refinancedCum + refThisMonth).coerceAtMost(newTotalCost)
            if (m == safeTerm) {
                refinancedCum = newTotalCost
            }

            val cumSavings = statusQuoCum - refinancedCum
            if (breakEvenFromCurve == null && cumSavings > 0L && netTotalSavings > 0L) {
                breakEvenFromCurve = m
            }

            curve.add(
                RefinancingCumulativeCostPoint(
                    monthIndex = m,
                    statusQuoCumulativeOutflowToman = statusQuoCum,
                    refinancedCumulativeOutflowToman = refinancedCum,
                    cumulativeNetSavingsToman = cumSavings
                )
            )
        }

        // Fallback analytical interest break-even if savings accrue via lower rate over full term
        val resolvedBreakEven: Int? = when {
            netTotalSavings <= 0L -> null
            breakEvenFromCurve != null -> breakEvenFromCurve
            totalFees > 0L && netInterestSavings > 0L -> {
                val avgMonthlyIntSav = netInterestSavings.toDouble() / safeTerm.toDouble()
                if (avgMonthlyIntSav > 1.0) ceil(totalFees.toDouble() / avgMonthlyIntSav).toInt().coerceIn(1, horizonMonths)
                else safeTerm
            }
            else -> 1
        }

        val savingsShare = if (currentTotalCost > 0L) {
            netTotalSavings.toDouble() / currentTotalCost.toDouble()
        } else {
            0.0
        }

        val verdict = when {
            netTotalSavings > 0L && (savingsShare >= 0.03 || rateSpread >= 2.0) ->
                ConsolidationVerdict.STRONGLY_ADVANTAGEOUS
            netTotalSavings > 0L ->
                ConsolidationVerdict.MARGINALLY_ADVANTAGEOUS
            monthlyDelta > 0L ->
                ConsolidationVerdict.CASHFLOW_RELIEF_TRADEOFF
            else ->
                ConsolidationVerdict.NOT_ADVANTAGEOUS
        }

        return RefinancingOfferEvaluation(
            spec = cleanSpec,
            verdict = verdict,
            principalConsolidatedToman = currentPrincipal,
            originationFeeToman = origFee,
            prepaymentPenaltyToman = prepayPenalty,
            totalUpfrontFeesToman = totalFees,
            newMonthlyPaymentToman = newMonthly,
            newTotalInterestToman = newTotalInterest,
            newTotalCostToman = newTotalCost,
            netTotalSavingsToman = netTotalSavings,
            netInterestSavingsToman = netInterestSavings,
            monthlyPaymentDeltaToman = monthlyDelta,
            rateSpreadPercent = rateSpread,
            breakEvenMonth = resolvedBreakEven,
            debtFreeDateJalali = endDateJalali,
            debtFreeMonthLabelFa = endMonthLabel,
            cumulativeCurve = curve
        )
    }

    /**
     * Helper to build a custom user-entered external high-interest debt item for "what-if"
     * refinancing comparison alongside portfolio loans.
     */
    fun createCustomHighInterestDebt(
        id: Long,
        titleFa: String,
        remainingPrincipalToman: Long,
        annualRatePercent: Double,
        remainingMonths: Int
    ): ConsolidatableDebtItem {
        val safePrincipal = remainingPrincipalToman.coerceAtLeast(100_000L)
        val safeRate = annualRatePercent.coerceIn(0.0, 60.0)
        val safeMonths = remainingMonths.coerceIn(1, 120)
        val monthly = DebtConsolidationEngine.calculateMonthlyPaymentPmt(
            principalToman = safePrincipal,
            annualRatePercent = safeRate,
            termMonths = safeMonths
        )
        val totalPayable = monthly * safeMonths.toLong()
        val embeddedInterest = (totalPayable - safePrincipal).coerceAtLeast(0L)
        return ConsolidatableDebtItem(
            id = id,
            titleFa = titleFa.trim().ifBlank { "بدهی پُرسود دستی" },
            counterpartyFa = "ورودی دستی",
            categoryTag = DebtCategoryTag.CREDIT_CARD,
            remainingPrincipalToman = safePrincipal,
            remainingScheduledPayableToman = totalPayable,
            remainingEmbeddedInterestToman = embeddedInterest,
            currentMonthlyPaymentToman = monthly,
            remainingMonths = safeMonths,
            effectiveAnnualRatePercent = safeRate
        )
    }
}
