package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Playback / projection mode for the Interactive Debt Payoff Milestones Timeline.
 */
enum class TimelineAccelerationMode(
    val labelFa: String,
    val shortBadgeFa: String
) {
    SCHEDULED(
        labelFa = "برنامه فعلی اقساط",
        shortBadgeFa = "برنامه فعلی"
    ),
    SNOWBALL(
        labelFa = "شتاب گلوله برفی",
        shortBadgeFa = "گلوله برفی"
    ),
    AVALANCHE(
        labelFa = "شتاب بهمن بدهی",
        shortBadgeFa = "بهمن بدهی"
    )
}

/**
 * Filter modes for browsing monthly nodes in the interactive debt timeline.
 */
enum class DebtTimelineFilterMode(val labelFa: String) {
    ALL_MONTHS("همه ماه‌ها"),
    PAYOFF_MILESTONES_ONLY("فقط ماه‌های تسویه"),
    CURRENT_YEAR_ONLY("سال جاری")
}

/**
 * Summary of a single active debt's payoff trajectory and exact final payoff month.
 */
data class ActiveLoanPayoffSummary(
    val obligation: ObligationEntity,
    val counterpartyName: String,
    val categoryLabelFa: String,
    val accentColorHex: Long,
    val totalPayableToman: Long,
    val paidSoFarToman: Long,
    val remainingBalanceToman: Long,
    val unpaidInstallmentsCount: Int,
    val totalInstallmentsCount: Int,
    val typicalMonthlyPaymentToman: Long,
    val estimatedAnnualRatePercent: Double,
    val scheduledPayoffMonthIndex: Int,
    val scheduledPayoffYearMonth: String,
    val scheduledPayoffMonthLabelFa: String,
    val payoffMonthIndex: Int,
    val payoffYearMonth: String,
    val payoffMonthLabelFa: String,
    val payoffDateJalali: String,
    val monthsSavedByAcceleration: Int,
    val progressRatio: Float,
    val overdueCount: Int,
    val overdueAmountToman: Long
)

/**
 * Highlight record for a specific loan reaching zero balance inside a given month.
 */
data class LoanPayoffHighlight(
    val obligationId: Long,
    val titleFa: String,
    val counterpartyName: String,
    val categoryLabelFa: String,
    val accentColorHex: Long,
    val freedMonthlyPaymentToman: Long,
    val originalRemainingAtStartToman: Long,
    val payoffDateJalali: String,
    val monthsSavedByAcceleration: Int
)

/**
 * Individual debt installment or accelerated payment scheduled inside a monthly milestone node.
 */
data class MonthlyDebtPaymentEntry(
    val obligationId: Long,
    val obligationTitleFa: String,
    val counterpartyName: String,
    val accentColorHex: Long,
    val installmentId: Long?,
    val installmentNumber: Int?,
    val totalInstallmentsCount: Int,
    val dueDateJalali: String,
    val amountToman: Long,
    val extraAcceleratedToman: Long,
    val remainingLoanBalanceAfterToman: Long,
    val isFinalPayoffPayment: Boolean,
    val isOverdueCarryover: Boolean,
    val backingInstallment: InstallmentEntity?
)

/**
 * Single monthly node along the interactive Debt Payoff Milestones Timeline.
 */
data class MonthlyTimelineMilestone(
    val monthIndex: Int,
    val year: Int,
    val month: Int,
    val yearMonth: String,
    val monthLabelFa: String,
    val shortMonthNameFa: String,
    val seasonFa: String,
    val isCurrentMonth: Boolean,
    val isPayoffMilestoneMonth: Boolean,
    val isDebtFreeMonth: Boolean,
    val crossedProgressThresholdPercent: Int?,
    val duePayments: List<MonthlyDebtPaymentEntry>,
    val paidOffLoans: List<LoanPayoffHighlight>,
    val totalDueThisMonthToman: Long,
    val freedMonthlyCashflowThisMonthToman: Long,
    val cumulativeFreedCashflowToman: Long,
    val remainingPortfolioBalanceAfterMonthToman: Long,
    val activeLoansCountBeforeMonth: Int,
    val activeLoansCountAfterMonth: Int,
    val portfolioPayoffPercentAfterMonth: Float,
    val overdueCarryoverCount: Int,
    val overdueCarryoverToman: Long
)

/**
 * Complete computed snapshot powering both the compact Dashboard/Portfolio Timeline Card
 * and the full-screen Interactive Debt Payoff Milestones Timeline Modal.
 */
data class ActiveDebtMilestonesTimelineReport(
    val todayJalali: String,
    val currentYear: Int,
    val startYearMonth: String,
    val debtFreeYearMonth: String,
    val debtFreeMonthLabelFa: String,
    val totalMonthsToDebtFree: Int,
    val scheduledMonthsToDebtFree: Int,
    val monthsSavedVsScheduled: Int,
    val activeLoansCount: Int,
    val totalRemainingDebtToman: Long,
    val totalMonthlyCommitmentNowToman: Long,
    val accelerationMode: TimelineAccelerationMode,
    val extraMonthlyPaymentToman: Long,
    val loanPayoffSummaries: List<ActiveLoanPayoffSummary>,
    val monthlyMilestones: List<MonthlyTimelineMilestone>,
    val availableYears: List<Int>,
    val isHorizonExtendedWithMilestoneJumps: Boolean
) {
    val payoffMilestoneMonths: List<MonthlyTimelineMilestone>
        get() = monthlyMilestones.filter { it.isPayoffMilestoneMonth || it.isDebtFreeMonth }

    val nextLoanPayoff: ActiveLoanPayoffSummary?
        get() = loanPayoffSummaries.firstOrNull()

    val hasActiveDebts: Boolean
        get() = activeLoansCount > 0 && monthlyMilestones.isNotEmpty()
}

/**
 * Pure JVM domain engine that projects exact monthly debt milestones across all active
 * liabilities using canonical Solar Hijri (Jalali) calendar months, pinpointing the exact
 * months when each specific loan reaches zero balance and when the entire portfolio becomes debt-free.
 */
object ActiveDebtMilestonesTimelineEngine {

    private const val CONTINUOUS_HORIZON_MONTHS = 120
    private const val MAX_SIMULATION_MONTHS = 180

    private val DISTINCT_LOAN_PALETTE = listOf(
        0xFF0F766E, // Deep Teal
        0xFF2563EB, // Cobalt Blue
        0xFFD97706, // Warm Amber
        0xFF7C3AED, // Vivid Violet
        0xFF059669, // Emerald
        0xFFDC2626, // Crimson Coral
        0xFF0891B2, // Cyan
        0xFFCA8A04  // Gold Ochre
    )

    private data class PreparedActiveLoan(
        val obligation: ObligationEntity,
        val counterpartyName: String,
        val categoryLabelFa: String,
        val accentColorHex: Long,
        val totalPayableToman: Long,
        val paidSoFarToman: Long,
        val remainingBalanceToman: Long,
        val unpaidInstallments: List<InstallmentEntity>,
        val totalInstallmentsCount: Int,
        val typicalMonthlyPaymentToman: Long,
        val estimatedAnnualRatePercent: Double,
        val scheduledPayoffMonthIndex: Int,
        val scheduledPayoffDateJalali: String,
        val overdueCount: Int,
        val overdueAmountToman: Long,
        val installmentsByMonthIndex: Map<Int, List<InstallmentEntity>>
    )

    fun buildTimelineReport(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        loanCategories: List<LoanCategoryEntity> = emptyList(),
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        accelerationMode: TimelineAccelerationMode = TimelineAccelerationMode.SCHEDULED,
        extraMonthlyPaymentToman: Long = 0L
    ): ActiveDebtMilestonesTimelineReport {
        val today = JalaliCalendarEngine.parseJalali(todayJalali)
        val startYearMonth = JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
        val safeExtra = extraMonthlyPaymentToman.coerceAtLeast(0L)

        val counterpartyById = counterparties.associateBy { it.id }
        val customCategoryById = loanCategories.associateBy { it.id }
        val installmentsByObligation = installments.groupBy { it.obligationId }

        val activeDebts = obligations
            .filter { !it.categoryEnum.isReceivable }
            .mapIndexedNotNull { index, ob ->
                val allInsts = installmentsByObligation[ob.id]
                    .orEmpty()
                    .sortedWith(compareBy<InstallmentEntity> { it.dueDateJalali }.thenBy { it.installmentNumber })

                val unpaid = allInsts.filter {
                    it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L
                }
                if (unpaid.isEmpty()) return@mapIndexedNotNull null

                val remaining = unpaid.sumOf { it.remainingToman }
                val totalPayable = max(
                    allInsts.sumOf { it.effectiveTotalToman },
                    max(ob.netPayableToman, remaining)
                )
                val paidSoFar = (totalPayable - remaining).coerceAtLeast(0L)
                val counterparty = counterpartyById[ob.counterpartyId]
                val customCat = ob.customCategoryId?.let { customCategoryById[it] }

                val categoryLabel = customCat?.name ?: ob.categoryEnum.shortLabelFa
                val resolvedTag = LoanColorTagEngine.resolveTag(ob)
                val resolvedColor = when {
                    resolvedTag.isExplicitCustomColor -> resolvedTag.colorHex
                    resolvedTag.scope != com.example.data.LoanOwnershipScope.PERSONAL -> resolvedTag.colorHex
                    customCat != null -> customCat.colorHex
                    else -> DISTINCT_LOAN_PALETTE[index % DISTINCT_LOAN_PALETTE.size]
                }

                var overdueCount = 0
                var overdueAmount = 0L
                val bucketed = mutableMapOf<Int, MutableList<InstallmentEntity>>()

                unpaid.forEach { inst ->
                    val parsedDue = JalaliCalendarEngine.parseJalali(inst.dueDateJalali)
                    val rawDelta = ((parsedDue.year - today.year) * 12) + (parsedDue.month - today.month)
                    val isPastDueDate = JalaliCalendarEngine.diffJalaliDays(today.formatCanonical(), inst.dueDateJalali) < 0
                    val isOverdue = rawDelta < 0 || inst.statusEnum == InstallmentStatus.OVERDUE || isPastDueDate
                    if (isOverdue) {
                        overdueCount++
                        overdueAmount += inst.remainingToman
                    }
                    val targetMonthIdx = rawDelta.coerceAtLeast(0)
                    bucketed.getOrPut(targetMonthIdx) { mutableListOf() }.add(inst)
                }

                val lastUnpaid = unpaid.last()
                val scheduledPayoffMonthIdx = bucketed.keys.maxOrNull() ?: 0
                val typicalMonthly = computeTypicalMonthlyPayment(ob, unpaid)
                val estimatedApr = estimateAnnualRatePercent(ob, unpaid.size)

                PreparedActiveLoan(
                    obligation = ob,
                    counterpartyName = counterparty?.name ?: "تامین‌کننده نامشخص",
                    categoryLabelFa = categoryLabel,
                    accentColorHex = resolvedColor,
                    totalPayableToman = totalPayable,
                    paidSoFarToman = paidSoFar,
                    remainingBalanceToman = remaining,
                    unpaidInstallments = unpaid,
                    totalInstallmentsCount = max(allInsts.size, ob.installmentCount.coerceAtLeast(unpaid.size)),
                    typicalMonthlyPaymentToman = typicalMonthly,
                    estimatedAnnualRatePercent = estimatedApr,
                    scheduledPayoffMonthIndex = scheduledPayoffMonthIdx,
                    scheduledPayoffDateJalali = lastUnpaid.dueDateJalali,
                    overdueCount = overdueCount,
                    overdueAmountToman = overdueAmount,
                    installmentsByMonthIndex = bucketed
                )
            }

        if (activeDebts.isEmpty()) {
            return ActiveDebtMilestonesTimelineReport(
                todayJalali = today.formatCanonical(),
                currentYear = today.year,
                startYearMonth = startYearMonth,
                debtFreeYearMonth = startYearMonth,
                debtFreeMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(today.year, today.month),
                totalMonthsToDebtFree = 0,
                scheduledMonthsToDebtFree = 0,
                monthsSavedVsScheduled = 0,
                activeLoansCount = 0,
                totalRemainingDebtToman = 0L,
                totalMonthlyCommitmentNowToman = 0L,
                accelerationMode = accelerationMode,
                extraMonthlyPaymentToman = safeExtra,
                loanPayoffSummaries = emptyList(),
                monthlyMilestones = emptyList(),
                availableYears = listOf(today.year),
                isHorizonExtendedWithMilestoneJumps = false
            )
        }

        val scheduledMaxMonthIdx = activeDebts.maxOf { it.scheduledPayoffMonthIndex }

        return if (accelerationMode == TimelineAccelerationMode.SCHEDULED) {
            buildScheduledTimeline(
                today = today,
                startYearMonth = startYearMonth,
                activeDebts = activeDebts,
                scheduledMaxMonthIdx = scheduledMaxMonthIdx
            )
        } else {
            buildAcceleratedTimeline(
                today = today,
                startYearMonth = startYearMonth,
                activeDebts = activeDebts,
                scheduledMaxMonthIdx = scheduledMaxMonthIdx,
                mode = accelerationMode,
                extraMonthlyPaymentToman = safeExtra
            )
        }
    }

    private fun buildScheduledTimeline(
        today: com.example.core.JalaliDate,
        startYearMonth: String,
        activeDebts: List<PreparedActiveLoan>,
        scheduledMaxMonthIdx: Int
    ): ActiveDebtMilestonesTimelineReport {
        val totalStartingRemaining = activeDebts.sumOf { it.remainingBalanceToman }.coerceAtLeast(1L)
        val loanRunningBalances = activeDebts.associate { it.obligation.id to it.remainingBalanceToman }.toMutableMap()
        val loanCompleted = mutableSetOf<Long>()

        val milestoneMonthsToEmit = buildMonthIndexSequence(
            maxMonthIdx = scheduledMaxMonthIdx,
            mandatoryMilestoneIndices = activeDebts.map { it.scheduledPayoffMonthIndex }.toSet()
        )
        val isExtendedWithJumps = scheduledMaxMonthIdx >= CONTINUOUS_HORIZON_MONTHS

        val monthlyNodes = mutableListOf<MonthlyTimelineMilestone>()
        var cumulativeFreedCashflow = 0L
        val crossedThresholds = mutableSetOf<Int>()
        val thresholds = listOf(25, 50, 75, 100)

        var previousProcessedMonth = -1
        for (monthIdx in milestoneMonthsToEmit) {
            // If we jumped across intermediate non-milestone months beyond the 120-month window,
            // deduct any installments scheduled in the skipped months so balances stay mathematically exact.
            if (monthIdx > previousProcessedMonth + 1) {
                for (skippedIdx in (previousProcessedMonth + 1) until monthIdx) {
                    activeDebts.forEach { loan ->
                        val skippedInsts = loan.installmentsByMonthIndex[skippedIdx].orEmpty()
                        if (skippedInsts.isNotEmpty()) {
                            val skippedSum = skippedInsts.sumOf { it.remainingToman }
                            val currentBal = loanRunningBalances[loan.obligation.id] ?: 0L
                            loanRunningBalances[loan.obligation.id] = (currentBal - skippedSum).coerceAtLeast(0L)
                        }
                    }
                }
            }
            previousProcessedMonth = monthIdx

            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, monthIdx)
            val ym = JalaliCalendarEngine.formatMonthPrefix(y, m)
            val activeCountBefore = activeDebts.count { it.obligation.id !in loanCompleted }

            val dueEntries = mutableListOf<MonthlyDebtPaymentEntry>()
            val paidOffThisMonth = mutableListOf<LoanPayoffHighlight>()
            var totalDueMonth = 0L
            var freedThisMonth = 0L
            var overdueCarryCount = 0
            var overdueCarryToman = 0L

            activeDebts.forEach { loan ->
                val instsInMonth = loan.installmentsByMonthIndex[monthIdx].orEmpty()
                if (instsInMonth.isNotEmpty()) {
                    val lastUnpaidId = loan.unpaidInstallments.lastOrNull()?.id
                    instsInMonth.forEach { inst ->
                        val amt = inst.remainingToman
                        val prevBal = loanRunningBalances[loan.obligation.id] ?: 0L
                        val afterBal = (prevBal - amt).coerceAtLeast(0L)
                        loanRunningBalances[loan.obligation.id] = afterBal

                        val parsedDue = JalaliCalendarEngine.parseJalali(inst.dueDateJalali)
                        val isOverdueCarry = monthIdx == 0 && (
                            ((parsedDue.year - today.year) * 12) + (parsedDue.month - today.month) < 0 ||
                                JalaliCalendarEngine.diffJalaliDays(today.formatCanonical(), inst.dueDateJalali) < 0 ||
                                inst.statusEnum == InstallmentStatus.OVERDUE
                            )
                        if (isOverdueCarry) {
                            overdueCarryCount++
                            overdueCarryToman += amt
                        }

                        val isFinalInst = (inst.id == lastUnpaidId && monthIdx == loan.scheduledPayoffMonthIndex) ||
                            (afterBal == 0L && monthIdx == loan.scheduledPayoffMonthIndex)

                        dueEntries.add(
                            MonthlyDebtPaymentEntry(
                                obligationId = loan.obligation.id,
                                obligationTitleFa = loan.obligation.title,
                                counterpartyName = loan.counterpartyName,
                                accentColorHex = loan.accentColorHex,
                                installmentId = inst.id,
                                installmentNumber = inst.installmentNumber,
                                totalInstallmentsCount = loan.totalInstallmentsCount,
                                dueDateJalali = inst.dueDateJalali,
                                amountToman = amt,
                                extraAcceleratedToman = 0L,
                                remainingLoanBalanceAfterToman = afterBal,
                                isFinalPayoffPayment = isFinalInst,
                                isOverdueCarryover = isOverdueCarry,
                                backingInstallment = inst
                            )
                        )
                        totalDueMonth += amt
                    }

                    if (monthIdx == loan.scheduledPayoffMonthIndex && loan.obligation.id !in loanCompleted) {
                        loanCompleted.add(loan.obligation.id)
                        loanRunningBalances[loan.obligation.id] = 0L
                        freedThisMonth += loan.typicalMonthlyPaymentToman
                        paidOffThisMonth.add(
                            LoanPayoffHighlight(
                                obligationId = loan.obligation.id,
                                titleFa = loan.obligation.title,
                                counterpartyName = loan.counterpartyName,
                                categoryLabelFa = loan.categoryLabelFa,
                                accentColorHex = loan.accentColorHex,
                                freedMonthlyPaymentToman = loan.typicalMonthlyPaymentToman,
                                originalRemainingAtStartToman = loan.remainingBalanceToman,
                                payoffDateJalali = loan.scheduledPayoffDateJalali,
                                monthsSavedByAcceleration = 0
                            )
                        )
                    }
                }
            }

            cumulativeFreedCashflow += freedThisMonth
            val portfolioRemainingAfter = loanRunningBalances.values.sum().coerceAtLeast(0L)
            val activeCountAfter = activeDebts.count { it.obligation.id !in loanCompleted }
            val payoffPct = ((totalStartingRemaining - portfolioRemainingAfter).toDouble() / totalStartingRemaining.toDouble())
                .toFloat()
                .coerceIn(0f, 1f)
            val pctInt = (payoffPct * 100f).toInt()
            var newlyCrossed: Int? = null
            for (t in thresholds) {
                if (pctInt >= t && t !in crossedThresholds) {
                    crossedThresholds.add(t)
                    newlyCrossed = t
                }
            }
            val isDebtFree = activeCountAfter == 0 && portfolioRemainingAfter == 0L && monthIdx == scheduledMaxMonthIdx

            monthlyNodes.add(
                MonthlyTimelineMilestone(
                    monthIndex = monthIdx,
                    year = y,
                    month = m,
                    yearMonth = ym,
                    monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(y, m),
                    shortMonthNameFa = JalaliCalendarEngine.getMonthName(m),
                    seasonFa = JalaliCalendarEngine.getSeasonName(m),
                    isCurrentMonth = monthIdx == 0,
                    isPayoffMilestoneMonth = paidOffThisMonth.isNotEmpty(),
                    isDebtFreeMonth = isDebtFree,
                    crossedProgressThresholdPercent = newlyCrossed,
                    duePayments = dueEntries.sortedWith(
                        compareByDescending<MonthlyDebtPaymentEntry> { it.isFinalPayoffPayment }
                            .thenBy { it.dueDateJalali }
                    ),
                    paidOffLoans = paidOffThisMonth.sortedByDescending { it.freedMonthlyPaymentToman },
                    totalDueThisMonthToman = totalDueMonth,
                    freedMonthlyCashflowThisMonthToman = freedThisMonth,
                    cumulativeFreedCashflowToman = cumulativeFreedCashflow,
                    remainingPortfolioBalanceAfterMonthToman = portfolioRemainingAfter,
                    activeLoansCountBeforeMonth = activeCountBefore,
                    activeLoansCountAfterMonth = activeCountAfter,
                    portfolioPayoffPercentAfterMonth = payoffPct,
                    overdueCarryoverCount = overdueCarryCount,
                    overdueCarryoverToman = overdueCarryToman
                )
            )
        }

        val summaries = activeDebts
            .map { loan ->
                val (py, pm) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, loan.scheduledPayoffMonthIndex)
                val pym = JalaliCalendarEngine.formatMonthPrefix(py, pm)
                val pLabel = JalaliCalendarEngine.formatJalaliMonthYear(py, pm)
                val progress = if (loan.totalPayableToman > 0L) {
                    (loan.paidSoFarToman.toFloat() / loan.totalPayableToman.toFloat()).coerceIn(0f, 1f)
                } else 0f

                ActiveLoanPayoffSummary(
                    obligation = loan.obligation,
                    counterpartyName = loan.counterpartyName,
                    categoryLabelFa = loan.categoryLabelFa,
                    accentColorHex = loan.accentColorHex,
                    totalPayableToman = loan.totalPayableToman,
                    paidSoFarToman = loan.paidSoFarToman,
                    remainingBalanceToman = loan.remainingBalanceToman,
                    unpaidInstallmentsCount = loan.unpaidInstallments.size,
                    totalInstallmentsCount = loan.totalInstallmentsCount,
                    typicalMonthlyPaymentToman = loan.typicalMonthlyPaymentToman,
                    estimatedAnnualRatePercent = loan.estimatedAnnualRatePercent,
                    scheduledPayoffMonthIndex = loan.scheduledPayoffMonthIndex,
                    scheduledPayoffYearMonth = pym,
                    scheduledPayoffMonthLabelFa = pLabel,
                    payoffMonthIndex = loan.scheduledPayoffMonthIndex,
                    payoffYearMonth = pym,
                    payoffMonthLabelFa = pLabel,
                    payoffDateJalali = loan.scheduledPayoffDateJalali,
                    monthsSavedByAcceleration = 0,
                    progressRatio = progress,
                    overdueCount = loan.overdueCount,
                    overdueAmountToman = loan.overdueAmountToman
                )
            }
            .sortedWith(compareBy<ActiveLoanPayoffSummary> { it.payoffMonthIndex }.thenBy { it.remainingBalanceToman })

        val (dfY, dfM) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, scheduledMaxMonthIdx)
        val debtFreeYM = JalaliCalendarEngine.formatMonthPrefix(dfY, dfM)
        val debtFreeLabel = JalaliCalendarEngine.formatJalaliMonthYear(dfY, dfM)

        return ActiveDebtMilestonesTimelineReport(
            todayJalali = today.formatCanonical(),
            currentYear = today.year,
            startYearMonth = startYearMonth,
            debtFreeYearMonth = debtFreeYM,
            debtFreeMonthLabelFa = debtFreeLabel,
            totalMonthsToDebtFree = scheduledMaxMonthIdx + 1,
            scheduledMonthsToDebtFree = scheduledMaxMonthIdx + 1,
            monthsSavedVsScheduled = 0,
            activeLoansCount = activeDebts.size,
            totalRemainingDebtToman = activeDebts.sumOf { it.remainingBalanceToman },
            totalMonthlyCommitmentNowToman = activeDebts.sumOf { it.typicalMonthlyPaymentToman },
            accelerationMode = TimelineAccelerationMode.SCHEDULED,
            extraMonthlyPaymentToman = 0L,
            loanPayoffSummaries = summaries,
            monthlyMilestones = monthlyNodes,
            availableYears = monthlyNodes.map { it.year }.distinct().sorted(),
            isHorizonExtendedWithMilestoneJumps = isExtendedWithJumps
        )
    }

    private fun buildAcceleratedTimeline(
        today: com.example.core.JalaliDate,
        startYearMonth: String,
        activeDebts: List<PreparedActiveLoan>,
        scheduledMaxMonthIdx: Int,
        mode: TimelineAccelerationMode,
        extraMonthlyPaymentToman: Long
    ): ActiveDebtMilestonesTimelineReport {
        val totalStartingRemaining = activeDebts.sumOf { it.remainingBalanceToman }.coerceAtLeast(1L)
        val loanBalances = activeDebts.associate { it.obligation.id to it.remainingBalanceToman }.toMutableMap()
        val loanPaidOffMonth = mutableMapOf<Long, Int>()
        val loanPaidOffDate = mutableMapOf<Long, String>()

        val monthlyNodes = mutableListOf<MonthlyTimelineMilestone>()
        var cumulativeFreedCashflow = 0L
        val crossedThresholds = mutableSetOf<Int>()
        val thresholds = listOf(25, 50, 75, 100)

        var monthIdx = 0
        while (loanPaidOffMonth.size < activeDebts.size && monthIdx < MAX_SIMULATION_MONTHS) {
            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, monthIdx)
            val ym = JalaliCalendarEngine.formatMonthPrefix(y, m)
            val activeCountBefore = activeDebts.count { it.obligation.id !in loanPaidOffMonth }

            // 1) Base scheduled payments for every still-active loan
            val basePaymentsThisMonth = mutableMapOf<Long, Long>()
            val extraPaymentsThisMonth = mutableMapOf<Long, Long>()
            val backingInstallmentThisMonth = mutableMapOf<Long, InstallmentEntity?>()
            var overdueCarryCount = 0
            var overdueCarryToman = 0L

            activeDebts.forEach { loan ->
                if (loan.obligation.id in loanPaidOffMonth) return@forEach
                val currentBal = loanBalances[loan.obligation.id] ?: 0L
                if (currentBal <= 0L) return@forEach

                val scheduledInsts = loan.installmentsByMonthIndex[monthIdx].orEmpty()
                val scheduledDue = if (scheduledInsts.isNotEmpty()) {
                    scheduledInsts.sumOf { it.remainingToman }
                } else {
                    loan.typicalMonthlyPaymentToman
                }
                val basePay = scheduledDue.coerceAtMost(currentBal)
                basePaymentsThisMonth[loan.obligation.id] = basePay
                backingInstallmentThisMonth[loan.obligation.id] = scheduledInsts.firstOrNull()
                loanBalances[loan.obligation.id] = (currentBal - basePay).coerceAtLeast(0L)

                if (monthIdx == 0 && loan.overdueCount > 0) {
                    overdueCarryCount += loan.overdueCount
                    overdueCarryToman += loan.overdueAmountToman
                }
            }

            // 2) Rollover freed cashflow from already-paid loans + user extra monthly budget
            var accelerationPool = extraMonthlyPaymentToman + cumulativeFreedCashflow
            if (accelerationPool > 0L) {
                val orderedTargets = activeDebts
                    .filter { (loanBalances[it.obligation.id] ?: 0L) > 0L }
                    .sortedWith(
                        when (mode) {
                            TimelineAccelerationMode.SNOWBALL -> compareBy<PreparedActiveLoan> {
                                loanBalances[it.obligation.id] ?: Long.MAX_VALUE
                            }.thenByDescending { it.estimatedAnnualRatePercent }
                            TimelineAccelerationMode.AVALANCHE -> compareByDescending<PreparedActiveLoan> {
                                it.estimatedAnnualRatePercent
                            }.thenBy { loanBalances[it.obligation.id] ?: Long.MAX_VALUE }
                            TimelineAccelerationMode.SCHEDULED -> compareBy { it.scheduledPayoffMonthIndex }
                        }
                    )

                for (target in orderedTargets) {
                    if (accelerationPool <= 0L) break
                    val rem = loanBalances[target.obligation.id] ?: 0L
                    if (rem <= 0L) continue
                    val applied = accelerationPool.coerceAtMost(rem)
                    loanBalances[target.obligation.id] = (rem - applied).coerceAtLeast(0L)
                    extraPaymentsThisMonth[target.obligation.id] =
                        (extraPaymentsThisMonth[target.obligation.id] ?: 0L) + applied
                    accelerationPool -= applied
                }
            }

            // 3) Collect payment entries and exact payoffs occurring in this month
            val dueEntries = mutableListOf<MonthlyDebtPaymentEntry>()
            val paidOffThisMonth = mutableListOf<LoanPayoffHighlight>()
            var totalDueMonth = 0L
            var freedThisMonth = 0L

            activeDebts.forEach { loan ->
                val basePay = basePaymentsThisMonth[loan.obligation.id] ?: 0L
                val extraPay = extraPaymentsThisMonth[loan.obligation.id] ?: 0L
                val totalPay = basePay + extraPay
                val balAfter = loanBalances[loan.obligation.id] ?: 0L

                if (totalPay > 0L) {
                    val finishedNow = balAfter == 0L && loan.obligation.id !in loanPaidOffMonth
                    val backingInst = backingInstallmentThisMonth[loan.obligation.id]
                    val anchorDay = JalaliCalendarEngine.parseJalali(loan.scheduledPayoffDateJalali).day
                    val maxDay = JalaliCalendarEngine.getJalaliMonthLength(y, m)
                    val dateStr = backingInst?.dueDateJalali
                        ?: com.example.core.JalaliDate(y, m, anchorDay.coerceIn(1, maxDay)).formatCanonical()

                    dueEntries.add(
                        MonthlyDebtPaymentEntry(
                            obligationId = loan.obligation.id,
                            obligationTitleFa = loan.obligation.title,
                            counterpartyName = loan.counterpartyName,
                            accentColorHex = loan.accentColorHex,
                            installmentId = backingInst?.id,
                            installmentNumber = backingInst?.installmentNumber,
                            totalInstallmentsCount = loan.totalInstallmentsCount,
                            dueDateJalali = dateStr,
                            amountToman = totalPay,
                            extraAcceleratedToman = extraPay,
                            remainingLoanBalanceAfterToman = balAfter,
                            isFinalPayoffPayment = finishedNow,
                            isOverdueCarryover = monthIdx == 0 && loan.overdueCount > 0,
                            backingInstallment = backingInst
                        )
                    )
                    totalDueMonth += totalPay

                    if (finishedNow) {
                        loanPaidOffMonth[loan.obligation.id] = monthIdx
                        loanPaidOffDate[loan.obligation.id] = dateStr
                        freedThisMonth += loan.typicalMonthlyPaymentToman
                        val savedMonths = (loan.scheduledPayoffMonthIndex - monthIdx).coerceAtLeast(0)
                        paidOffThisMonth.add(
                            LoanPayoffHighlight(
                                obligationId = loan.obligation.id,
                                titleFa = loan.obligation.title,
                                counterpartyName = loan.counterpartyName,
                                categoryLabelFa = loan.categoryLabelFa,
                                accentColorHex = loan.accentColorHex,
                                freedMonthlyPaymentToman = loan.typicalMonthlyPaymentToman,
                                originalRemainingAtStartToman = loan.remainingBalanceToman,
                                payoffDateJalali = dateStr,
                                monthsSavedByAcceleration = savedMonths
                            )
                        )
                    }
                }
            }

            cumulativeFreedCashflow += freedThisMonth
            val portfolioRemainingAfter = loanBalances.values.sum().coerceAtLeast(0L)
            val activeCountAfter = activeDebts.count { it.obligation.id !in loanPaidOffMonth }
            val payoffPct = ((totalStartingRemaining - portfolioRemainingAfter).toDouble() / totalStartingRemaining.toDouble())
                .toFloat()
                .coerceIn(0f, 1f)
            val pctInt = (payoffPct * 100f).toInt()
            var newlyCrossed: Int? = null
            for (t in thresholds) {
                if (pctInt >= t && t !in crossedThresholds) {
                    crossedThresholds.add(t)
                    newlyCrossed = t
                }
            }
            val isDebtFree = activeCountAfter == 0 && portfolioRemainingAfter == 0L

            monthlyNodes.add(
                MonthlyTimelineMilestone(
                    monthIndex = monthIdx,
                    year = y,
                    month = m,
                    yearMonth = ym,
                    monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(y, m),
                    shortMonthNameFa = JalaliCalendarEngine.getMonthName(m),
                    seasonFa = JalaliCalendarEngine.getSeasonName(m),
                    isCurrentMonth = monthIdx == 0,
                    isPayoffMilestoneMonth = paidOffThisMonth.isNotEmpty(),
                    isDebtFreeMonth = isDebtFree,
                    crossedProgressThresholdPercent = newlyCrossed,
                    duePayments = dueEntries.sortedWith(
                        compareByDescending<MonthlyDebtPaymentEntry> { it.isFinalPayoffPayment }
                            .thenByDescending { it.extraAcceleratedToman }
                            .thenBy { it.dueDateJalali }
                    ),
                    paidOffLoans = paidOffThisMonth.sortedByDescending { it.freedMonthlyPaymentToman },
                    totalDueThisMonthToman = totalDueMonth,
                    freedMonthlyCashflowThisMonthToman = freedThisMonth,
                    cumulativeFreedCashflowToman = cumulativeFreedCashflow,
                    remainingPortfolioBalanceAfterMonthToman = portfolioRemainingAfter,
                    activeLoansCountBeforeMonth = activeCountBefore,
                    activeLoansCountAfterMonth = activeCountAfter,
                    portfolioPayoffPercentAfterMonth = payoffPct,
                    overdueCarryoverCount = overdueCarryCount,
                    overdueCarryoverToman = overdueCarryToman
                )
            )

            monthIdx++
        }

        val finalMonthIdx = monthlyNodes.lastOrNull()?.monthIndex ?: 0
        val summaries = activeDebts
            .map { loan ->
                val actualPayoffIdx = loanPaidOffMonth[loan.obligation.id] ?: finalMonthIdx
                val (py, pm) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, actualPayoffIdx)
                val (sy, sm) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, loan.scheduledPayoffMonthIndex)
                val progress = if (loan.totalPayableToman > 0L) {
                    (loan.paidSoFarToman.toFloat() / loan.totalPayableToman.toFloat()).coerceIn(0f, 1f)
                } else 0f

                ActiveLoanPayoffSummary(
                    obligation = loan.obligation,
                    counterpartyName = loan.counterpartyName,
                    categoryLabelFa = loan.categoryLabelFa,
                    accentColorHex = loan.accentColorHex,
                    totalPayableToman = loan.totalPayableToman,
                    paidSoFarToman = loan.paidSoFarToman,
                    remainingBalanceToman = loan.remainingBalanceToman,
                    unpaidInstallmentsCount = loan.unpaidInstallments.size,
                    totalInstallmentsCount = loan.totalInstallmentsCount,
                    typicalMonthlyPaymentToman = loan.typicalMonthlyPaymentToman,
                    estimatedAnnualRatePercent = loan.estimatedAnnualRatePercent,
                    scheduledPayoffMonthIndex = loan.scheduledPayoffMonthIndex,
                    scheduledPayoffYearMonth = JalaliCalendarEngine.formatMonthPrefix(sy, sm),
                    scheduledPayoffMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(sy, sm),
                    payoffMonthIndex = actualPayoffIdx,
                    payoffYearMonth = JalaliCalendarEngine.formatMonthPrefix(py, pm),
                    payoffMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(py, pm),
                    payoffDateJalali = loanPaidOffDate[loan.obligation.id] ?: loan.scheduledPayoffDateJalali,
                    monthsSavedByAcceleration = (loan.scheduledPayoffMonthIndex - actualPayoffIdx).coerceAtLeast(0),
                    progressRatio = progress,
                    overdueCount = loan.overdueCount,
                    overdueAmountToman = loan.overdueAmountToman
                )
            }
            .sortedWith(compareBy<ActiveLoanPayoffSummary> { it.payoffMonthIndex }.thenBy { it.remainingBalanceToman })

        val lastNode = monthlyNodes.last()
        val scheduledTotalMonths = scheduledMaxMonthIdx + 1
        val actualTotalMonths = lastNode.monthIndex + 1

        return ActiveDebtMilestonesTimelineReport(
            todayJalali = today.formatCanonical(),
            currentYear = today.year,
            startYearMonth = startYearMonth,
            debtFreeYearMonth = lastNode.yearMonth,
            debtFreeMonthLabelFa = lastNode.monthLabelFa,
            totalMonthsToDebtFree = actualTotalMonths,
            scheduledMonthsToDebtFree = scheduledTotalMonths,
            monthsSavedVsScheduled = (scheduledTotalMonths - actualTotalMonths).coerceAtLeast(0),
            activeLoansCount = activeDebts.size,
            totalRemainingDebtToman = activeDebts.sumOf { it.remainingBalanceToman },
            totalMonthlyCommitmentNowToman = activeDebts.sumOf { it.typicalMonthlyPaymentToman },
            accelerationMode = mode,
            extraMonthlyPaymentToman = extraMonthlyPaymentToman,
            loanPayoffSummaries = summaries,
            monthlyMilestones = monthlyNodes,
            availableYears = monthlyNodes.map { it.year }.distinct().sorted(),
            isHorizonExtendedWithMilestoneJumps = false
        )
    }

    /**
     * Filters [report.monthlyMilestones] by [filterMode], optional [focusedObligationId], and optional [selectedYear].
     */
    fun filterMilestones(
        report: ActiveDebtMilestonesTimelineReport,
        filterMode: DebtTimelineFilterMode,
        focusedObligationId: Long? = null,
        selectedYear: Int? = null
    ): List<MonthlyTimelineMilestone> {
        return report.monthlyMilestones.filter { node ->
            val matchesYear = selectedYear == null || node.year == selectedYear
            val matchesLoan = focusedObligationId == null ||
                node.duePayments.any { it.obligationId == focusedObligationId } ||
                node.paidOffLoans.any { it.obligationId == focusedObligationId }

            val matchesMode = when (filterMode) {
                DebtTimelineFilterMode.ALL_MONTHS -> true
                DebtTimelineFilterMode.PAYOFF_MILESTONES_ONLY ->
                    node.isPayoffMilestoneMonth || node.isDebtFreeMonth || node.crossedProgressThresholdPercent != null
                DebtTimelineFilterMode.CURRENT_YEAR_ONLY -> node.year == report.currentYear
            }

            matchesYear && matchesLoan && matchesMode
        }
    }

    /**
     * Formats a countdown in Persian for how many months remain until a milestone month.
     */
    fun formatMonthsCountdownFa(monthIndex: Int): String {
        return when {
            monthIndex <= 0 -> "همین ماه"
            monthIndex == 1 -> "ماه آینده"
            monthIndex < 12 -> "${PersianCurrencyEngine.toPersianDigits(monthIndex.toString())} ماه دیگر"
            else -> {
                val years = monthIndex / 12
                val remMonths = monthIndex % 12
                val yFa = PersianCurrencyEngine.toPersianDigits(years.toString())
                if (remMonths == 0) {
                    "$yFa سال دیگر"
                } else {
                    "$yFa سال و ${PersianCurrencyEngine.toPersianDigits(remMonths.toString())} ماه دیگر"
                }
            }
        }
    }

    private fun buildMonthIndexSequence(
        maxMonthIdx: Int,
        mandatoryMilestoneIndices: Set<Int>
    ): List<Int> {
        if (maxMonthIdx < CONTINUOUS_HORIZON_MONTHS) {
            return (0..maxMonthIdx).toList()
        }
        val baseRange = (0 until CONTINUOUS_HORIZON_MONTHS).toMutableSet()
        baseRange.addAll(mandatoryMilestoneIndices)
        baseRange.add(maxMonthIdx)
        return baseRange.sorted()
    }

    private fun computeTypicalMonthlyPayment(
        obligation: ObligationEntity,
        unpaid: List<InstallmentEntity>
    ): Long {
        if (unpaid.isEmpty()) return 0L
        val avgInstallment = (unpaid.sumOf { it.remainingToman }.toDouble() / unpaid.size.toDouble()).roundToLong()
        val intervalMonths = obligation.intervalEnum.monthsStep
        return when {
            intervalMonths >= 2 -> ceil(avgInstallment.toDouble() / intervalMonths.toDouble()).roundToLong().coerceAtLeast(1L)
            obligation.intervalEnum.daysStep == 7 -> avgInstallment * 4L
            obligation.intervalEnum.daysStep == 14 -> avgInstallment * 2L
            else -> avgInstallment.coerceAtLeast(1L)
        }
    }

    private fun estimateAnnualRatePercent(
        obligation: ObligationEntity,
        remainingCount: Int
    ): Double {
        if (obligation.principalAmountToman <= 0L || obligation.profitOrFeeToman <= 0L) return 0.0
        val totalMonths = (obligation.installmentCount.coerceAtLeast(remainingCount).coerceAtLeast(1) *
            obligation.intervalEnum.monthsStep.coerceAtLeast(1)).toDouble()
        val years = (totalMonths / 12.0).coerceAtLeast(0.25)
        // Approximate effective APR from flat profit ratio (~1.85x flat annual rate for amortizing loans)
        val flatAnnual = (obligation.profitOrFeeToman.toDouble() / obligation.principalAmountToman.toDouble()) / years * 100.0
        return (flatAnnual * 1.85).coerceIn(0.0, 60.0)
    }
}
