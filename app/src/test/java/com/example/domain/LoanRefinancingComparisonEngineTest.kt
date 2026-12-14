package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests verifying [LoanRefinancingComparisonEngine] savings math,
 * origination fees & early prepayment penalties, break-even horizon, dual-offer ranking,
 * and cumulative outflow monotonicity.
 */
class LoanRefinancingComparisonEngineTest {

    private fun buildHighInterestDebts(): List<ConsolidatableDebtItem> = listOf(
        LoanRefinancingComparisonEngine.createCustomHighInterestDebt(
            id = 1L,
            titleFa = "کارت اعتباری ۳۴ درصدی",
            remainingPrincipalToman = 40_000_000L,
            annualRatePercent = 34.0,
            remainingMonths = 18
        ),
        LoanRefinancingComparisonEngine.createCustomHighInterestDebt(
            id = 2L,
            titleFa = "تسهیلات خرید کالا ۲۸ درصدی",
            remainingPrincipalToman = 60_000_000L,
            annualRatePercent = 28.0,
            remainingMonths = 24
        )
    )

    @Test
    fun `consolidating high interest debts into lower rate loan computes positive total savings and break even`() {
        val debts = buildHighInterestDebts()
        val offerLowRate = RefinancingOfferSpec(
            id = "low_rate_offer",
            labelFa = "وام ۱۴ درصدی",
            annualRatePercent = 14.0,
            termMonths = 24,
            originationFeePercent = 1.5,
            earlyPrepaymentPenaltyPercent = 0.5
        )

        val report = LoanRefinancingComparisonEngine.compareOffers(
            allDebts = debts,
            selectedDebtIds = setOf(1L, 2L),
            offers = listOf(offerLowRate),
            startDateJalali = "1405/01/01"
        )

        assertEquals(2, report.selectedDebts.size)
        assertEquals(100_000_000L, report.currentTotalPrincipalToman)
        assertTrue(report.currentWeightedAnnualRatePercent > 29.0)

        val eval = report.offerEvaluations.single()
        assertEquals(1_500_000L, eval.originationFeeToman)
        assertEquals(500_000L, eval.prepaymentPenaltyToman)
        assertEquals(2_000_000L, eval.totalUpfrontFeesToman)
        assertTrue("Expected positive net interest savings", eval.netInterestSavingsToman > 0L)
        assertTrue("Expected positive net total savings after fees", eval.netTotalSavingsToman > 0L)
        assertEquals(ConsolidationVerdict.STRONGLY_ADVANTAGEOUS, eval.verdict)
        assertNotNull("Expected valid break-even month", eval.breakEvenMonth)
        assertTrue(eval.breakEvenMonth!! in 1..24)
        assertEquals("low_rate_offer", report.bestOffer?.spec?.id)
    }

    @Test
    fun `comparing two offers selects the higher net savings offer and produces monotonic cumulative curves`() {
        val debts = buildHighInterestDebts()
        val offerBank18 = RefinancingOfferSpec(
            id = "bank_18",
            labelFa = "وام ۱۸ درصدی",
            annualRatePercent = 18.0,
            termMonths = 24,
            originationFeePercent = 1.0
        )
        val offerQarz4 = RefinancingOfferSpec(
            id = "qarz_4",
            labelFa = "قرض‌الحسنه ۴ درصدی",
            annualRatePercent = 4.0,
            termMonths = 24,
            originationFeePercent = 2.0
        )

        val report = LoanRefinancingComparisonEngine.compareOffers(
            allDebts = debts,
            selectedDebtIds = setOf(1L, 2L),
            offers = listOf(offerBank18, offerQarz4),
            startDateJalali = "1405/01/01"
        )

        assertEquals(2, report.offerEvaluations.size)
        assertEquals("qarz_4", report.bestOffer?.spec?.id)

        val eval18 = report.offerEvaluations.first { it.spec.id == "bank_18" }
        val eval4 = report.offerEvaluations.first { it.spec.id == "qarz_4" }
        assertTrue(eval4.netTotalSavingsToman > eval18.netTotalSavingsToman)

        // Verify cumulative outflow curves are monotonically non-decreasing
        val curve = eval4.cumulativeCurve
        assertEquals(25, curve.size) // month 0..24
        assertEquals(eval4.totalUpfrontFeesToman, curve.first().refinancedCumulativeOutflowToman)
        assertEquals(eval4.newTotalCostToman, curve.last().refinancedCumulativeOutflowToman)
        assertEquals(report.currentTotalRemainingCostToman, curve.last().statusQuoCumulativeOutflowToman)
        for (i in 1 until curve.size) {
            assertTrue(curve[i].statusQuoCumulativeOutflowToman >= curve[i - 1].statusQuoCumulativeOutflowToman)
            assertTrue(curve[i].refinancedCumulativeOutflowToman >= curve[i - 1].refinancedCumulativeOutflowToman)
        }
    }

    @Test
    fun `refinancing into a higher rate loan yields negative net savings and null bestOffer`() {
        val lowRateDebt = LoanRefinancingComparisonEngine.createCustomHighInterestDebt(
            id = 9L,
            titleFa = "وام قرض‌الحسنه ۴ درصدی",
            remainingPrincipalToman = 50_000_000L,
            annualRatePercent = 4.0,
            remainingMonths = 18
        )
        val expensiveOffer = RefinancingOfferSpec(
            id = "expensive_28",
            labelFa = "وام ۲۸ درصدی",
            annualRatePercent = 28.0,
            termMonths = 18,
            originationFeePercent = 2.0
        )

        val report = LoanRefinancingComparisonEngine.compareOffers(
            allDebts = listOf(lowRateDebt),
            selectedDebtIds = setOf(9L),
            offers = listOf(expensiveOffer),
            startDateJalali = "1405/01/01"
        )

        val eval = report.offerEvaluations.single()
        assertTrue("Expected negative total savings", eval.netTotalSavingsToman < 0L)
        assertEquals(ConsolidationVerdict.NOT_ADVANTAGEOUS, eval.verdict)
        assertNull(eval.breakEvenMonth)
        assertNull(report.bestOffer)
    }
}
