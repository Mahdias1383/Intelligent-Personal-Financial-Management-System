package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests verifying [DebtStrategyChartDataEngine] dataset alignment,
 * cumulative interest monotonicity, Debt Avalanche vs. Debt Snowball interest savings,
 * extra monthly payment sensitivity, and safe month-index sampling.
 */
class DebtStrategyChartDataEngineTest {

    private fun buildCompetingStrategyDebts(): List<CalculatorDebtItem> = listOf(
        // Small balance, low APR -> targeted first by Debt Snowball
        CalculatorDebtItem(
            id = "small_low_apr",
            name = "قرض‌الحسنه کوچک",
            balanceToman = 10_000_000L,
            annualInterestRatePercent = 4.0,
            minimumPaymentToman = 1_000_000L
        ),
        // Larger balance, high APR -> targeted first by Debt Avalanche
        CalculatorDebtItem(
            id = "large_high_apr",
            name = "وام با نرخ سود بالا",
            balanceToman = 50_000_000L,
            annualInterestRatePercent = 30.0,
            minimumPaymentToman = 2_500_000L
        ),
        // Medium balance, medium APR
        CalculatorDebtItem(
            id = "medium_mid_apr",
            name = "خرید اقساطی متوسط",
            balanceToman = 25_000_000L,
            annualInterestRatePercent = 18.0,
            minimumPaymentToman = 1_600_000L
        )
    )

    @Test
    fun `buildDataset aligns curves across 0 to maxMonths with monotonic cumulative interest`() {
        val report = DebtStrategyCalculatorEngine.compareStrategies(
            debts = buildCompetingStrategyDebts(),
            extraMonthlyPaymentToman = 3_000_000L,
            startDateJalali = "1404/01/01"
        )
        val dataset = DebtStrategyChartDataEngine.buildDataset(report)

        assertTrue("Expected multi-month amortization horizon", dataset.maxMonths > 1)
        assertEquals(dataset.maxMonths + 1, dataset.alignedSeries.size)
        assertEquals(0, dataset.alignedSeries.first().monthIndex)
        assertEquals(dataset.maxMonths, dataset.alignedSeries.last().monthIndex)
        assertEquals(3, dataset.impactBars.size)

        // Cumulative interest must be monotonically non-decreasing for all 3 strategies
        for (i in 1 until dataset.alignedSeries.size) {
            val prev = dataset.alignedSeries[i - 1]
            val curr = dataset.alignedSeries[i]
            assertTrue(
                "Avalanche cumulative interest regressed at month ${curr.monthIndex}",
                curr.avalancheCumulativeInterestToman >= prev.avalancheCumulativeInterestToman
            )
            assertTrue(
                "Snowball cumulative interest regressed at month ${curr.monthIndex}",
                curr.snowballCumulativeInterestToman >= prev.snowballCumulativeInterestToman
            )
            assertTrue(
                "Minimum-only cumulative interest regressed at month ${curr.monthIndex}",
                curr.minimumOnlyCumulativeInterestToman >= prev.minimumOnlyCumulativeInterestToman
            )
        }

        // At the end of the horizon, all strategies reach zero remaining balance
        val finalPoint = dataset.alignedSeries.last()
        assertEquals(0L, finalPoint.avalancheBalanceToman)
        assertEquals(0L, finalPoint.snowballBalanceToman)
        assertEquals(0L, finalPoint.minimumOnlyBalanceToman)
    }

    @Test
    fun `avalanche saves more interest than snowball and both outperform minimum only`() {
        val report = DebtStrategyCalculatorEngine.compareStrategies(
            debts = buildCompetingStrategyDebts(),
            extraMonthlyPaymentToman = 3_000_000L,
            startDateJalali = "1404/01/01"
        )
        val dataset = DebtStrategyChartDataEngine.buildDataset(report)

        assertTrue(
            "Expected Avalanche interest (${report.avalanche.totalInterestPaidToman}) < Snowball (${report.snowball.totalInterestPaidToman})",
            report.avalanche.totalInterestPaidToman < report.snowball.totalInterestPaidToman
        )
        assertTrue(
            "Expected Snowball interest (${report.snowball.totalInterestPaidToman}) < Minimum-Only (${report.minimumOnlyTotalInterestToman})",
            report.snowball.totalInterestPaidToman < report.minimumOnlyTotalInterestToman
        )
        assertTrue(
            "Expected positive interest gap between Avalanche and Snowball",
            dataset.avalancheVsSnowballInterestGapToman > 0L
        )
        assertTrue(
            "Expected Avalanche reduction percent >= Snowball reduction percent",
            dataset.avalancheInterestReductionPercent >= dataset.snowballInterestReductionPercent
        )

        val minBar = dataset.impactBars.first { it.id == "minimum_only" }
        val sbBar = dataset.impactBars.first { it.id == "snowball" }
        val avBar = dataset.impactBars.first { it.id == "avalanche" }
        assertTrue(avBar.interestBarFraction <= sbBar.interestBarFraction)
        assertTrue(sbBar.interestBarFraction <= minBar.interestBarFraction)
    }

    @Test
    fun `higher extra monthly payment strictly reduces total interest and time to debt free`() {
        val debts = buildCompetingStrategyDebts()
        val lowExtra = DebtStrategyCalculatorEngine.compareStrategies(
            debts = debts,
            extraMonthlyPaymentToman = 1_000_000L,
            startDateJalali = "1404/01/01"
        )
        val highExtra = DebtStrategyCalculatorEngine.compareStrategies(
            debts = debts,
            extraMonthlyPaymentToman = 8_000_000L,
            startDateJalali = "1404/01/01"
        )

        assertTrue(
            "Higher extra payment should reduce Avalanche months to debt-free",
            highExtra.avalanche.monthsToDebtFree < lowExtra.avalanche.monthsToDebtFree
        )
        assertTrue(
            "Higher extra payment should reduce Snowball months to debt-free",
            highExtra.snowball.monthsToDebtFree < lowExtra.snowball.monthsToDebtFree
        )
        assertTrue(
            "Higher extra payment should reduce Avalanche total interest",
            highExtra.avalanche.totalInterestPaidToman < lowExtra.avalanche.totalInterestPaidToman
        )
        assertTrue(
            "Higher extra payment should reduce Snowball total interest",
            highExtra.snowball.totalInterestPaidToman < lowExtra.snowball.totalInterestPaidToman
        )
    }

    @Test
    fun `sampleAtMonth safely clamps out of range indices`() {
        val report = DebtStrategyCalculatorEngine.compareStrategies(
            debts = DebtStrategyCalculatorEngine.createSampleScenarioDebts(),
            extraMonthlyPaymentToman = 2_000_000L,
            startDateJalali = "1404/01/01"
        )
        val dataset = DebtStrategyChartDataEngine.buildDataset(report)

        val belowZero = DebtStrategyChartDataEngine.sampleAtMonth(dataset, -10)
        assertEquals(0, belowZero.monthIndex)

        val aboveMax = DebtStrategyChartDataEngine.sampleAtMonth(dataset, dataset.maxMonths + 500)
        assertEquals(dataset.maxMonths, aboveMax.monthIndex)
    }
}
