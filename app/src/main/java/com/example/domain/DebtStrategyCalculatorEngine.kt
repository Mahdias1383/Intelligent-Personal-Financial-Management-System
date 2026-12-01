package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Debt payoff strategy selector for the multi-debt calculator.
 */
enum class DebtPayoffStrategy(
    val labelFa: String,
    val shortLabelFa: String,
    val subtitleFa: String
) {
    AVALANCHE(
        labelFa = "روش بهمن (بیشترین نرخ سود)",
        shortLabelFa = "بهمن (Avalanche)",
        subtitleFa = "تمرکز بودجه مازاد روی بالاترین نرخ سود برای بیشترین صرفه‌جویی در سود کل"
    ),
    SNOWBALL(
        labelFa = "روش گلوله برفی (کمترین مانده)",
        shortLabelFa = "گلوله برفی (Snowball)",
        subtitleFa = "تمرکز بودجه مازاد روی کوچک‌ترین مانده برای تسویه سریع‌تر و انگیزه بالا"
    )
}

/**
 * User-selectable sorting criteria for displaying and inspecting multiple debts.
 */
enum class DebtSortCriterion(val labelFa: String) {
    INTEREST_RATE_DESC("نرخ سود (بیشترین به کمترین)"),
    INTEREST_RATE_ASC("نرخ سود (کمترین به بیشترین)"),
    BALANCE_ASC("مانده بدهی (کمترین به بیشترین)"),
    BALANCE_DESC("مانده بدهی (بیشترین به کمترین)")
}

/**
 * Single debt account entry inside the Debt Snowball / Avalanche Calculator.
 */
data class CalculatorDebtItem(
    val id: String,
    val name: String,
    val balanceToman: Long,
    val annualInterestRatePercent: Double,
    val minimumPaymentToman: Long,
    val isFromPortfolio: Boolean = false
)

/**
 * Payoff milestone for a single debt under a specific strategy.
 */
data class DebtStrategyPayoffMilestone(
    val rank: Int,
    val debt: CalculatorDebtItem,
    val payoffMonthIndex: Int,
    val payoffDateJalali: String,
    val payoffMonthLabelFa: String,
    val totalInterestPaidToman: Long,
    val totalPaidToman: Long,
    val rolloverFreedPaymentToman: Long
)

/**
 * Month-by-month remaining total balance & cumulative interest point for payoff visualization.
 */
data class StrategyMonthlyBalancePoint(
    val monthIndex: Int,
    val dateJalali: String,
    val monthLabelFa: String,
    val remainingBalanceToman: Long,
    val cumulativeInterestToman: Long,
    val paymentThisMonthToman: Long,
    val clearedCount: Int
)

/**
 * Full projection output for one strategy (Avalanche or Snowball).
 */
data class SingleStrategyProjection(
    val strategy: DebtPayoffStrategy,
    val monthsToDebtFree: Int,
    val debtFreeDateJalali: String,
    val debtFreeMonthLabelFa: String,
    val totalInterestPaidToman: Long,
    val totalAmountPaidToman: Long,
    val interestSavedVsMinimumOnlyToman: Long,
    val monthsSavedVsMinimumOnly: Int,
    val milestones: List<DebtStrategyPayoffMilestone>,
    val monthlyCurve: List<StrategyMonthlyBalancePoint>,
    val reachedSimulationCap: Boolean
)

/**
 * Side-by-side comparison report across Minimum-Only baseline, Debt Avalanche, and Debt Snowball.
 */
data class DebtStrategyComparisonReport(
    val startDateJalali: String,
    val debtsCount: Int,
    val totalStartingBalanceToman: Long,
    val totalMinimumPaymentToman: Long,
    val extraMonthlyPaymentToman: Long,
    val totalMonthlyPaymentToman: Long,
    val weightedAverageAprPercent: Double,
    val minimumOnlyMonths: Int,
    val minimumOnlyDebtFreeDateJalali: String,
    val minimumOnlyDebtFreeMonthLabelFa: String,
    val minimumOnlyTotalInterestToman: Long,
    val minimumOnlyCurve: List<StrategyMonthlyBalancePoint>,
    val avalanche: SingleStrategyProjection,
    val snowball: SingleStrategyProjection,
    val avalancheInterestAdvantageOverSnowballToman: Long,
    val avalancheMonthsAdvantageOverSnowball: Int,
    val recommendedStrategy: DebtPayoffStrategy,
    val recommendationSummaryFa: String
)

/**
 * Validation result for adding or editing a debt item in the calculator.
 */
data class DebtInputValidationResult(
    val isValid: Boolean,
    val errorMessageFa: String? = null
)

/**
 * Pure domain calculation engine for multi-debt **Debt Snowball** vs. **Debt Avalanche**
 * amortization, sorting, interest savings, and Persian (Jalali) debt-free date projection.
 */
object DebtStrategyCalculatorEngine {

    const val MAX_SIMULATION_MONTHS = 360
    const val MAX_BALANCE_TOMAN = 500_000_000_000L

    fun sortDebts(
        debts: List<CalculatorDebtItem>,
        criterion: DebtSortCriterion
    ): List<CalculatorDebtItem> = when (criterion) {
        DebtSortCriterion.INTEREST_RATE_DESC -> debts.sortedWith(
            compareByDescending<CalculatorDebtItem> { it.annualInterestRatePercent }
                .thenBy { it.balanceToman }
                .thenBy { it.name }
        )
        DebtSortCriterion.INTEREST_RATE_ASC -> debts.sortedWith(
            compareBy<CalculatorDebtItem> { it.annualInterestRatePercent }
                .thenBy { it.balanceToman }
                .thenBy { it.name }
        )
        DebtSortCriterion.BALANCE_ASC -> debts.sortedWith(
            compareBy<CalculatorDebtItem> { it.balanceToman }
                .thenByDescending { it.annualInterestRatePercent }
                .thenBy { it.name }
        )
        DebtSortCriterion.BALANCE_DESC -> debts.sortedWith(
            compareByDescending<CalculatorDebtItem> { it.balanceToman }
                .thenByDescending { it.annualInterestRatePercent }
                .thenBy { it.name }
        )
    }

    fun validateDebtInput(
        name: String,
        balanceToman: Long,
        annualInterestRatePercent: Double,
        minimumPaymentToman: Long
    ): DebtInputValidationResult {
        if (name.trim().isEmpty()) {
            return DebtInputValidationResult(false, "لطفاً عنوان بدهی را وارد کنید.")
        }
        if (balanceToman <= 0L) {
            return DebtInputValidationResult(false, "مانده بدهی باید بیشتر از صفر باشد.")
        }
        if (balanceToman > MAX_BALANCE_TOMAN) {
            return DebtInputValidationResult(false, "مانده بدهی بیش از حد مجاز است.")
        }
        if (annualInterestRatePercent.isNaN() || annualInterestRatePercent < 0.0 || annualInterestRatePercent > 100.0) {
            return DebtInputValidationResult(false, "نرخ سود سالانه باید بین ۰ تا ۱۰۰ درصد باشد.")
        }
        if (minimumPaymentToman <= 0L) {
            return DebtInputValidationResult(false, "حداقل قسط ماهانه باید بیشتر از صفر باشد.")
        }
        val firstMonthInterest = (balanceToman * (annualInterestRatePercent / 100.0) / 12.0).roundToLong()
        if (minimumPaymentToman < balanceToman && minimumPaymentToman <= firstMonthInterest) {
            return DebtInputValidationResult(
                false,
                "حداقل قسط ماهانه باید بیشتر از سود ماه اول باشد تا اصل بدهی کاهش یابد."
            )
        }
        return DebtInputValidationResult(true)
    }

    fun suggestMinimumPaymentToman(
        balanceToman: Long,
        annualInterestRatePercent: Double
    ): Long {
        if (balanceToman <= 0L) return 0L
        val monthlyInterest = (balanceToman * (annualInterestRatePercent.coerceIn(0.0, 100.0) / 100.0) / 12.0).roundToLong()
        val fivePercent = (balanceToman * 0.05).roundToLong()
        return maxOf(monthlyInterest + 250_000L, fivePercent, 500_000L).coerceAtMost(balanceToman)
    }

    /**
     * Converts active Room obligations into [CalculatorDebtItem]s so users can import their
     * live portfolio into the Snowball/Avalanche calculator with one tap.
     */
    fun importFromPortfolio(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>
    ): List<CalculatorDebtItem> {
        return DebtSnowballCalculatorEngine.extractAccountsFromPortfolio(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties
        ).map { acc ->
            CalculatorDebtItem(
                id = acc.id,
                name = acc.titleFa,
                balanceToman = acc.balanceToman,
                annualInterestRatePercent = acc.annualInterestRatePercent,
                minimumPaymentToman = acc.minimumMonthlyPaymentToman,
                isFromPortfolio = true
            )
        }
    }

    /**
     * Starter realistic multi-debt scenario for instant exploration when the user taps
     * "Load Sample Scenario" on an empty calculator.
     */
    fun createSampleScenarioDebts(): List<CalculatorDebtItem> = listOf(
        CalculatorDebtItem(
            id = "sample_credit_card",
            name = "کارت اعتباری بانک",
            balanceToman = 18_000_000L,
            annualInterestRatePercent = 28.0,
            minimumPaymentToman = 1_500_000L,
            isFromPortfolio = false
        ),
        CalculatorDebtItem(
            id = "sample_bnpl",
            name = "خرید اقساطی لوازم خانگی",
            balanceToman = 9_500_000L,
            annualInterestRatePercent = 12.0,
            minimumPaymentToman = 1_200_000L,
            isFromPortfolio = false
        ),
        CalculatorDebtItem(
            id = "sample_auto_loan",
            name = "وام بانکی خودرو",
            balanceToman = 65_000_000L,
            annualInterestRatePercent = 23.0,
            minimumPaymentToman = 3_800_000L,
            isFromPortfolio = false
        ),
        CalculatorDebtItem(
            id = "sample_qarz",
            name = "وام قرض‌الحسنه ضروری",
            balanceToman = 24_000_000L,
            annualInterestRatePercent = 4.0,
            minimumPaymentToman = 1_500_000L,
            isFromPortfolio = false
        )
    )

    /**
     * Simulates Minimum-Only baseline, Debt Avalanche, and Debt Snowball side-by-side.
     */
    fun compareStrategies(
        debts: List<CalculatorDebtItem>,
        extraMonthlyPaymentToman: Long,
        startDateJalali: String = JalaliCalendarEngine.todayJalali(),
        priorityConfig: DebtPriorityConfig? = null
    ): DebtStrategyComparisonReport {
        val sanitized = debts
            .filter { it.balanceToman > 0L && it.minimumPaymentToman > 0L }
            .map { item ->
                val safeRate = item.annualInterestRatePercent.coerceIn(0.0, 100.0)
                val firstInterest = (item.balanceToman * (safeRate / 100.0) / 12.0).roundToLong()
                val safeMin = item.minimumPaymentToman
                    .coerceAtLeast(minOf(item.balanceToman, firstInterest + 50_000L))
                    .coerceAtMost(item.balanceToman)
                item.copy(
                    annualInterestRatePercent = safeRate,
                    minimumPaymentToman = safeMin
                )
            }

        val safeExtra = extraMonthlyPaymentToman.coerceAtLeast(0L)
        val parsedStart = JalaliCalendarEngine.parseJalali(startDateJalali)
        val startMonthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedStart.year, parsedStart.month)

        if (sanitized.isEmpty()) {
            val emptyPoint = listOf(
                StrategyMonthlyBalancePoint(
                    monthIndex = 0,
                    dateJalali = startDateJalali,
                    monthLabelFa = startMonthLabel,
                    remainingBalanceToman = 0L,
                    cumulativeInterestToman = 0L,
                    paymentThisMonthToman = 0L,
                    clearedCount = 0
                )
            )
            val emptyAvalanche = SingleStrategyProjection(
                strategy = DebtPayoffStrategy.AVALANCHE,
                monthsToDebtFree = 0,
                debtFreeDateJalali = startDateJalali,
                debtFreeMonthLabelFa = startMonthLabel,
                totalInterestPaidToman = 0L,
                totalAmountPaidToman = 0L,
                interestSavedVsMinimumOnlyToman = 0L,
                monthsSavedVsMinimumOnly = 0,
                milestones = emptyList(),
                monthlyCurve = emptyPoint,
                reachedSimulationCap = false
            )
            val emptySnowball = emptyAvalanche.copy(strategy = DebtPayoffStrategy.SNOWBALL)
            return DebtStrategyComparisonReport(
                startDateJalali = startDateJalali,
                debtsCount = 0,
                totalStartingBalanceToman = 0L,
                totalMinimumPaymentToman = 0L,
                extraMonthlyPaymentToman = safeExtra,
                totalMonthlyPaymentToman = safeExtra,
                weightedAverageAprPercent = 0.0,
                minimumOnlyMonths = 0,
                minimumOnlyDebtFreeDateJalali = startDateJalali,
                minimumOnlyDebtFreeMonthLabelFa = startMonthLabel,
                minimumOnlyTotalInterestToman = 0L,
                minimumOnlyCurve = emptyPoint,
                avalanche = emptyAvalanche,
                snowball = emptySnowball,
                avalancheInterestAdvantageOverSnowballToman = 0L,
                avalancheMonthsAdvantageOverSnowball = 0,
                recommendedStrategy = DebtPayoffStrategy.AVALANCHE,
                recommendationSummaryFa = "برای شروع مقایسه روش بهمن و گلوله برفی، حداقل یک بدهی اضافه کنید یا از بدهی‌های ثبت‌شده خود وارد نمایید."
            )
        }

        val totalStartingBalance = sanitized.sumOf { it.balanceToman }
        val totalMinPayment = sanitized.sumOf { it.minimumPaymentToman }
        val weightedApr = if (totalStartingBalance > 0L) {
            val weightedSum = sanitized.sumOf { it.balanceToman.toDouble() * it.annualInterestRatePercent }
            ((weightedSum / totalStartingBalance.toDouble()) * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }

        // 1. Minimum-only baseline (each debt pays strictly its minimum; no rollover, no extra budget)
        val baseline = simulateMinimumOnlyBaseline(
            debts = sanitized,
            startDateJalali = startDateJalali,
            startMonthLabel = startMonthLabel
        )

        // 2. Debt Avalanche (highest annual interest rate first, tie-break smallest balance)
        val avalancheOrder = sortDebts(sanitized, DebtSortCriterion.INTEREST_RATE_DESC)
        val avalancheProj = simulateStrategy(
            strategy = DebtPayoffStrategy.AVALANCHE,
            orderedDebts = avalancheOrder,
            extraMonthlyPaymentToman = safeExtra,
            startDateJalali = startDateJalali,
            startMonthLabel = startMonthLabel,
            baselineMonths = baseline.months,
            baselineInterest = baseline.totalInterestToman
        )

        // 3. Debt Snowball (governed by custom DebtPriorityConfig rules when configured, otherwise classic smallest balance)
        val snowballOrder = if (priorityConfig != null) {
            DebtPriorityRulesEngine.orderCalculatorDebts(sanitized, priorityConfig)
        } else {
            sortDebts(sanitized, DebtSortCriterion.BALANCE_ASC)
        }
        val snowballProj = simulateStrategy(
            strategy = DebtPayoffStrategy.SNOWBALL,
            orderedDebts = snowballOrder,
            extraMonthlyPaymentToman = safeExtra,
            startDateJalali = startDateJalali,
            startMonthLabel = startMonthLabel,
            baselineMonths = baseline.months,
            baselineInterest = baseline.totalInterestToman,
            autoRolloverFreedPayments = priorityConfig?.autoRolloverFreedPayments ?: true
        )

        val avalancheInterestAdv = snowballProj.totalInterestPaidToman - avalancheProj.totalInterestPaidToman
        val avalancheMonthsAdv = snowballProj.monthsToDebtFree - avalancheProj.monthsToDebtFree

        val recommended = when {
            avalancheInterestAdv >= 500_000L || avalancheMonthsAdv > 0 -> DebtPayoffStrategy.AVALANCHE
            else -> DebtPayoffStrategy.SNOWBALL
        }

        val summaryFa = when {
            sanitized.size == 1 ->
                "با پرداخت مازاد ماهانه، این بدهی تا «${avalancheProj.debtFreeMonthLabelFa}» تسویه می‌شود و ${avalancheProj.monthsSavedVsMinimumOnly} ماه زودتر به آزادی مالی می‌رسید."
            avalancheInterestAdv > 0L ->
                "روش بهمن از نظر ریاضی بهینه‌تر است و نسبت به گلوله برفی سود کمتری پرداخت می‌کنید؛ اما اگر حذف سریع اولین بدهی برایتان انگیزه بیشتری دارد، روش گلوله برفی سریع‌تر اولین بدهی را صفر می‌کند."
            else ->
                "در ترکیب فعلی بدهی‌ها، روش گلوله برفی بدون تحمیل سود اضافی قابل‌توجه، سریع‌ترین پیروزی‌های روانی را برای شما رقم می‌زند."
        }

        return DebtStrategyComparisonReport(
            startDateJalali = startDateJalali,
            debtsCount = sanitized.size,
            totalStartingBalanceToman = totalStartingBalance,
            totalMinimumPaymentToman = totalMinPayment,
            extraMonthlyPaymentToman = safeExtra,
            totalMonthlyPaymentToman = totalMinPayment + safeExtra,
            weightedAverageAprPercent = weightedApr,
            minimumOnlyMonths = baseline.months,
            minimumOnlyDebtFreeDateJalali = baseline.debtFreeDateJalali,
            minimumOnlyDebtFreeMonthLabelFa = baseline.debtFreeMonthLabelFa,
            minimumOnlyTotalInterestToman = baseline.totalInterestToman,
            minimumOnlyCurve = baseline.curve,
            avalanche = avalancheProj,
            snowball = snowballProj,
            avalancheInterestAdvantageOverSnowballToman = avalancheInterestAdv,
            avalancheMonthsAdvantageOverSnowball = avalancheMonthsAdv,
            recommendedStrategy = recommended,
            recommendationSummaryFa = summaryFa
        )
    }

    private data class BaselineOutcome(
        val months: Int,
        val debtFreeDateJalali: String,
        val debtFreeMonthLabelFa: String,
        val totalInterestToman: Long,
        val curve: List<StrategyMonthlyBalancePoint>
    )

    private fun simulateMinimumOnlyBaseline(
        debts: List<CalculatorDebtItem>,
        startDateJalali: String,
        startMonthLabel: String
    ): BaselineOutcome {
        val balances = debts.map { it.balanceToman }.toMutableList()
        val startBalance = balances.sum()
        val curve = mutableListOf(
            StrategyMonthlyBalancePoint(
                monthIndex = 0,
                dateJalali = startDateJalali,
                monthLabelFa = startMonthLabel,
                remainingBalanceToman = startBalance,
                cumulativeInterestToman = 0L,
                paymentThisMonthToman = 0L,
                clearedCount = 0
            )
        )

        var month = 0
        var totalInterest = 0L
        var clearedCount = 0

        while (balances.any { it > 0L } && month < MAX_SIMULATION_MONTHS) {
            month += 1
            var monthPayment = 0L
            for (i in debts.indices) {
                val bal = balances[i]
                if (bal <= 0L) continue
                val rate = debts[i].annualInterestRatePercent
                val interest = if (rate > 0.0) {
                    (bal * ((rate / 100.0) / 12.0)).roundToLong().coerceAtLeast(0L)
                } else {
                    0L
                }
                totalInterest += interest
                val updated = bal + interest
                val minPay = debts[i].minimumPaymentToman.coerceAtLeast(interest + 50_000L)
                val paid = minOf(updated, minPay)
                val nextBal = (updated - paid).coerceAtLeast(0L)
                balances[i] = nextBal
                monthPayment += paid
                if (nextBal == 0L) clearedCount += 1
            }

            val dateJalali = JalaliCalendarEngine.addJalaliMonths(startDateJalali, month)
            val parsed = JalaliCalendarEngine.parseJalali(dateJalali)
            curve.add(
                StrategyMonthlyBalancePoint(
                    monthIndex = month,
                    dateJalali = dateJalali,
                    monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsed.year, parsed.month),
                    remainingBalanceToman = balances.sum(),
                    cumulativeInterestToman = totalInterest,
                    paymentThisMonthToman = monthPayment,
                    clearedCount = clearedCount
                )
            )
        }

        val debtFreeDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, month)
        val parsedEnd = JalaliCalendarEngine.parseJalali(debtFreeDate)
        return BaselineOutcome(
            months = month,
            debtFreeDateJalali = debtFreeDate,
            debtFreeMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsedEnd.year, parsedEnd.month),
            totalInterestToman = totalInterest,
            curve = curve
        )
    }

    private fun simulateStrategy(
        strategy: DebtPayoffStrategy,
        orderedDebts: List<CalculatorDebtItem>,
        extraMonthlyPaymentToman: Long,
        startDateJalali: String,
        startMonthLabel: String,
        baselineMonths: Int,
        baselineInterest: Long,
        autoRolloverFreedPayments: Boolean = true
    ): SingleStrategyProjection {
        val balances = orderedDebts.map { it.balanceToman }.toMutableList()
        val interestPerDebt = LongArray(orderedDebts.size)
        val paidPerDebt = LongArray(orderedDebts.size)
        val payoffMonthPerDebt = IntArray(orderedDebts.size) { -1 }

        val totalMonthlyCommitment = orderedDebts.sumOf { it.minimumPaymentToman } + extraMonthlyPaymentToman
        val curve = mutableListOf(
            StrategyMonthlyBalancePoint(
                monthIndex = 0,
                dateJalali = startDateJalali,
                monthLabelFa = startMonthLabel,
                remainingBalanceToman = balances.sum(),
                cumulativeInterestToman = 0L,
                paymentThisMonthToman = 0L,
                clearedCount = 0
            )
        )

        var month = 0
        var totalInterest = 0L
        var totalPaid = 0L
        var clearedCount = 0

        while (balances.any { it > 0L } && month < MAX_SIMULATION_MONTHS) {
            month += 1

            // 1. Accrue monthly interest on active debts
            for (i in orderedDebts.indices) {
                val bal = balances[i]
                if (bal > 0L && orderedDebts[i].annualInterestRatePercent > 0.0) {
                    val interest = (bal * ((orderedDebts[i].annualInterestRatePercent / 100.0) / 12.0))
                        .roundToLong()
                        .coerceAtLeast(0L)
                    balances[i] = bal + interest
                    interestPerDebt[i] += interest
                    totalInterest += interest
                }
            }

            // 2. Compute monthly payment pool (with or without freed minimum payment rollover)
            var remainingPool = if (autoRolloverFreedPayments) {
                totalMonthlyCommitment
            } else {
                val activeMinimums = orderedDebts.indices
                    .filter { balances[it] > 0L }
                    .sumOf { orderedDebts[it].minimumPaymentToman }
                activeMinimums + extraMonthlyPaymentToman
            }
            var monthPayment = 0L
            for (i in orderedDebts.indices) {
                val bal = balances[i]
                if (bal > 0L && remainingPool > 0L) {
                    val requiredMin = minOf(bal, orderedDebts[i].minimumPaymentToman)
                    val actualPaid = minOf(requiredMin, remainingPool)
                    balances[i] = (bal - actualPaid).coerceAtLeast(0L)
                    paidPerDebt[i] += actualPaid
                    monthPayment += actualPaid
                    totalPaid += actualPaid
                    remainingPool -= actualPaid
                }
            }

            // 3. Direct 100% of remaining pool (extra payment + rolled-over minimums) in strategy priority order
            for (i in orderedDebts.indices) {
                if (remainingPool <= 0L) break
                val bal = balances[i]
                if (bal > 0L) {
                    val attack = minOf(bal, remainingPool)
                    balances[i] = (bal - attack).coerceAtLeast(0L)
                    paidPerDebt[i] += attack
                    monthPayment += attack
                    totalPaid += attack
                    remainingPool -= attack
                }
            }

            // 4. Mark any debts cleared this month
            for (i in orderedDebts.indices) {
                if (balances[i] == 0L && payoffMonthPerDebt[i] == -1) {
                    payoffMonthPerDebt[i] = month
                    clearedCount += 1
                }
            }

            val dateJalali = JalaliCalendarEngine.addJalaliMonths(startDateJalali, month)
            val parsed = JalaliCalendarEngine.parseJalali(dateJalali)
            curve.add(
                StrategyMonthlyBalancePoint(
                    monthIndex = month,
                    dateJalali = dateJalali,
                    monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsed.year, parsed.month),
                    remainingBalanceToman = balances.sum(),
                    cumulativeInterestToman = totalInterest,
                    paymentThisMonthToman = monthPayment,
                    clearedCount = clearedCount
                )
            )
        }

        val reachedCap = balances.any { it > 0L }
        val debtFreeDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, month)
        val parsedEnd = JalaliCalendarEngine.parseJalali(debtFreeDate)
        val debtFreeLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedEnd.year, parsedEnd.month)

        val milestones = orderedDebts.mapIndexed { idx, debt ->
            val pMonth = payoffMonthPerDebt[idx].let { if (it <= 0) month else it }
            val pDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, pMonth)
            val pParsed = JalaliCalendarEngine.parseJalali(pDate)
            DebtStrategyPayoffMilestone(
                rank = idx + 1,
                debt = debt,
                payoffMonthIndex = pMonth,
                payoffDateJalali = pDate,
                payoffMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(pParsed.year, pParsed.month),
                totalInterestPaidToman = interestPerDebt[idx],
                totalPaidToman = paidPerDebt[idx],
                rolloverFreedPaymentToman = debt.minimumPaymentToman
            )
        }.sortedWith(compareBy<DebtStrategyPayoffMilestone> { it.payoffMonthIndex }.thenBy { it.rank })
            .mapIndexed { sortedIdx, milestone -> milestone.copy(rank = sortedIdx + 1) }

        return SingleStrategyProjection(
            strategy = strategy,
            monthsToDebtFree = month,
            debtFreeDateJalali = debtFreeDate,
            debtFreeMonthLabelFa = debtFreeLabel,
            totalInterestPaidToman = totalInterest,
            totalAmountPaidToman = totalPaid,
            interestSavedVsMinimumOnlyToman = (baselineInterest - totalInterest).coerceAtLeast(0L),
            monthsSavedVsMinimumOnly = (baselineMonths - month).coerceAtLeast(0),
            milestones = milestones,
            monthlyCurve = curve,
            reachedSimulationCap = reachedCap
        )
    }
}
