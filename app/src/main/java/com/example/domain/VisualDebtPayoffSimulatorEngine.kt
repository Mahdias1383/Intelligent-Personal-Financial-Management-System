package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Ordering strategy used by the Visual Debt Payoff Simulator to allocate
 * extra monthly payments and rolled-over freed payments across active debts.
 */
enum class PayoffSimulatorStrategy(val labelFa: String, val subtitleFa: String) {
    AVALANCHE(
        labelFa = "روش بهمن (کمترین سود)",
        subtitleFa = "اولویت پرداخت مازاد با بالاترین نرخ سود سالانه"
    ),
    SNOWBALL(
        labelFa = "روش گلوله برفی (سریع‌ترین حذف)",
        subtitleFa = "اولویت پرداخت مازاد با کمترین مانده بدهی"
    )
}

/**
 * Normalized active debt input item used for multi-debt payoff timeline simulation.
 */
data class SimulatableDebtItem(
    val id: Long,
    val title: String,
    val balanceToman: Long,
    val annualInterestRatePercent: Double,
    val minimumMonthlyPaymentToman: Long
)

/**
 * Synchronized monthly point comparing Baseline vs. Accelerated total remaining debt
 * along with exact debt-free milestones reached on that month.
 */
data class DebtPayoffTimelinePoint(
    val monthIndex: Int,
    val dateJalali: String,
    val monthLabelFa: String,
    val baselineTotalRemainingToman: Long,
    val acceleratedTotalRemainingToman: Long,
    val cumulativeInterestSavedToman: Long,
    val debtsPaidOffThisMonth: List<String>,
    val activeDebtsRemainingCount: Int
)

/**
 * Per-debt visual Gantt timeline comparison showing Baseline vs. Accelerated payoff months,
 * exact Shamsi payoff dates, months shaved off, and interest saved on that debt.
 */
data class DebtPayoffMilestoneBar(
    val debtId: Long,
    val title: String,
    val startingBalanceToman: Long,
    val annualInterestRatePercent: Double,
    val minimumMonthlyPaymentToman: Long,
    val baselinePayoffMonth: Int,
    val baselinePayoffDateFa: String,
    val acceleratedPayoffMonth: Int,
    val acceleratedPayoffDateFa: String,
    val monthsSavedForDebt: Int,
    val interestSavedForDebtToman: Long,
    val payoffOrderRank: Int
)

/**
 * Quick comparison card for preset extra monthly payment amounts.
 */
data class PayoffScenarioSnapshot(
    val extraMonthlyToman: Long,
    val acceleratedMonths: Int,
    val monthsSaved: Int,
    val interestSavedToman: Long,
    val freedomDateLabelFa: String
)

/**
 * Full output of the multi-debt Visual Debt Payoff Simulator.
 */
data class VisualDebtPayoffSimulationResult(
    val strategy: PayoffSimulatorStrategy,
    val rolloverFreedPayments: Boolean,
    val startDateJalali: String,
    val totalStartingDebtToman: Long,
    val baseTotalMinimumMonthlyToman: Long,
    val extraMonthlyPaymentToman: Long,
    val oneTimeLumpSumToman: Long,
    val newTotalMonthlyOutflowToman: Long,
    val baselineTotalMonths: Int,
    val acceleratedTotalMonths: Int,
    val monthsSaved: Int,
    val timeSavedPercent: Int,
    val baselineDebtFreeDateJalali: String,
    val baselineDebtFreeLabelFa: String,
    val acceleratedDebtFreeDateJalali: String,
    val acceleratedDebtFreeLabelFa: String,
    val baselineTotalInterestToman: Long,
    val acceleratedTotalInterestToman: Long,
    val totalInterestSavedToman: Long,
    val monthlyTimeline: List<DebtPayoffTimelinePoint>,
    val debtMilestones: List<DebtPayoffMilestoneBar>,
    val quickScenarios: List<PayoffScenarioSnapshot>
)

/**
 * Pure-JVM multi-debt payoff timeline simulation engine.
 *
 * Runs parallel month-by-month amortization simulations across every active debt in the user's
 * portfolio (Baseline with minimum payments vs. Accelerated with extra monthly payments,
 * optional one-time lump-sum boost, Avalanche/Snowball prioritization, and optional freed-payment rollover).
 */
object VisualDebtPayoffSimulatorEngine {

    private const val MAX_SIMULATION_MONTHS = 360

    /**
     * Extracts simulatable active debts from stored Room obligations & installments,
     * excluding receivables and fully paid debts.
     */
    fun extractActiveDebts(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>
    ): List<SimulatableDebtItem> {
        val instByOb = installments.groupBy { it.obligationId }
        val result = mutableListOf<SimulatableDebtItem>()

        for (ob in obligations) {
            if (ob.categoryEnum.isReceivable) continue
            val obInsts = instByOb[ob.id].orEmpty()
            val unpaid = obInsts.filter {
                it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L
            }
            val remainingBalance = unpaid.sumOf { it.remainingToman }
            if (remainingBalance <= 0L) continue

            val minMonthly = (remainingBalance / unpaid.size.coerceAtLeast(1))
                .coerceAtLeast(250_000L)
                .coerceAtMost(remainingBalance)

            val totalPayable = obInsts.sumOf { it.effectiveTotalToman }
            val inferredApr = if (ob.principalAmountToman > 0L && totalPayable > ob.principalAmountToman) {
                val profitRatio = (totalPayable - ob.principalAmountToman).toDouble() /
                    ob.principalAmountToman.toDouble()
                val years = (obInsts.size.coerceAtLeast(1) / 12.0).coerceAtLeast(0.5)
                (((profitRatio / years) * 100.0) * 10.0).roundToInt() / 10.0
            } else {
                0.0
            }.coerceIn(0.0, 48.0)

            result += SimulatableDebtItem(
                id = ob.id,
                title = ob.title,
                balanceToman = remainingBalance,
                annualInterestRatePercent = inferredApr,
                minimumMonthlyPaymentToman = minMonthly
            )
        }
        return result
    }

    /**
     * Runs both Baseline (minimum payments only, no rollover) and Accelerated (extra monthly payment,
     * optional lump sum, strategy prioritization, optional rollover) multi-debt simulations.
     */
    fun simulate(
        debts: List<SimulatableDebtItem>,
        extraMonthlyPaymentToman: Long,
        oneTimeLumpSumToman: Long = 0L,
        strategy: PayoffSimulatorStrategy = PayoffSimulatorStrategy.AVALANCHE,
        rolloverFreedPayments: Boolean = true,
        startDateJalali: String = JalaliCalendarEngine.todayJalali(),
        includeQuickScenarios: Boolean = true
    ): VisualDebtPayoffSimulationResult {
        val validDebts = debts.filter { it.balanceToman > 0L }
        val safeExtra = extraMonthlyPaymentToman.coerceAtLeast(0L)
        val parsedStart = JalaliCalendarEngine.parseJalali(startDateJalali)
        val startMonthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedStart.year, parsedStart.month)

        if (validDebts.isEmpty()) {
            return VisualDebtPayoffSimulationResult(
                strategy = strategy,
                rolloverFreedPayments = rolloverFreedPayments,
                startDateJalali = startDateJalali,
                totalStartingDebtToman = 0L,
                baseTotalMinimumMonthlyToman = 0L,
                extraMonthlyPaymentToman = safeExtra,
                oneTimeLumpSumToman = 0L,
                newTotalMonthlyOutflowToman = safeExtra,
                baselineTotalMonths = 0,
                acceleratedTotalMonths = 0,
                monthsSaved = 0,
                timeSavedPercent = 0,
                baselineDebtFreeDateJalali = startDateJalali,
                baselineDebtFreeLabelFa = startMonthLabel,
                acceleratedDebtFreeDateJalali = startDateJalali,
                acceleratedDebtFreeLabelFa = startMonthLabel,
                baselineTotalInterestToman = 0L,
                acceleratedTotalInterestToman = 0L,
                totalInterestSavedToman = 0L,
                monthlyTimeline = emptyList(),
                debtMilestones = emptyList(),
                quickScenarios = emptyList()
            )
        }

        val totalStarting = validDebts.sumOf { it.balanceToman }
        val safeLump = oneTimeLumpSumToman.coerceIn(0L, totalStarting)
        val baseMinTotal = validDebts.sumOf { normalizedMinimumPayment(it) }

        val baselineRun = runPortfolioSimulation(
            debts = validDebts,
            extraMonthlyToman = 0L,
            lumpSumToman = 0L,
            strategy = strategy,
            rolloverFreedPayments = false
        )
        val acceleratedRun = runPortfolioSimulation(
            debts = validDebts,
            extraMonthlyToman = safeExtra,
            lumpSumToman = safeLump,
            strategy = strategy,
            rolloverFreedPayments = rolloverFreedPayments
        )

        val baselineMonths = baselineRun.totalMonths
        val acceleratedMonths = acceleratedRun.totalMonths
        val monthsSaved = (baselineMonths - acceleratedMonths).coerceAtLeast(0)
        val timeSavedPct = if (baselineMonths > 0) {
            ((monthsSaved.toDouble() / baselineMonths.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        val baseFreeDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, baselineMonths)
        val baseFreeParsed = JalaliCalendarEngine.parseJalali(baseFreeDate)
        val baseFreeLabel = JalaliCalendarEngine.formatJalaliMonthYear(baseFreeParsed.year, baseFreeParsed.month)

        val accelFreeDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, acceleratedMonths)
        val accelFreeParsed = JalaliCalendarEngine.parseJalali(accelFreeDate)
        val accelFreeLabel = JalaliCalendarEngine.formatJalaliMonthYear(accelFreeParsed.year, accelFreeParsed.month)

        val totalPlotMonths = maxOf(baselineMonths, acceleratedMonths, 1)
        val timeline = (0..totalPlotMonths).map { monthIdx ->
            val dateAtM = if (monthIdx == 0) startDateJalali else JalaliCalendarEngine.addJalaliMonths(startDateJalali, monthIdx)
            val parsedM = JalaliCalendarEngine.parseJalali(dateAtM)
            val monthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedM.year, parsedM.month)
            val baseBal = baselineRun.totalRemainingByMonth.getOrElse(monthIdx) { 0L }
            val accelBal = acceleratedRun.totalRemainingByMonth.getOrElse(monthIdx) { 0L }
            val baseCumInt = baselineRun.cumulativeInterestByMonth.getOrElse(monthIdx) { baselineRun.totalInterestToman }
            val accelCumInt = acceleratedRun.cumulativeInterestByMonth.getOrElse(monthIdx) { acceleratedRun.totalInterestToman }
            val paidOffNames = acceleratedRun.paidOffTitlesByMonth[monthIdx].orEmpty()
            val activeCount = acceleratedRun.activeCountByMonth.getOrElse(monthIdx) { 0 }

            DebtPayoffTimelinePoint(
                monthIndex = monthIdx,
                dateJalali = dateAtM,
                monthLabelFa = monthLabel,
                baselineTotalRemainingToman = baseBal,
                acceleratedTotalRemainingToman = accelBal,
                cumulativeInterestSavedToman = (baseCumInt - accelCumInt).coerceAtLeast(0L),
                debtsPaidOffThisMonth = paidOffNames,
                activeDebtsRemainingCount = activeCount
            )
        }

        // Order per-debt milestones by accelerated payoff rank
        val rankedDebts = validDebts.sortedWith(
            compareBy<SimulatableDebtItem> { acceleratedRun.payoffMonthByDebtId[it.id] ?: acceleratedMonths }
                .thenBy { it.balanceToman }
        )
        val milestones = rankedDebts.mapIndexed { idx, debt ->
            val bMonth = baselineRun.payoffMonthByDebtId[debt.id] ?: baselineMonths
            val aMonth = acceleratedRun.payoffMonthByDebtId[debt.id] ?: acceleratedMonths
            val bDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, bMonth)
            val aDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, aMonth)
            val bParsed = JalaliCalendarEngine.parseJalali(bDate)
            val aParsed = JalaliCalendarEngine.parseJalali(aDate)
            val bInt = baselineRun.interestPaidByDebtId[debt.id] ?: 0L
            val aInt = acceleratedRun.interestPaidByDebtId[debt.id] ?: 0L

            DebtPayoffMilestoneBar(
                debtId = debt.id,
                title = debt.title,
                startingBalanceToman = debt.balanceToman,
                annualInterestRatePercent = debt.annualInterestRatePercent,
                minimumMonthlyPaymentToman = normalizedMinimumPayment(debt),
                baselinePayoffMonth = bMonth,
                baselinePayoffDateFa = JalaliCalendarEngine.formatJalaliMonthYear(bParsed.year, bParsed.month),
                acceleratedPayoffMonth = aMonth,
                acceleratedPayoffDateFa = JalaliCalendarEngine.formatJalaliMonthYear(aParsed.year, aParsed.month),
                monthsSavedForDebt = (bMonth - aMonth).coerceAtLeast(0),
                interestSavedForDebtToman = (bInt - aInt).coerceAtLeast(0L),
                payoffOrderRank = idx + 1
            )
        }

        val scenarios = if (includeQuickScenarios) {
            listOf(1_000_000L, 3_000_000L, 5_000_000L, 10_000_000L).map { presetExtra ->
                val run = runPortfolioSimulation(
                    debts = validDebts,
                    extraMonthlyToman = presetExtra,
                    lumpSumToman = safeLump,
                    strategy = strategy,
                    rolloverFreedPayments = rolloverFreedPayments
                )
                val endDate = JalaliCalendarEngine.addJalaliMonths(startDateJalali, run.totalMonths)
                val endParsed = JalaliCalendarEngine.parseJalali(endDate)
                PayoffScenarioSnapshot(
                    extraMonthlyToman = presetExtra,
                    acceleratedMonths = run.totalMonths,
                    monthsSaved = (baselineMonths - run.totalMonths).coerceAtLeast(0),
                    interestSavedToman = (baselineRun.totalInterestToman - run.totalInterestToman).coerceAtLeast(0L),
                    freedomDateLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(endParsed.year, endParsed.month)
                )
            }
        } else {
            emptyList()
        }

        return VisualDebtPayoffSimulationResult(
            strategy = strategy,
            rolloverFreedPayments = rolloverFreedPayments,
            startDateJalali = startDateJalali,
            totalStartingDebtToman = totalStarting,
            baseTotalMinimumMonthlyToman = baseMinTotal,
            extraMonthlyPaymentToman = safeExtra,
            oneTimeLumpSumToman = safeLump,
            newTotalMonthlyOutflowToman = baseMinTotal + safeExtra,
            baselineTotalMonths = baselineMonths,
            acceleratedTotalMonths = acceleratedMonths,
            monthsSaved = monthsSaved,
            timeSavedPercent = timeSavedPct,
            baselineDebtFreeDateJalali = baseFreeDate,
            baselineDebtFreeLabelFa = baseFreeLabel,
            acceleratedDebtFreeDateJalali = accelFreeDate,
            acceleratedDebtFreeLabelFa = accelFreeLabel,
            baselineTotalInterestToman = baselineRun.totalInterestToman,
            acceleratedTotalInterestToman = acceleratedRun.totalInterestToman,
            totalInterestSavedToman = (baselineRun.totalInterestToman - acceleratedRun.totalInterestToman).coerceAtLeast(0L),
            monthlyTimeline = timeline,
            debtMilestones = milestones,
            quickScenarios = scenarios
        )
    }

    private fun normalizedMinimumPayment(debt: SimulatableDebtItem): Long {
        val monthlyRate = (debt.annualInterestRatePercent.coerceIn(0.0, 60.0) / 100.0) / 12.0
        val firstMonthInt = (debt.balanceToman * monthlyRate).roundToLong().coerceAtLeast(0L)
        return debt.minimumMonthlyPaymentToman
            .coerceAtLeast(firstMonthInt + 100_000L)
            .coerceAtMost(debt.balanceToman + firstMonthInt)
    }

    private data class MutableDebtState(
        val id: Long,
        val title: String,
        var balance: Long,
        val annualRatePercent: Double,
        val minPayment: Long,
        var interestPaid: Long = 0L,
        var payoffMonth: Int? = null
    )

    private data class PortfolioRunOutput(
        val totalMonths: Int,
        val totalInterestToman: Long,
        val totalRemainingByMonth: List<Long>,
        val cumulativeInterestByMonth: List<Long>,
        val activeCountByMonth: List<Int>,
        val paidOffTitlesByMonth: Map<Int, List<String>>,
        val payoffMonthByDebtId: Map<Long, Int>,
        val interestPaidByDebtId: Map<Long, Long>
    )

    private fun runPortfolioSimulation(
        debts: List<SimulatableDebtItem>,
        extraMonthlyToman: Long,
        lumpSumToman: Long,
        strategy: PayoffSimulatorStrategy,
        rolloverFreedPayments: Boolean
    ): PortfolioRunOutput {
        val states = debts.map {
            MutableDebtState(
                id = it.id,
                title = it.title,
                balance = it.balanceToman,
                annualRatePercent = it.annualInterestRatePercent.coerceIn(0.0, 60.0),
                minPayment = normalizedMinimumPayment(it)
            )
        }

        fun prioritize(active: List<MutableDebtState>): List<MutableDebtState> = when (strategy) {
            PayoffSimulatorStrategy.AVALANCHE -> active.sortedWith(
                compareByDescending<MutableDebtState> { it.annualRatePercent }
                    .thenBy { it.balance }
            )
            PayoffSimulatorStrategy.SNOWBALL -> active.sortedWith(
                compareBy<MutableDebtState> { it.balance }
                    .thenByDescending { it.annualRatePercent }
            )
        }

        val paidOffByMonth = mutableMapOf<Int, MutableList<String>>()

        // Apply optional one-time lump sum immediately at Month 0 in strategy order
        var remainingLump = lumpSumToman.coerceAtLeast(0L)
        if (remainingLump > 0L) {
            for (debt in prioritize(states.filter { it.balance > 0L })) {
                if (remainingLump <= 0L) break
                val applied = minOf(debt.balance, remainingLump)
                debt.balance -= applied
                remainingLump -= applied
                if (debt.balance == 0L && debt.payoffMonth == null) {
                    debt.payoffMonth = 0
                    paidOffByMonth.getOrPut(0) { mutableListOf() }.add(debt.title)
                }
            }
        }

        val remainingByMonth = mutableListOf<Long>()
        val cumInterestByMonth = mutableListOf<Long>()
        val activeCountByMonth = mutableListOf<Int>()

        remainingByMonth += states.sumOf { it.balance }
        cumInterestByMonth += 0L
        activeCountByMonth += states.count { it.balance > 0L }

        val totalBaselineMinimums = states.sumOf { it.minPayment }
        var month = 0
        var totalInterestAccum = 0L

        while (states.any { it.balance > 0L } && month < MAX_SIMULATION_MONTHS) {
            month += 1
            val activeThisMonth = states.filter { it.balance > 0L }

            // 1. Accrue monthly interest on each active debt
            for (debt in activeThisMonth) {
                val monthlyRate = (debt.annualRatePercent / 100.0) / 12.0
                val interest = if (monthlyRate > 0.0) {
                    (debt.balance * monthlyRate).roundToLong().coerceAtLeast(0L)
                } else {
                    0L
                }
                debt.balance += interest
                debt.interestPaid += interest
                totalInterestAccum += interest
            }

            // 2. Pay minimum payments on all active debts & compute available extra/rollover pool
            val activeMinimumSum = activeThisMonth.sumOf { it.minPayment }
            val freedRollover = if (rolloverFreedPayments) {
                (totalBaselineMinimums - activeMinimumSum).coerceAtLeast(0L)
            } else {
                0L
            }
            var extraPool = extraMonthlyToman.coerceAtLeast(0L) + freedRollover

            for (debt in activeThisMonth) {
                val paidMin = minOf(debt.balance, debt.minPayment)
                debt.balance -= paidMin
                // Any unused portion of this debt's minimum (final month partial) rolls into extraPool if rollover enabled
                if (rolloverFreedPayments && paidMin < debt.minPayment) {
                    extraPool += (debt.minPayment - paidMin)
                }
                if (debt.balance == 0L && debt.payoffMonth == null) {
                    debt.payoffMonth = month
                    paidOffByMonth.getOrPut(month) { mutableListOf() }.add(debt.title)
                }
            }

            // 3. Attack remaining debts with extraPool in chosen strategy order (Avalanche or Snowball)
            if (extraPool > 0L) {
                for (debt in prioritize(states.filter { it.balance > 0L })) {
                    if (extraPool <= 0L) break
                    val extraPaid = minOf(debt.balance, extraPool)
                    debt.balance -= extraPaid
                    extraPool -= extraPaid
                    if (debt.balance == 0L && debt.payoffMonth == null) {
                        debt.payoffMonth = month
                        paidOffByMonth.getOrPut(month) { mutableListOf() }.add(debt.title)
                    }
                }
            }

            remainingByMonth += states.sumOf { it.balance }
            cumInterestByMonth += totalInterestAccum
            activeCountByMonth += states.count { it.balance > 0L }
        }

        return PortfolioRunOutput(
            totalMonths = month,
            totalInterestToman = totalInterestAccum,
            totalRemainingByMonth = remainingByMonth,
            cumulativeInterestByMonth = cumInterestByMonth,
            activeCountByMonth = activeCountByMonth,
            paidOffTitlesByMonth = paidOffByMonth,
            payoffMonthByDebtId = states.associate { it.id to (it.payoffMonth ?: month) },
            interestPaidByDebtId = states.associate { it.id to it.interestPaid }
        )
    }
}
