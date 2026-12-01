package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.SubRecordType
import kotlin.math.roundToInt

/**
 * Per-debt progress snapshot ordered for the Debt Snowball payoff tracker.
 */
data class DebtPayoffItemProgress(
    val obligation: ObligationEntity,
    val counterpartyNameFa: String,
    val snowballRank: Int?,
    val isCurrentSnowballTarget: Boolean,
    val totalPayableToman: Long,
    val totalPaidToman: Long,
    val remainingToman: Long,
    val progressRatio: Float,
    val progressPercent: Int,
    val paidInstallmentsCount: Int,
    val partialInstallmentsCount: Int,
    val totalInstallmentsCount: Int,
    val nextUnpaidInstallment: InstallmentEntity?,
    val recentPartialPayments: List<LedgerSubRecordEntity>,
    val isFullyPaidOff: Boolean,
    val accentColorHex: Long
)

/**
 * Aggregated portfolio-level debt payoff progress synchronized with the Snowball payoff order.
 */
data class DebtPayoffPortfolioSummary(
    val items: List<DebtPayoffItemProgress>,
    val totalOriginalDebtToman: Long,
    val totalPaidDebtToman: Long,
    val totalRemainingDebtToman: Long,
    val overallProgressRatio: Float,
    val overallProgressPercent: Int,
    val activeDebtCount: Int,
    val paidOffDebtCount: Int,
    val currentSnowballTarget: DebtPayoffItemProgress?,
    val totalLoggedPaymentsCount: Int,
    val totalLoggedManualPaymentsToman: Long
)

/**
 * Deterministic allocation plan generated when a user manually logs a partial (or full)
 * payment toward a specific debt.
 */
data class PartialPaymentAllocationPlan(
    val obligationId: Long,
    val requestedAmountToman: Long,
    val appliedAmountToman: Long,
    val updatedInstallments: List<InstallmentEntity>,
    val settledInstallmentsCount: Int,
    val partiallyPaidInstallmentsCount: Int,
    val previousRemainingDebtToman: Long,
    val newRemainingDebtToman: Long,
    val newProgressPercent: Int,
    val becomesFullyPaidOff: Boolean
)

/**
 * Live before/after projection displayed inside the manual partial payment modal.
 */
data class PartialPaymentPreview(
    val effectiveAppliedToman: Long,
    val projectedPaidToman: Long,
    val projectedRemainingToman: Long,
    val projectedProgressRatio: Float,
    val projectedProgressPercent: Int,
    val deltaPercent: Int,
    val willSettleDebt: Boolean
)

/**
 * Pure domain engine powering the **Debt Payoff Progress Tracker**.
 *
 * Bridges manual partial payments logged by the user directly into the Room installment
 * ledger and recalculates exact per-debt and portfolio payoff percentages in Debt Snowball
 * priority order (smallest remaining balance first).
 */
object DebtPayoffProgressTrackerEngine {

    private val paletteHexes = listOf(
        0xFF0F6B66L, // Deep Persian Teal
        0xFFDAB978L, // Champagne Gold
        0xFF3B82F6L, // Azure Blue
        0xFF8B5CF6L, // Royal Violet
        0xFFEC4899L, // Rose
        0xFFF59E0BL  // Amber
    )

    fun buildPayoffProgressSummary(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        priorityConfig: DebtPriorityConfig = DebtPriorityConfig()
    ): DebtPayoffPortfolioSummary {
        val cpById = counterparties.associateBy { it.id }
        val instByObligation = installments.groupBy { it.obligationId }
        val paymentsByObligation = subRecords
            .filter { it.recordTypeEnum == SubRecordType.PAYMENT && it.amountToman > 0L }
            .groupBy { it.obligationId }

        val debtObligations = obligations.filter { !it.categoryEnum.isReceivable }

        val rawItems = debtObligations.mapIndexed { index, ob ->
            val obInst = instByObligation[ob.id].orEmpty()
            val totalPayable = if (obInst.isNotEmpty()) {
                obInst.sumOf { it.effectiveTotalToman }
            } else {
                ob.netPayableToman.coerceAtLeast(0L)
            }
            val totalPaid = if (obInst.isNotEmpty()) {
                obInst.sumOf { it.paidAmountToman }.coerceIn(0L, totalPayable)
            } else {
                0L
            }
            val remaining = (totalPayable - totalPaid).coerceAtLeast(0L)
            val progressRatio = when {
                totalPayable > 0L -> (totalPaid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f)
                remaining == 0L -> 1f
                else -> 0f
            }
            val progressPercent = (progressRatio * 100f).roundToInt().coerceIn(0, 100)
            val paidCount = obInst.count { it.statusEnum == InstallmentStatus.PAID }
            val partialCount = obInst.count { it.statusEnum == InstallmentStatus.PARTIAL }
            val nextUnpaid = obInst
                .filter { it.remainingToman > 0L && it.statusEnum != InstallmentStatus.PAID }
                .sortedWith(
                    compareBy<InstallmentEntity> { JalaliCalendarEngine.normalizeJalaliDate(it.dueDateJalali) }
                        .thenBy { it.installmentNumber }
                        .thenBy { it.id }
                )
                .firstOrNull()

            val recentPayments = paymentsByObligation[ob.id]
                .orEmpty()
                .sortedWith(
                    compareByDescending<LedgerSubRecordEntity> { JalaliCalendarEngine.normalizeJalaliDate(it.dateJalali) }
                        .thenByDescending { it.id }
                )

            val cp = cpById[ob.counterpartyId]
            val accentHex = cp?.avatarColorHex ?: paletteHexes[index % paletteHexes.size]

            DebtPayoffItemProgress(
                obligation = ob,
                counterpartyNameFa = cp?.name ?: ob.categoryEnum.labelFa,
                snowballRank = null,
                isCurrentSnowballTarget = false,
                totalPayableToman = totalPayable,
                totalPaidToman = totalPaid,
                remainingToman = remaining,
                progressRatio = progressRatio,
                progressPercent = progressPercent,
                paidInstallmentsCount = paidCount,
                partialInstallmentsCount = partialCount,
                totalInstallmentsCount = obInst.size,
                nextUnpaidInstallment = nextUnpaid,
                recentPartialPayments = recentPayments,
                isFullyPaidOff = remaining == 0L && totalPayable > 0L,
                accentColorHex = accentHex
            )
        }

        // Order active debts according to configured automated Debt Priority Rules
        val activeItems = rawItems.filter { !it.isFullyPaidOff && it.remainingToman > 0L }
        val activeCalcItems = activeItems.map { item ->
            val ob = item.obligation
            val obInsts = instByObligation[ob.id].orEmpty()
            val unpaidCount = obInsts.count { it.remainingToman > 0L && it.statusEnum != InstallmentStatus.PAID }.coerceAtLeast(1)
            val minPay = (item.remainingToman / unpaidCount).coerceAtLeast(1L)
            val inferredApr = if (ob.principalAmountToman > 0L && item.totalPayableToman > ob.principalAmountToman) {
                val ratio = (item.totalPayableToman - ob.principalAmountToman).toDouble() / ob.principalAmountToman.toDouble()
                val years = (obInsts.size.coerceAtLeast(1) / 12.0).coerceAtLeast(0.5)
                ((ratio / years) * 100.0).coerceIn(0.0, 48.0)
            } else {
                0.0
            }
            CalculatorDebtItem(
                id = ob.id.toString(),
                name = ob.title,
                balanceToman = item.remainingToman,
                annualInterestRatePercent = inferredApr,
                minimumPaymentToman = minPay,
                isFromPortfolio = true
            )
        }
        val orderedIds = DebtPriorityRulesEngine.orderCalculatorDebts(activeCalcItems, priorityConfig)
            .map { it.id }
        val rankById = orderedIds.withIndex().associate { (idx, idStr) -> idStr to idx }

        val activeOrdered = activeItems
            .sortedBy { rankById[it.obligation.id.toString()] ?: Int.MAX_VALUE }
            .mapIndexed { idx, item ->
                item.copy(
                    snowballRank = idx + 1,
                    isCurrentSnowballTarget = idx == 0
                )
            }

        val paidOffOrdered = rawItems
            .filter { it.isFullyPaidOff || it.remainingToman == 0L }
            .sortedByDescending { it.totalPayableToman }

        val combinedItems = activeOrdered + paidOffOrdered

        val totalOriginal = combinedItems.sumOf { it.totalPayableToman }
        val totalPaid = combinedItems.sumOf { it.totalPaidToman }
        val totalRemaining = combinedItems.sumOf { it.remainingToman }
        val overallRatio = when {
            totalOriginal > 0L -> (totalPaid.toFloat() / totalOriginal.toFloat()).coerceIn(0f, 1f)
            combinedItems.isNotEmpty() -> 1f
            else -> 0f
        }
        val overallPercent = (overallRatio * 100f).roundToInt().coerceIn(0, 100)

        val allDebtPayments = combinedItems.flatMap { it.recentPartialPayments }

        return DebtPayoffPortfolioSummary(
            items = combinedItems,
            totalOriginalDebtToman = totalOriginal,
            totalPaidDebtToman = totalPaid,
            totalRemainingDebtToman = totalRemaining,
            overallProgressRatio = overallRatio,
            overallProgressPercent = overallPercent,
            activeDebtCount = activeOrdered.size,
            paidOffDebtCount = paidOffOrdered.size,
            currentSnowballTarget = activeOrdered.firstOrNull(),
            totalLoggedPaymentsCount = allDebtPayments.size,
            totalLoggedManualPaymentsToman = allDebtPayments.sumOf { it.amountToman }
        )
    }

    /**
     * Sequentially allocates a manual partial (or full) payment across a specific debt's unpaid
     * installments in chronological due-date order, automatically rolling overflow into subsequent
     * installments while clamping cleanly at the debt's total remaining balance.
     */
    fun planPartialPaymentAllocation(
        obligationId: Long,
        obligationInstallments: List<InstallmentEntity>,
        paymentAmountToman: Long,
        paymentDateJalali: String = JalaliCalendarEngine.todayJalali(),
        note: String = "",
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): PartialPaymentAllocationPlan {
        val scoped = obligationInstallments.filter { it.obligationId == obligationId }
        val totalPayable = scoped.sumOf { it.effectiveTotalToman }
        val previousPaid = scoped.sumOf { it.paidAmountToman }.coerceIn(0L, totalPayable)
        val previousRemaining = (totalPayable - previousPaid).coerceAtLeast(0L)

        val safeRequested = paymentAmountToman.coerceAtLeast(0L)
        if (safeRequested == 0L || previousRemaining == 0L) {
            val pct = if (totalPayable > 0L) {
                ((previousPaid.toFloat() / totalPayable.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            } else 100
            return PartialPaymentAllocationPlan(
                obligationId = obligationId,
                requestedAmountToman = safeRequested,
                appliedAmountToman = 0L,
                updatedInstallments = emptyList(),
                settledInstallmentsCount = 0,
                partiallyPaidInstallmentsCount = 0,
                previousRemainingDebtToman = previousRemaining,
                newRemainingDebtToman = previousRemaining,
                newProgressPercent = pct,
                becomesFullyPaidOff = previousRemaining == 0L && totalPayable > 0L
            )
        }

        val normalizedDate = JalaliCalendarEngine.normalizeJalaliDate(paymentDateJalali)
        val unpaidOrdered = scoped
            .filter { it.remainingToman > 0L && it.statusEnum != InstallmentStatus.PAID }
            .sortedWith(
                compareBy<InstallmentEntity> { JalaliCalendarEngine.normalizeJalaliDate(it.dueDateJalali) }
                    .thenBy { it.installmentNumber }
                    .thenBy { it.id }
            )

        var remainingToAllocate = safeRequested
        var appliedTotal = 0L
        var settledCount = 0
        var partialCount = 0
        val updatedList = mutableListOf<InstallmentEntity>()

        for (inst in unpaidOrdered) {
            if (remainingToAllocate <= 0L) break
            val instRemaining = inst.remainingToman
            if (instRemaining <= 0L) continue

            val applyHere = minOf(remainingToAllocate, instRemaining)
            val newPaidAmount = inst.paidAmountToman + applyHere
            val mergedNote = when {
                note.isBlank() -> inst.note
                inst.note.isBlank() -> note.trim()
                inst.note.contains(note.trim()) -> inst.note
                else -> "${inst.note} • ${note.trim()}"
            }

            val updatedInst = InstallmentScheduleEngine.applyPaymentUpdate(
                installment = inst,
                paidAmountToman = newPaidAmount,
                paidDateJalali = normalizedDate,
                trackingCode = inst.trackingCode.ifBlank { "PARTIAL-${normalizedDate.replace("/", "")}" },
                note = mergedNote,
                todayJalali = todayJalali
            )
            updatedList += updatedInst
            appliedTotal += applyHere
            remainingToAllocate -= applyHere

            if (updatedInst.statusEnum == InstallmentStatus.PAID) {
                settledCount++
            } else if (updatedInst.statusEnum == InstallmentStatus.PARTIAL) {
                partialCount++
            }
        }

        val newPaidTotal = (previousPaid + appliedTotal).coerceIn(0L, totalPayable)
        val newRemaining = (totalPayable - newPaidTotal).coerceAtLeast(0L)
        val newProgressPct = if (totalPayable > 0L) {
            ((newPaidTotal.toFloat() / totalPayable.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            100
        }

        return PartialPaymentAllocationPlan(
            obligationId = obligationId,
            requestedAmountToman = safeRequested,
            appliedAmountToman = appliedTotal,
            updatedInstallments = updatedList,
            settledInstallmentsCount = settledCount,
            partiallyPaidInstallmentsCount = partialCount,
            previousRemainingDebtToman = previousRemaining,
            newRemainingDebtToman = newRemaining,
            newProgressPercent = newProgressPct,
            becomesFullyPaidOff = newRemaining == 0L && totalPayable > 0L
        )
    }

    /**
     * Computes live projected progress for the UI preview inside the Log Partial Payment dialog.
     */
    fun previewProgressAfterPayment(
        item: DebtPayoffItemProgress,
        additionalPaymentToman: Long
    ): PartialPaymentPreview {
        val effectiveApplied = additionalPaymentToman.coerceIn(0L, item.remainingToman)
        val projectedPaid = (item.totalPaidToman + effectiveApplied).coerceIn(0L, item.totalPayableToman)
        val projectedRemaining = (item.totalPayableToman - projectedPaid).coerceAtLeast(0L)
        val projectedRatio = if (item.totalPayableToman > 0L) {
            (projectedPaid.toFloat() / item.totalPayableToman.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val projectedPercent = (projectedRatio * 100f).roundToInt().coerceIn(0, 100)
        return PartialPaymentPreview(
            effectiveAppliedToman = effectiveApplied,
            projectedPaidToman = projectedPaid,
            projectedRemainingToman = projectedRemaining,
            projectedProgressRatio = projectedRatio,
            projectedProgressPercent = projectedPercent,
            deltaPercent = (projectedPercent - item.progressPercent).coerceAtLeast(0),
            willSettleDebt = projectedRemaining == 0L && item.remainingToman > 0L
        )
    }
}
