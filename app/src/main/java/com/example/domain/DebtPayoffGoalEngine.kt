package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.ScheduleMode
import com.example.data.SubRecordType
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pace status of a user-defined Debt Payoff Goal comparing actual repayment progress
 * against the target payoff date.
 */
enum class DebtPayoffGoalPaceStatus(val labelFa: String, val sortOrder: Int) {
    PAST_TARGET_DATE("گذشته از تاریخ هدف", 0),
    BEHIND_SCHEDULE("عقب‌تر از برنامه", 1),
    ON_TRACK("در مسیر هدف", 2),
    AHEAD_OF_SCHEDULE("جلوتر از برنامه", 3),
    CLEARED("تسویه کامل شد", 4)
}

/**
 * Active debt obligation that does not yet have a payoff target date assigned.
 */
data class DebtPayoffGoalCandidate(
    val obligationId: Long,
    val debtTitle: String,
    val counterpartyName: String,
    val categoryLabelFa: String,
    val totalDebtToman: Long,
    val paidToman: Long,
    val remainingToman: Long,
    val progressFraction: Float,
    val suggestedTargetDateJalali: String
)

/**
 * Computed progress & schedule pacing telemetry for one specific Debt Payoff Goal.
 */
data class DebtPayoffGoalItem(
    val goalId: Long,
    val obligationId: Long,
    val debtTitle: String,
    val counterpartyName: String,
    val categoryLabelFa: String,
    val totalDebtToman: Long,
    val paidToman: Long,
    val remainingToman: Long,
    val progressFraction: Float,
    val progressPercent: Int,
    val expectedTimeProgressFraction: Float,
    val targetPayoffDateJalali: String,
    val targetPayoffDateShortFa: String,
    val daysRemaining: Int,
    val requiredMonthlyPayoffToman: Long,
    val monthlyCommitmentToman: Long,
    val scheduledNaturalPayoffDateJalali: String?,
    val daysSavedVsSchedule: Int,
    val paceStatus: DebtPayoffGoalPaceStatus,
    val actionableTipFa: String,
    val note: String
)

/**
 * Portfolio-level aggregation of all Debt Payoff Goals and unassigned active debts.
 */
data class DebtPayoffGoalPortfolioSummary(
    val goals: List<DebtPayoffGoalItem>,
    val totalTargetedDebtToman: Long,
    val totalPaidTowardGoalsToman: Long,
    val totalRemainingTowardGoalsToman: Long,
    val overallProgressFraction: Float,
    val overallProgressPercent: Int,
    val clearedGoalsCount: Int,
    val onTrackOrAheadCount: Int,
    val needsAttentionCount: Int,
    val availableDebtsWithoutGoal: List<DebtPayoffGoalCandidate>
)

/**
 * Pure-JVM domain engine powering the **Debt Payoff Goal** tracking feature.
 *
 * Bridges each user-defined target payoff date (`DebtPayoffGoalEntity`) with the live
 * Room debt ledger (`ObligationEntity`, `InstallmentEntity`, `LedgerSubRecordEntity`)
 * to calculate exact payoff completion %, time-pace benchmark, required monthly payment
 * to clear on schedule, and early-payoff days saved versus the natural installment schedule.
 */
object DebtPayoffGoalEngine {

    private data class DebtBalanceSnapshot(
        val totalDebtToman: Long,
        val paidToman: Long,
        val remainingToman: Long,
        val naturalLastDueDateJalali: String?
    )

    fun buildSummary(
        goals: List<DebtPayoffGoalEntity>,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): DebtPayoffGoalPortfolioSummary {
        val cpById = counterparties.associateBy { it.id }
        val instByOb = installments.groupBy { it.obligationId }
        val subByOb = subRecords.groupBy { it.obligationId }

        val payableObligations = obligations.filter { !it.categoryEnum.isReceivable }
        val obligationById = payableObligations.associateBy { it.id }
        val balanceByObId = payableObligations.associate { ob ->
            ob.id to computeDebtBalance(
                obligation = ob,
                installments = instByOb[ob.id].orEmpty(),
                subRecords = subByOb[ob.id].orEmpty()
            )
        }

        val goalItems = goals.mapNotNull { goal ->
            val ob = obligationById[goal.obligationId] ?: return@mapNotNull null
            val bal = balanceByObId[ob.id] ?: return@mapNotNull null
            val cpName = cpById[ob.counterpartyId]?.name ?: "طرف حساب"

            val normalizedTarget = JalaliCalendarEngine.normalizeJalaliDate(goal.targetPayoffDateJalali)
            val targetShortFa = JalaliCalendarEngine.formatJalaliShortText(normalizedTarget)
            val daysRemaining = JalaliCalendarEngine.diffJalaliDays(todayJalali, normalizedTarget)

            val progressFraction = if (bal.totalDebtToman <= 0L) {
                1f
            } else {
                (bal.paidToman.toDouble() / bal.totalDebtToman.toDouble()).toFloat().coerceIn(0f, 1f)
            }
            val progressPercent = (progressFraction * 100f).roundToInt().coerceIn(0, 100)

            // Time-pace baseline from obligation start (or goal creation) to target date
            val baselineStart = pickBaselineStartDate(
                obligationStartJalali = ob.firstDueDateJalali,
                goalCreatedJalali = goal.createdAtJalali,
                todayJalali = todayJalali
            )
            val totalGoalSpanDays = JalaliCalendarEngine.diffJalaliDays(baselineStart, normalizedTarget).coerceAtLeast(1)
            val elapsedDays = JalaliCalendarEngine.diffJalaliDays(baselineStart, todayJalali).coerceIn(0, totalGoalSpanDays)
            val expectedTimeFraction = (elapsedDays.toFloat() / totalGoalSpanDays.toFloat()).coerceIn(0f, 1f)

            val requiredMonthly = computeRequiredMonthlyPayment(
                remainingToman = bal.remainingToman,
                daysRemaining = daysRemaining
            )

            val daysSavedVsSchedule = if (bal.naturalLastDueDateJalali != null) {
                JalaliCalendarEngine.diffJalaliDays(normalizedTarget, bal.naturalLastDueDateJalali).coerceAtLeast(0)
            } else {
                0
            }

            val paceStatus = when {
                bal.remainingToman <= 0L -> DebtPayoffGoalPaceStatus.CLEARED
                daysRemaining < 0 -> DebtPayoffGoalPaceStatus.PAST_TARGET_DATE
                progressFraction + 0.05f < expectedTimeFraction -> DebtPayoffGoalPaceStatus.BEHIND_SCHEDULE
                progressFraction >= expectedTimeFraction + 0.05f -> DebtPayoffGoalPaceStatus.AHEAD_OF_SCHEDULE
                else -> DebtPayoffGoalPaceStatus.ON_TRACK
            }

            val tipFa = buildActionableTip(
                paceStatus = paceStatus,
                requiredMonthlyToman = requiredMonthly,
                daysRemaining = daysRemaining,
                daysSavedVsSchedule = daysSavedVsSchedule,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )

            DebtPayoffGoalItem(
                goalId = goal.id,
                obligationId = ob.id,
                debtTitle = ob.title,
                counterpartyName = cpName,
                categoryLabelFa = ob.categoryEnum.shortLabelFa,
                totalDebtToman = bal.totalDebtToman,
                paidToman = bal.paidToman,
                remainingToman = bal.remainingToman,
                progressFraction = progressFraction,
                progressPercent = progressPercent,
                expectedTimeProgressFraction = expectedTimeFraction,
                targetPayoffDateJalali = normalizedTarget,
                targetPayoffDateShortFa = targetShortFa,
                daysRemaining = daysRemaining,
                requiredMonthlyPayoffToman = requiredMonthly,
                monthlyCommitmentToman = goal.monthlyCommitmentToman,
                scheduledNaturalPayoffDateJalali = bal.naturalLastDueDateJalali,
                daysSavedVsSchedule = daysSavedVsSchedule,
                paceStatus = paceStatus,
                actionableTipFa = tipFa,
                note = goal.note
            )
        }.sortedWith(
            compareBy<DebtPayoffGoalItem> { it.paceStatus.sortOrder }
                .thenBy { it.daysRemaining }
                .thenByDescending { it.remainingToman }
        )

        val assignedObIds = goalItems.map { it.obligationId }.toSet()
        val candidates = payableObligations
            .filter { it.id !in assignedObIds }
            .mapNotNull { ob ->
                val bal = balanceByObId[ob.id] ?: return@mapNotNull null
                if (bal.remainingToman <= 0L) return@mapNotNull null
                val progress = if (bal.totalDebtToman <= 0L) 0f else (bal.paidToman.toFloat() / bal.totalDebtToman.toFloat()).coerceIn(0f, 1f)
                val suggestedTarget = suggestDefaultTargetDate(
                    todayJalali = todayJalali,
                    naturalLastDueDateJalali = bal.naturalLastDueDateJalali
                )
                DebtPayoffGoalCandidate(
                    obligationId = ob.id,
                    debtTitle = ob.title,
                    counterpartyName = cpById[ob.counterpartyId]?.name ?: "طرف حساب",
                    categoryLabelFa = ob.categoryEnum.shortLabelFa,
                    totalDebtToman = bal.totalDebtToman,
                    paidToman = bal.paidToman,
                    remainingToman = bal.remainingToman,
                    progressFraction = progress,
                    suggestedTargetDateJalali = suggestedTarget
                )
            }
            .sortedBy { it.remainingToman }

        val totalTargeted = goalItems.sumOf { it.totalDebtToman }
        val totalPaid = goalItems.sumOf { it.paidToman }
        val totalRemaining = goalItems.sumOf { it.remainingToman }
        val overallFraction = if (totalTargeted <= 0L) {
            0f
        } else {
            (totalPaid.toDouble() / totalTargeted.toDouble()).toFloat().coerceIn(0f, 1f)
        }

        return DebtPayoffGoalPortfolioSummary(
            goals = goalItems,
            totalTargetedDebtToman = totalTargeted,
            totalPaidTowardGoalsToman = totalPaid,
            totalRemainingTowardGoalsToman = totalRemaining,
            overallProgressFraction = overallFraction,
            overallProgressPercent = (overallFraction * 100f).roundToInt().coerceIn(0, 100),
            clearedGoalsCount = goalItems.count { it.paceStatus == DebtPayoffGoalPaceStatus.CLEARED },
            onTrackOrAheadCount = goalItems.count {
                it.paceStatus == DebtPayoffGoalPaceStatus.ON_TRACK ||
                    it.paceStatus == DebtPayoffGoalPaceStatus.AHEAD_OF_SCHEDULE
            },
            needsAttentionCount = goalItems.count {
                it.paceStatus == DebtPayoffGoalPaceStatus.BEHIND_SCHEDULE ||
                    it.paceStatus == DebtPayoffGoalPaceStatus.PAST_TARGET_DATE
            },
            availableDebtsWithoutGoal = candidates
        )
    }

    fun computeRequiredMonthlyPayment(
        remainingToman: Long,
        daysRemaining: Int
    ): Long {
        if (remainingToman <= 0L) return 0L
        if (daysRemaining <= 30) return remainingToman
        val approxMonths = (daysRemaining.toDouble() / 30.0).coerceAtLeast(1.0)
        return ceil(remainingToman.toDouble() / approxMonths).roundToLong().coerceAtLeast(1L)
    }

    private fun computeDebtBalance(
        obligation: ObligationEntity,
        installments: List<InstallmentEntity>,
        subRecords: List<LedgerSubRecordEntity>
    ): DebtBalanceSnapshot {
        val lastUnpaidDueDate = installments
            .filter { it.status != InstallmentStatus.PAID.name && it.remainingToman > 0L }
            .maxOfOrNull { it.dueDateJalali }

        if (obligation.scheduleModeEnum == ScheduleMode.RUNNING_LEDGER || installments.isEmpty()) {
            val extraCharges = subRecords
                .filter { it.recordTypeEnum == SubRecordType.CHARGE }
                .sumOf { it.amountToman.coerceAtLeast(0L) }
            val totalPayments = subRecords
                .filter { it.recordTypeEnum == SubRecordType.PAYMENT }
                .sumOf { it.amountToman.coerceAtLeast(0L) }
            val totalDebt = (obligation.netPayableToman + extraCharges).coerceAtLeast(0L)
            val paid = totalPayments.coerceIn(0L, totalDebt)
            val remaining = (totalDebt - paid).coerceAtLeast(0L)
            return DebtBalanceSnapshot(
                totalDebtToman = totalDebt,
                paidToman = paid,
                remainingToman = remaining,
                naturalLastDueDateJalali = lastUnpaidDueDate
            )
        }

        val totalDebt = installments.sumOf { it.effectiveTotalToman }.coerceAtLeast(obligation.netPayableToman)
        val paid = installments.sumOf { inst ->
            if (inst.status == InstallmentStatus.PAID.name) {
                inst.effectiveTotalToman
            } else {
                inst.paidAmountToman.coerceAtMost(inst.effectiveTotalToman)
            }
        }.coerceIn(0L, totalDebt)
        val remaining = (totalDebt - paid).coerceAtLeast(0L)

        return DebtBalanceSnapshot(
            totalDebtToman = totalDebt,
            paidToman = paid,
            remainingToman = remaining,
            naturalLastDueDateJalali = lastUnpaidDueDate
        )
    }

    private fun pickBaselineStartDate(
        obligationStartJalali: String,
        goalCreatedJalali: String,
        todayJalali: String
    ): String {
        val validObStart = obligationStartJalali.takeIf { JalaliCalendarEngine.isValidJalaliDate(it) }
        val validCreated = goalCreatedJalali.takeIf { JalaliCalendarEngine.isValidJalaliDate(it) }
        return when {
            validObStart != null && validCreated != null -> {
                if (JalaliCalendarEngine.diffJalaliDays(validObStart, validCreated) >= 0) validObStart else validCreated
            }
            validObStart != null -> validObStart
            validCreated != null -> validCreated
            else -> todayJalali
        }
    }

    private fun suggestDefaultTargetDate(
        todayJalali: String,
        naturalLastDueDateJalali: String?
    ): String {
        if (naturalLastDueDateJalali != null && JalaliCalendarEngine.isValidJalaliDate(naturalLastDueDateJalali)) {
            val daysUntilNatural = JalaliCalendarEngine.diffJalaliDays(todayJalali, naturalLastDueDateJalali)
            if (daysUntilNatural > 60) {
                // Suggest clearing ~25% faster than natural schedule
                val targetOffset = ((daysUntilNatural * 3) / 4).coerceAtLeast(30)
                return JalaliCalendarEngine.addJalaliDays(todayJalali, targetOffset)
            }
            if (daysUntilNatural > 0) return naturalLastDueDateJalali
        }
        return JalaliCalendarEngine.addJalaliMonths(todayJalali, 6)
    }

    private fun buildActionableTip(
        paceStatus: DebtPayoffGoalPaceStatus,
        requiredMonthlyToman: Long,
        daysRemaining: Int,
        daysSavedVsSchedule: Int,
        currencyUnit: CurrencyUnit,
        privacyMasked: Boolean
    ): String {
        val reqFa = PersianCurrencyEngine.formatCompactAmount(requiredMonthlyToman, currencyUnit, privacyMasked)
        return when (paceStatus) {
            DebtPayoffGoalPaceStatus.CLEARED ->
                "آفرین! این بدهی به‌طور کامل تسویه شد و هدف شما محقق گردید."
            DebtPayoffGoalPaceStatus.PAST_TARGET_DATE -> {
                val overdueDaysFa = PersianCurrencyEngine.toPersianDigits((-daysRemaining).toString())
                "$overdueDaysFa روز از تاریخ هدف گذشته است؛ با پرداخت $reqFa یا تمدید تاریخ هدف، برنامه را به‌روز کنید."
            }
            DebtPayoffGoalPaceStatus.BEHIND_SCHEDULE ->
                "برای رسیدن به تاریخ هدف، پرداخت ماهانه $reqFa پیشنهاد می‌شود."
            DebtPayoffGoalPaceStatus.AHEAD_OF_SCHEDULE -> {
                if (daysSavedVsSchedule >= 30) {
                    val monthsSavedFa = PersianCurrencyEngine.toPersianDigits((daysSavedVsSchedule / 30).toString())
                    "عالی! جلوتر از برنامه هستید و حدود $monthsSavedFa ماه زودتر از سررسید عادی تسویه می‌کنید."
                } else {
                    "عملکرد عالی! با حفظ میانگین پرداخت $reqFa در ماه، زودتر از موعد تسویه خواهید کرد."
                }
            }
            DebtPayoffGoalPaceStatus.ON_TRACK ->
                "در مسیر درست هستید؛ ادامه پرداخت حدود $reqFa در ماه شما را دقیقاً به هدف می‌رساند."
        }
    }

    fun formatDaysCountdownFa(daysRemaining: Int): String {
        return when {
            daysRemaining < 0 -> "${PersianCurrencyEngine.toPersianDigits((-daysRemaining).toString())} روز گذشته"
            daysRemaining == 0 -> "موعد هدف امروز"
            daysRemaining < 30 -> "${PersianCurrencyEngine.toPersianDigits(daysRemaining.toString())} روز مانده"
            else -> {
                val months = daysRemaining / 30
                val remDays = daysRemaining % 30
                if (remDays == 0) {
                    "${PersianCurrencyEngine.toPersianDigits(months.toString())} ماه مانده"
                } else {
                    "${PersianCurrencyEngine.toPersianDigits(months.toString())} ماه و ${PersianCurrencyEngine.toPersianDigits(remDays.toString())} روز"
                }
            }
        }
    }
}
