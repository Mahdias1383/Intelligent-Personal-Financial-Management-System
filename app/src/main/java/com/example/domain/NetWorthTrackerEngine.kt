package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.NetWorthSnapshotEntity
import com.example.data.ObligationEntity
import com.example.data.SavingsGoalEntity
import com.example.data.ScheduleMode
import com.example.data.SubRecordType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Time horizon filter for the dynamic Net Worth tracker chart.
 */
enum class NetWorthTimeRange(val labelFa: String, val maxMonths: Int) {
    SIX_MONTHS("۶ ماهه", 6),
    TWELVE_MONTHS("۱۲ ماهه", 12),
    ALL_HISTORY("کل تاریخچه", 24)
}

/**
 * Single historical Jalali month point comparing Assets, Liabilities, and Net Worth.
 */
data class NetWorthMonthlyPoint(
    val yearMonthJalali: String,
    val shortMonthLabelFa: String,
    val fullMonthYearLabelFa: String,
    val totalAssetsToman: Long,
    val totalLiabilitiesToman: Long,
    val netWorthToman: Long,
    val manualAssetsToman: Long,
    val savingsGoalsAssetToman: Long,
    val receivablesAssetToman: Long,
    val scheduledDebtLiabilityToman: Long,
    val extraLiabilitiesToman: Long,
    val momNetWorthDeltaToman: Long,
    val hasExplicitSnapshot: Boolean
)

/**
 * Complete historical Net Worth series and summary KPIs computed from Room records.
 */
data class NetWorthHistoryReport(
    val range: NetWorthTimeRange,
    val points: List<NetWorthMonthlyPoint>,
    val latestAssetsToman: Long,
    val latestLiabilitiesToman: Long,
    val latestNetWorthToman: Long,
    val periodNetWorthChangeToman: Long,
    val periodNetWorthChangePercent: Double,
    val debtToAssetRatioPercent: Int,
    val chartMinValueToman: Long,
    val chartMaxValueToman: Long,
    val explicitSnapshotsCount: Int
)

/**
 * Pure-JVM historical Net Worth engine pulling persisted Room records:
 * - [NetWorthSnapshotEntity]: user-logged monthly cash, investments/gold, property, and extra liabilities
 * - [SavingsGoalEntity]: accumulated savings balances over elapsed months
 * - [ObligationEntity] + [InstallmentEntity] + [LedgerSubRecordEntity]: historical receivables (assets)
 *   and unpaid loan/installment balances (liabilities) reconstructed accurately at each Jalali month-end.
 */
object NetWorthTrackerEngine {

    fun buildHistoricalReport(
        snapshots: List<NetWorthSnapshotEntity>,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        range: NetWorthTimeRange = NetWorthTimeRange.SIX_MONTHS,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): NetWorthHistoryReport {
        val todayParsed = JalaliCalendarEngine.parseJalali(todayJalali)
        val currentYm = JalaliCalendarEngine.formatMonthPrefix(todayParsed.year, todayParsed.month)

        val monthKeys = buildMonthWindow(
            currentYear = todayParsed.year,
            currentMonth = todayParsed.month,
            range = range,
            snapshots = snapshots,
            obligations = obligations
        )

        val snapshotByYm = snapshots.associateBy { it.yearMonthJalali.trim().take(7) }
        val sortedSnapshots = snapshots.sortedBy { it.yearMonthJalali }
        val instByOb = installments.groupBy { it.obligationId }
        val subByOb = subRecords.groupBy { it.obligationId }

        val rawPoints = ArrayList<NetWorthMonthlyPoint>(monthKeys.size)
        var prevNetWorth: Long? = null

        for (ym in monthKeys) {
            val parsedYm = JalaliCalendarEngine.parseJalali("$ym/01")
            val monthEndDate = JalaliCalendarEngine.endOfJalaliMonth("$ym/01")
            val monthName = JalaliCalendarEngine.getMonthName(parsedYm.month)
            val fullMonthYear = JalaliCalendarEngine.formatJalaliMonthYear(parsedYm.year, parsedYm.month)

            // 1. Manual assets & extra liabilities from Room NetWorthSnapshotEntity (carry forward last known <= ym)
            val exactSnap = snapshotByYm[ym]
            val effectiveSnap = exactSnap ?: sortedSnapshots.lastOrNull { it.yearMonthJalali <= ym }
            val manualAssets = effectiveSnap?.manualAssetsTotalToman ?: 0L
            val extraLiabilities = effectiveSnap?.extraLiabilitiesToman?.coerceAtLeast(0L) ?: 0L

            // 2. Room Savings Goals accumulated value as of end of month `ym`
            val savingsAsset = computeSavingsGoalsValueAtMonth(
                savingsGoals = savingsGoals,
                targetYm = ym,
                currentYm = currentYm
            )

            // 3. Room Obligations split into Receivables (Assets) vs. Payables (Liabilities) as of `monthEndDate`
            var receivablesAsset = 0L
            var scheduledLiabilities = 0L

            for (ob in obligations) {
                val createdDate = pickObligationOriginDate(ob)
                // Only include obligation once it existed by the end of this historical month
                if (createdDate > monthEndDate) continue

                val remainingAtMonthEnd = computeRemainingObligationBalanceAtDate(
                    obligation = ob,
                    installments = instByOb[ob.id].orEmpty(),
                    subRecords = subByOb[ob.id].orEmpty(),
                    asOfDateJalali = monthEndDate,
                    isCurrentMonth = (ym == currentYm)
                )

                if (ob.categoryEnum.isReceivable) {
                    receivablesAsset += remainingAtMonthEnd
                } else {
                    scheduledLiabilities += remainingAtMonthEnd
                }
            }

            val totalAssets = (manualAssets + savingsAsset + receivablesAsset).coerceAtLeast(0L)
            val totalLiabilities = (scheduledLiabilities + extraLiabilities).coerceAtLeast(0L)
            val netWorth = totalAssets - totalLiabilities
            val momDelta = prevNetWorth?.let { netWorth - it } ?: 0L
            prevNetWorth = netWorth

            rawPoints += NetWorthMonthlyPoint(
                yearMonthJalali = ym,
                shortMonthLabelFa = monthName.take(3),
                fullMonthYearLabelFa = fullMonthYear,
                totalAssetsToman = totalAssets,
                totalLiabilitiesToman = totalLiabilities,
                netWorthToman = netWorth,
                manualAssetsToman = manualAssets,
                savingsGoalsAssetToman = savingsAsset,
                receivablesAssetToman = receivablesAsset,
                scheduledDebtLiabilityToman = scheduledLiabilities,
                extraLiabilitiesToman = extraLiabilities,
                momNetWorthDeltaToman = momDelta,
                hasExplicitSnapshot = exactSnap != null
            )
        }

        val latest = rawPoints.lastOrNull()
        val first = rawPoints.firstOrNull()
        val latestAssets = latest?.totalAssetsToman ?: 0L
        val latestLiabilities = latest?.totalLiabilitiesToman ?: 0L
        val latestNetWorth = latest?.netWorthToman ?: 0L
        val firstNetWorth = first?.netWorthToman ?: 0L
        val periodChange = latestNetWorth - firstNetWorth
        val periodChangePct = if (firstNetWorth != 0L) {
            (periodChange.toDouble() / abs(firstNetWorth).toDouble()) * 100.0
        } else if (periodChange != 0L) {
            if (periodChange > 0L) 100.0 else -100.0
        } else {
            0.0
        }

        val debtToAssetRatio = if (latestAssets > 0L) {
            ((latestLiabilities.toDouble() / latestAssets.toDouble()) * 100.0).roundToInt().coerceIn(0, 999)
        } else if (latestLiabilities > 0L) {
            100
        } else {
            0
        }

        val allValues = rawPoints.flatMap { listOf(it.totalAssetsToman, it.totalLiabilitiesToman, it.netWorthToman) }
        val minVal = min(0L, allValues.minOrNull() ?: 0L)
        val maxVal = max(1L, allValues.maxOrNull() ?: 1L)

        return NetWorthHistoryReport(
            range = range,
            points = rawPoints,
            latestAssetsToman = latestAssets,
            latestLiabilitiesToman = latestLiabilities,
            latestNetWorthToman = latestNetWorth,
            periodNetWorthChangeToman = periodChange,
            periodNetWorthChangePercent = periodChangePct,
            debtToAssetRatioPercent = debtToAssetRatio,
            chartMinValueToman = minVal,
            chartMaxValueToman = maxVal,
            explicitSnapshotsCount = snapshots.size
        )
    }

    private fun buildMonthWindow(
        currentYear: Int,
        currentMonth: Int,
        range: NetWorthTimeRange,
        snapshots: List<NetWorthSnapshotEntity>,
        obligations: List<ObligationEntity>
    ): List<String> {
        val count = when (range) {
            NetWorthTimeRange.SIX_MONTHS -> 6
            NetWorthTimeRange.TWELVE_MONTHS -> 12
            NetWorthTimeRange.ALL_HISTORY -> {
                val earliestCandidates = mutableListOf<String>()
                snapshots.minOfOrNull { it.yearMonthJalali }?.let { earliestCandidates += "$it/01" }
                obligations.mapNotNull { pickObligationOriginDate(it).takeIf { d -> JalaliCalendarEngine.isValidJalaliDate(d) } }
                    .minOrNull()?.let { earliestCandidates += it }
                val earliest = earliestCandidates.minOrNull()
                if (earliest != null) {
                    val currentStart = JalaliCalendarEngine.formatMonthPrefix(currentYear, currentMonth) + "/01"
                    val span = JalaliCalendarEngine.diffJalaliMonths(earliest, currentStart) + 1
                    span.coerceIn(6, range.maxMonths)
                } else {
                    12
                }
            }
        }

        return (count - 1 downTo 0).map { back ->
            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(currentYear, currentMonth, -back)
            JalaliCalendarEngine.formatMonthPrefix(y, m)
        }
    }

    private fun computeSavingsGoalsValueAtMonth(
        savingsGoals: List<SavingsGoalEntity>,
        targetYm: String,
        currentYm: String
    ): Long {
        val targetStart = "$targetYm/01"
        val currentStart = "$currentYm/01"
        var total = 0L

        for (goal in savingsGoals) {
            val saved = goal.savedAmountToman.coerceAtLeast(0L)
            if (saved == 0L) continue

            if (targetYm >= currentYm) {
                total += saved
                continue
            }

            val createdYm = goal.createdAtJalali.takeIf { it.length >= 7 }?.take(7)
            if (createdYm != null && createdYm > targetYm) {
                continue
            }
            val startRef = if (createdYm != null && JalaliCalendarEngine.isValidJalaliDate("$createdYm/01")) {
                "$createdYm/01"
            } else {
                JalaliCalendarEngine.addJalaliMonths(currentStart, -6)
            }
            val totalMonths = JalaliCalendarEngine.diffJalaliMonths(startRef, currentStart).coerceAtLeast(1)
            val elapsedMonths = JalaliCalendarEngine.diffJalaliMonths(startRef, targetStart).coerceIn(0, totalMonths)
            val ratio = (elapsedMonths.toDouble() / totalMonths.toDouble()).coerceIn(0.15, 1.0)
            total += (saved.toDouble() * ratio).roundToLong()
        }
        return total
    }

    private fun computeRemainingObligationBalanceAtDate(
        obligation: ObligationEntity,
        installments: List<InstallmentEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        asOfDateJalali: String,
        isCurrentMonth: Boolean
    ): Long {
        if (obligation.scheduleModeEnum == ScheduleMode.RUNNING_LEDGER || installments.isEmpty()) {
            val charges = subRecords
                .filter { it.recordTypeEnum == SubRecordType.CHARGE && (isCurrentMonth || it.dateJalali <= asOfDateJalali) }
                .sumOf { it.amountToman.coerceAtLeast(0L) }
            val payments = subRecords
                .filter { it.recordTypeEnum == SubRecordType.PAYMENT && (isCurrentMonth || it.dateJalali <= asOfDateJalali) }
                .sumOf { it.amountToman.coerceAtLeast(0L) }
            val gross = (obligation.netPayableToman + charges).coerceAtLeast(0L)
            return (gross - payments).coerceAtLeast(0L)
        }

        val totalScheduled = installments.sumOf { it.effectiveTotalToman }.coerceAtLeast(obligation.netPayableToman)
        val paidAsOf = installments.sumOf { inst ->
            val effectivePaidDate = inst.paidDateJalali.takeIf { it.isNotBlank() } ?: inst.dueDateJalali
            val paidAmount = if (inst.status == InstallmentStatus.PAID.name) {
                inst.effectiveTotalToman
            } else {
                inst.paidAmountToman.coerceAtMost(inst.effectiveTotalToman)
            }
            if (paidAmount > 0L && (isCurrentMonth || effectivePaidDate <= asOfDateJalali)) {
                paidAmount
            } else {
                0L
            }
        }
        return (totalScheduled - paidAsOf).coerceAtLeast(0L)
    }

    private fun pickObligationOriginDate(ob: ObligationEntity): String {
        val created = ob.createdAtJalali.takeIf { JalaliCalendarEngine.isValidJalaliDate(it) }
        val firstDue = ob.firstDueDateJalali.takeIf { JalaliCalendarEngine.isValidJalaliDate(it) }
        return when {
            created != null && firstDue != null -> if (created <= firstDue) created else firstDue
            firstDue != null -> firstDue
            created != null -> created
            else -> "1405/01/01"
        }
    }

    fun formatSignedChangePercentFa(percent: Double): String {
        val sign = if (percent > 0.05) "+" else if (percent < -0.05) "-" else ""
        val rounded = (abs(percent) * 10.0).roundToInt() / 10.0
        val raw = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
        return "$sign${PersianCurrencyEngine.toPersianDigits(raw)}٪"
    }
}
