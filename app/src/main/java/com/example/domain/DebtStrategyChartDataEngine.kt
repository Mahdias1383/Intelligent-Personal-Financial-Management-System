package com.example.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive chart mode selector for the Debt Snowball vs. Debt Avalanche visualization studio.
 */
enum class DebtComparisonChartMode(
    val labelFa: String,
    val subtitleFa: String
) {
    BALANCE_AREA(
        labelFa = "مانده بدهی",
        subtitleFa = "روند کاهش اصل بدهی تا صفر شدن در هر استراتژی"
    ),
    CUMULATIVE_INTEREST(
        labelFa = "سود تجمعی",
        subtitleFa = "شکاف سود پرداختی میان بهمن، گلوله برفی و حداقل قسط"
    ),
    IMPACT_BARS(
        labelFa = "مقایسه ستونی",
        subtitleFa = "مقایسه مستقیم کل سود پرداختی و زمان آزادی از بدهی"
    )
}

/**
 * Single aligned month snapshot across all 3 repayment curves for interactive tooltip readouts.
 */
data class AlignedStrategyMonthPoint(
    val monthIndex: Int,
    val monthLabelFa: String,
    val avalancheBalanceToman: Long,
    val snowballBalanceToman: Long,
    val minimumOnlyBalanceToman: Long,
    val avalancheCumulativeInterestToman: Long,
    val snowballCumulativeInterestToman: Long,
    val minimumOnlyCumulativeInterestToman: Long,
    val avalancheClearedCount: Int,
    val snowballClearedCount: Int
) {
    val avalancheInterestSavedVsMinimumAtMonthToman: Long
        get() = (minimumOnlyCumulativeInterestToman - avalancheCumulativeInterestToman).coerceAtLeast(0L)

    val snowballInterestSavedVsMinimumAtMonthToman: Long
        get() = (minimumOnlyCumulativeInterestToman - snowballCumulativeInterestToman).coerceAtLeast(0L)

    val avalancheInterestAdvantageOverSnowballAtMonthToman: Long
        get() = (snowballCumulativeInterestToman - avalancheCumulativeInterestToman).coerceAtLeast(0L)
}

/**
 * Normalized comparison bar item for the Grouped BarChart view (Total Interest & Months to Debt-Free).
 */
data class StrategyImpactBarMetric(
    val id: String,
    val labelFa: String,
    val shortLabelFa: String,
    val totalInterestToman: Long,
    val interestBarFraction: Float,
    val monthsToDebtFree: Int,
    val monthsBarFraction: Float,
    val debtFreeMonthLabelFa: String,
    val interestSavedVsMinimumToman: Long,
    val monthsSavedVsMinimum: Int
)

/**
 * Complete chart-ready visual dataset derived from [DebtStrategyComparisonReport].
 */
data class DebtStrategyChartDataset(
    val maxMonths: Int,
    val maxBalanceToman: Long,
    val maxCumulativeInterestToman: Long,
    val alignedSeries: List<AlignedStrategyMonthPoint>,
    val impactBars: List<StrategyImpactBarMetric>,
    val avalancheInterestReductionPercent: Int,
    val snowballInterestReductionPercent: Int,
    val avalancheVsSnowballInterestGapToman: Long,
    val avalancheVsSnowballMonthsGap: Int
)

/**
 * Pure-JVM chart dataset builder that aligns Minimum-Only, Debt Snowball, and Debt Avalanche
 * amortization curves on a common monthly X-axis for interactive Area, Line, and Bar charts.
 */
object DebtStrategyChartDataEngine {

    fun buildDataset(report: DebtStrategyComparisonReport): DebtStrategyChartDataset {
        val maxMonths = maxOf(
            report.minimumOnlyCurve.lastOrNull()?.monthIndex ?: 1,
            report.avalanche.monthlyCurve.lastOrNull()?.monthIndex ?: 1,
            report.snowball.monthlyCurve.lastOrNull()?.monthIndex ?: 1,
            1
        )
        val maxBalance = maxOf(
            report.totalStartingBalanceToman,
            report.minimumOnlyCurve.maxOfOrNull { it.remainingBalanceToman } ?: 0L,
            1L
        )
        val maxInterest = maxOf(
            report.minimumOnlyTotalInterestToman,
            report.avalanche.totalInterestPaidToman,
            report.snowball.totalInterestPaidToman,
            1L
        )

        val aligned = (0..maxMonths).map { month ->
            val av = sampleCurveAtMonth(report.avalanche.monthlyCurve, month)
            val sb = sampleCurveAtMonth(report.snowball.monthlyCurve, month)
            val mn = sampleCurveAtMonth(report.minimumOnlyCurve, month)
            val label = mn?.monthLabelFa ?: av?.monthLabelFa ?: sb?.monthLabelFa ?: ""

            AlignedStrategyMonthPoint(
                monthIndex = month,
                monthLabelFa = label,
                avalancheBalanceToman = av?.remainingBalanceToman ?: 0L,
                snowballBalanceToman = sb?.remainingBalanceToman ?: 0L,
                minimumOnlyBalanceToman = mn?.remainingBalanceToman ?: 0L,
                avalancheCumulativeInterestToman = av?.cumulativeInterestToman ?: report.avalanche.totalInterestPaidToman,
                snowballCumulativeInterestToman = sb?.cumulativeInterestToman ?: report.snowball.totalInterestPaidToman,
                minimumOnlyCumulativeInterestToman = mn?.cumulativeInterestToman ?: report.minimumOnlyTotalInterestToman,
                avalancheClearedCount = av?.clearedCount ?: report.debtsCount,
                snowballClearedCount = sb?.clearedCount ?: report.debtsCount
            )
        }

        val maxBarMonths = maxOf(
            report.minimumOnlyMonths,
            report.snowball.monthsToDebtFree,
            report.avalanche.monthsToDebtFree,
            1
        )

        val bars = listOf(
            StrategyImpactBarMetric(
                id = "minimum_only",
                labelFa = "فقط حداقل قسط",
                shortLabelFa = "حداقل قسط",
                totalInterestToman = report.minimumOnlyTotalInterestToman,
                interestBarFraction = (report.minimumOnlyTotalInterestToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                monthsToDebtFree = report.minimumOnlyMonths,
                monthsBarFraction = (report.minimumOnlyMonths.toFloat() / maxBarMonths.toFloat()).coerceIn(0f, 1f),
                debtFreeMonthLabelFa = report.minimumOnlyDebtFreeMonthLabelFa,
                interestSavedVsMinimumToman = 0L,
                monthsSavedVsMinimum = 0
            ),
            StrategyImpactBarMetric(
                id = "snowball",
                labelFa = "گلوله برفی (Snowball)",
                shortLabelFa = "گلوله برفی",
                totalInterestToman = report.snowball.totalInterestPaidToman,
                interestBarFraction = (report.snowball.totalInterestPaidToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                monthsToDebtFree = report.snowball.monthsToDebtFree,
                monthsBarFraction = (report.snowball.monthsToDebtFree.toFloat() / maxBarMonths.toFloat()).coerceIn(0f, 1f),
                debtFreeMonthLabelFa = report.snowball.debtFreeMonthLabelFa,
                interestSavedVsMinimumToman = report.snowball.interestSavedVsMinimumOnlyToman,
                monthsSavedVsMinimum = report.snowball.monthsSavedVsMinimumOnly
            ),
            StrategyImpactBarMetric(
                id = "avalanche",
                labelFa = "روش بهمن (Avalanche)",
                shortLabelFa = "روش بهمن",
                totalInterestToman = report.avalanche.totalInterestPaidToman,
                interestBarFraction = (report.avalanche.totalInterestPaidToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                monthsToDebtFree = report.avalanche.monthsToDebtFree,
                monthsBarFraction = (report.avalanche.monthsToDebtFree.toFloat() / maxBarMonths.toFloat()).coerceIn(0f, 1f),
                debtFreeMonthLabelFa = report.avalanche.debtFreeMonthLabelFa,
                interestSavedVsMinimumToman = report.avalanche.interestSavedVsMinimumOnlyToman,
                monthsSavedVsMinimum = report.avalanche.monthsSavedVsMinimumOnly
            )
        )

        val avPct = if (report.minimumOnlyTotalInterestToman > 0L) {
            ((report.avalanche.interestSavedVsMinimumOnlyToman.toDouble() / report.minimumOnlyTotalInterestToman.toDouble()) * 100.0)
                .roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        val sbPct = if (report.minimumOnlyTotalInterestToman > 0L) {
            ((report.snowball.interestSavedVsMinimumOnlyToman.toDouble() / report.minimumOnlyTotalInterestToman.toDouble()) * 100.0)
                .roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        return DebtStrategyChartDataset(
            maxMonths = maxMonths,
            maxBalanceToman = maxBalance,
            maxCumulativeInterestToman = maxInterest,
            alignedSeries = aligned,
            impactBars = bars,
            avalancheInterestReductionPercent = avPct,
            snowballInterestReductionPercent = sbPct,
            avalancheVsSnowballInterestGapToman = abs(report.snowball.totalInterestPaidToman - report.avalanche.totalInterestPaidToman),
            avalancheVsSnowballMonthsGap = abs(report.snowball.monthsToDebtFree - report.avalanche.monthsToDebtFree)
        )
    }

    fun sampleAtMonth(
        dataset: DebtStrategyChartDataset,
        monthIndex: Int
    ): AlignedStrategyMonthPoint {
        if (dataset.alignedSeries.isEmpty()) {
            return AlignedStrategyMonthPoint(0, "", 0L, 0L, 0L, 0L, 0L, 0L, 0, 0)
        }
        val safeIdx = monthIndex.coerceIn(0, dataset.alignedSeries.lastIndex)
        return dataset.alignedSeries[safeIdx]
    }

    private fun sampleCurveAtMonth(
        curve: List<StrategyMonthlyBalancePoint>,
        targetMonth: Int
    ): StrategyMonthlyBalancePoint? {
        if (curve.isEmpty()) return null
        if (targetMonth <= curve.first().monthIndex) return curve.first()
        val last = curve.last()
        if (targetMonth >= last.monthIndex) {
            // After payoff month, balance stays 0 and cumulative interest stays frozen at final total
            return last.copy(monthIndex = targetMonth, remainingBalanceToman = 0L)
        }
        return curve.firstOrNull { it.monthIndex == targetMonth }
            ?: curve.lastOrNull { it.monthIndex <= targetMonth }
            ?: curve.first()
    }
}
