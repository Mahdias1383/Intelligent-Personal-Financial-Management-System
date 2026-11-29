package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.MonthlyMilestoneExpenseAggregate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Filter modes for the Room-backed Monthly Expense Trend visualization.
 */
enum class ExpenseTrendSeriesFilter(val labelFa: String) {
    ALL_EVENTS("همه رویدادها"),
    PAYMENT_MILESTONES("فقط نقاط عطف"),
    LOAN_AND_CHECKS("اقساط و چک")
}

/**
 * Supported native chart geometries modeled after D3/Recharts Area & Stacked Bar charts.
 */
enum class ExpenseTrendChartMode(val labelFa: String) {
    AREA_SPLINE("منحنی روند"),
    STACKED_BARS("ستونی تفکیکی")
}

/**
 * Macro trend classification comparing the second half of the active window against the first half.
 */
enum class ExpenseTrendDirection(val labelFa: String) {
    RISING("روند صعودی"),
    FALLING("روند کاهشی"),
    STABLE("روند پایدار")
}

/**
 * Single Persian (Jalali) month point rendered along the X-axis of the monthly expense trend chart.
 */
data class MonthlyExpenseTrendPoint(
    val year: Int,
    val month: Int,
    val yearMonthKey: String,
    val shortMonthFa: String,
    val fullMonthYearFa: String,
    val isCurrentMonth: Boolean,
    val selectedAmountToman: Long,
    val totalAmountToman: Long,
    val completedAmountToman: Long,
    val pendingAmountToman: Long,
    val milestoneAmountToman: Long,
    val loanDueAmountToman: Long,
    val checkAmountToman: Long,
    val totalEventCount: Int,
    val milestoneCount: Int,
    val completedCount: Int,
    val monthOverMonthDeltaPercent: Int?
) {
    val completionRatio: Float
        get() = if (totalAmountToman > 0L) {
            (completedAmountToman.toFloat() / totalAmountToman.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * Complete analytics report driving the Monthly Expense Trend chart card from Room `events` rows.
 */
data class MonthlyExpenseTrendReport(
    val points: List<MonthlyExpenseTrendPoint>,
    val horizonMonths: Int,
    val filter: ExpenseTrendSeriesFilter,
    val totalWindowExpenseToman: Long,
    val averageMonthlyExpenseToman: Long,
    val maxPointAmountToman: Long,
    val peakMonth: MonthlyExpenseTrendPoint?,
    val currentMonthAmountToman: Long,
    val totalCompletedToman: Long,
    val totalPendingToman: Long,
    val completionRatePercent: Int,
    val trendDirection: ExpenseTrendDirection,
    val trendChangePercent: Int,
    val hasAnyData: Boolean
)

/**
 * Pure domain aggregation engine that projects Room's SQLite-grouped [MonthlyMilestoneExpenseAggregate]
 * rows onto a contiguous Solar Hijri (Jalali) 6-month or 12-month timeline with MoM deltas,
 * peak detection, and completion rates.
 */
object MonthlyExpenseTrendEngine {

    fun buildReport(
        aggregates: List<MonthlyMilestoneExpenseAggregate>,
        horizonMonths: Int = 6,
        filter: ExpenseTrendSeriesFilter = ExpenseTrendSeriesFilter.ALL_EVENTS,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): MonthlyExpenseTrendReport {
        val safeHorizon = if (horizonMonths >= 12) 12 else 6
        val today = JalaliCalendarEngine.parseJalali(todayJalali)
        val todayPrefix = JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)

        val aggregateByMonth = aggregates.associateBy { normalizeYearMonthKey(it.yearMonth) }

        // Default anchor: 2 historical months + current + 3 upcoming (for 6M),
        // or 3 historical months + current + 8 upcoming (for 12M).
        val defaultStartOffset = if (safeHorizon == 6) -2 else -3
        var (startYear, startMonth) = JalaliCalendarEngine.shiftJalaliYearMonth(
            startYear = today.year,
            startMonth = today.month,
            deltaMonths = defaultStartOffset
        )

        // If user has Room events strictly outside the default window, auto-shift to include earliest active month.
        val defaultKeys = (0 until safeHorizon).map { offset ->
            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(startYear, startMonth, offset)
            JalaliCalendarEngine.formatMonthPrefix(y, m)
        }.toSet()

        val activeFilteredAggs = aggregates.filter { selectAmountForFilter(it, filter) > 0L }
        val hasOverlapWithDefault = activeFilteredAggs.any { normalizeYearMonthKey(it.yearMonth) in defaultKeys }
        if (!hasOverlapWithDefault && activeFilteredAggs.isNotEmpty()) {
            val earliest = activeFilteredAggs.minByOrNull { normalizeYearMonthKey(it.yearMonth) }
            val parsedEarliest = earliest?.let { parseYearMonthPrefix(it.yearMonth) }
            if (parsedEarliest != null) {
                startYear = parsedEarliest.first
                startMonth = parsedEarliest.second
            }
        }

        val points = mutableListOf<MonthlyExpenseTrendPoint>()
        var previousSelectedAmount: Long? = null

        for (offset in 0 until safeHorizon) {
            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(startYear, startMonth, offset)
            val key = JalaliCalendarEngine.formatMonthPrefix(y, m)
            val agg = aggregateByMonth[key]

            val totalAmt = (agg?.totalAmountToman ?: 0L).coerceAtLeast(0L)
            val milestoneAmt = (agg?.milestoneAmountToman ?: 0L).coerceAtLeast(0L)
            val loanAmt = (agg?.loanDueAmountToman ?: 0L).coerceAtLeast(0L)
            val checkAmt = (agg?.checkAmountToman ?: 0L).coerceAtLeast(0L)
            val completedAmt = (agg?.completedAmountToman ?: 0L).coerceAtLeast(0L)
            val pendingAmt = (agg?.pendingAmountToman ?: 0L).coerceAtLeast(0L)
            val selectedAmt = if (agg != null) selectAmountForFilter(agg, filter) else 0L

            val scaledCompleted = when (filter) {
                ExpenseTrendSeriesFilter.ALL_EVENTS -> completedAmt
                else -> if (totalAmt > 0L) {
                    ((selectedAmt.toDouble() * completedAmt.toDouble()) / totalAmt.toDouble())
                        .toLong()
                        .coerceIn(0L, selectedAmt)
                } else 0L
            }
            val scaledPending = (selectedAmt - scaledCompleted).coerceAtLeast(0L)

            val momDelta: Int? = previousSelectedAmount?.let { prev ->
                if (prev > 0L) {
                    (((selectedAmt - prev).toDouble() / prev.toDouble()) * 100.0)
                        .roundToInt()
                        .coerceIn(-999, 999)
                } else if (selectedAmt > 0L) {
                    100
                } else {
                    null
                }
            }
            previousSelectedAmount = selectedAmt

            points.add(
                MonthlyExpenseTrendPoint(
                    year = y,
                    month = m,
                    yearMonthKey = key,
                    shortMonthFa = JalaliCalendarEngine.getMonthName(m),
                    fullMonthYearFa = JalaliCalendarEngine.formatJalaliMonthYear(y, m),
                    isCurrentMonth = key == todayPrefix,
                    selectedAmountToman = selectedAmt,
                    totalAmountToman = totalAmt,
                    completedAmountToman = scaledCompleted,
                    pendingAmountToman = scaledPending,
                    milestoneAmountToman = milestoneAmt,
                    loanDueAmountToman = loanAmt,
                    checkAmountToman = checkAmt,
                    totalEventCount = agg?.totalEventCount ?: 0,
                    milestoneCount = agg?.milestoneCount ?: 0,
                    completedCount = agg?.completedCount ?: 0,
                    monthOverMonthDeltaPercent = momDelta
                )
            )
        }

        val totalWindowExpense = points.sumOf { it.selectedAmountToman }
        val nonZeroMonths = points.filter { it.selectedAmountToman > 0L }
        val avgMonthly = if (nonZeroMonths.isNotEmpty()) {
            totalWindowExpense / nonZeroMonths.size
        } else {
            0L
        }
        val peakMonth = nonZeroMonths.maxByOrNull { it.selectedAmountToman }
        val maxAmt = peakMonth?.selectedAmountToman ?: 0L
        val currentMonthAmt = points.firstOrNull { it.isCurrentMonth }?.selectedAmountToman ?: 0L
        val totalCompleted = points.sumOf { it.completedAmountToman }
        val totalPending = points.sumOf { it.pendingAmountToman }
        val completionPct = if (totalWindowExpense > 0L) {
            ((totalCompleted.toDouble() / totalWindowExpense.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        // Compute macro trend comparing second half average vs first half average
        val mid = points.size / 2
        val firstHalfAvg = points.take(mid).map { it.selectedAmountToman }.average()
        val secondHalfAvg = points.drop(mid).map { it.selectedAmountToman }.average()
        val rawChangePct = when {
            firstHalfAvg > 0.0 -> (((secondHalfAvg - firstHalfAvg) / firstHalfAvg) * 100.0)
                .roundToInt()
                .coerceIn(-999, 999)
            secondHalfAvg > 0.0 -> 100
            else -> 0
        }
        val direction = when {
            !points.any { it.selectedAmountToman > 0L } -> ExpenseTrendDirection.STABLE
            abs(rawChangePct) < 5 -> ExpenseTrendDirection.STABLE
            rawChangePct > 0 -> ExpenseTrendDirection.RISING
            else -> ExpenseTrendDirection.FALLING
        }

        return MonthlyExpenseTrendReport(
            points = points,
            horizonMonths = safeHorizon,
            filter = filter,
            totalWindowExpenseToman = totalWindowExpense,
            averageMonthlyExpenseToman = avgMonthly,
            maxPointAmountToman = maxAmt,
            peakMonth = peakMonth,
            currentMonthAmountToman = currentMonthAmt,
            totalCompletedToman = totalCompleted,
            totalPendingToman = totalPending,
            completionRatePercent = completionPct,
            trendDirection = direction,
            trendChangePercent = rawChangePct,
            hasAnyData = totalWindowExpense > 0L
        )
    }

    private fun selectAmountForFilter(
        agg: MonthlyMilestoneExpenseAggregate,
        filter: ExpenseTrendSeriesFilter
    ): Long {
        return when (filter) {
            ExpenseTrendSeriesFilter.ALL_EVENTS -> agg.totalAmountToman.coerceAtLeast(0L)
            ExpenseTrendSeriesFilter.PAYMENT_MILESTONES -> agg.milestoneAmountToman.coerceAtLeast(0L)
            ExpenseTrendSeriesFilter.LOAN_AND_CHECKS -> (agg.loanDueAmountToman + agg.checkAmountToman).coerceAtLeast(0L)
        }
    }

    private fun normalizeYearMonthKey(raw: String): String {
        val parsed = parseYearMonthPrefix(raw) ?: return raw.trim()
        return JalaliCalendarEngine.formatMonthPrefix(parsed.first, parsed.second)
    }

    private fun parseYearMonthPrefix(raw: String): Pair<Int, Int>? {
        val cleaned = raw.trim().replace("-", "/")
        val parts = cleaned.split("/")
        if (parts.size < 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        return y to m
    }
}
