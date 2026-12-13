package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualDebtPayoffSimulatorEngineTest {

    private val samplePortfolio = listOf(
        SimulatableDebtItem(
            id = 1L,
            title = "وام خرید خودرو",
            balanceToman = 100_000_000L,
            annualInterestRatePercent = 24.0,
            minimumMonthlyPaymentToman = 4_000_000L
        ),
        SimulatableDebtItem(
            id = 2L,
            title = "خرید قسطی موبایل",
            balanceToman = 18_000_000L,
            annualInterestRatePercent = 12.0,
            minimumMonthlyPaymentToman = 1_600_000L
        ),
        SimulatableDebtItem(
            id = 3L,
            title = "قرض خانوادگی",
            balanceToman = 30_000_000L,
            annualInterestRatePercent = 0.0,
            minimumMonthlyPaymentToman = 2_000_000L
        )
    )

    @Test
    fun extraMonthlyPayments_compressTimelineAndSaveInterestWithMilestones() {
        val result = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 4_000_000L,
            strategy = PayoffSimulatorStrategy.AVALANCHE,
            rolloverFreedPayments = true,
            startDateJalali = "1405/06/01"
        )

        assertEquals(148_000_000L, result.totalStartingDebtToman)
        assertTrue(result.acceleratedTotalMonths < result.baselineTotalMonths)
        assertEquals(result.baselineTotalMonths - result.acceleratedTotalMonths, result.monthsSaved)
        assertTrue(result.monthsSaved >= 8)
        assertTrue(result.totalInterestSavedToman > 10_000_000L)
        assertEquals(0L, result.monthlyTimeline[result.acceleratedTotalMonths].acceleratedTotalRemainingToman)
        assertEquals(0L, result.monthlyTimeline.last().baselineTotalRemainingToman)

        // All 3 debts must appear in milestones with sequential ranks 1..3 and matching timeline callouts
        assertEquals(3, result.debtMilestones.size)
        assertEquals(listOf(1, 2, 3), result.debtMilestones.map { it.payoffOrderRank })
        val allPaidTitlesInTimeline = result.monthlyTimeline.flatMap { it.debtsPaidOffThisMonth }.toSet()
        assertEquals(samplePortfolio.map { it.title }.toSet(), allPaidTitlesInTimeline)

        // Quick scenarios should be monotonically faster as extra monthly payment rises
        assertEquals(4, result.quickScenarios.size)
        for (i in 1 until result.quickScenarios.size) {
            assertTrue(result.quickScenarios[i].acceleratedMonths <= result.quickScenarios[i - 1].acceleratedMonths)
            assertTrue(result.quickScenarios[i].interestSavedToman >= result.quickScenarios[i - 1].interestSavedToman)
        }
    }

    @Test
    fun avalancheVsSnowball_differInInterestSavingsAndFirstKnockout() {
        val avalanche = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 3_000_000L,
            strategy = PayoffSimulatorStrategy.AVALANCHE,
            rolloverFreedPayments = true,
            startDateJalali = "1405/06/01",
            includeQuickScenarios = false
        )
        val snowball = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 3_000_000L,
            strategy = PayoffSimulatorStrategy.SNOWBALL,
            rolloverFreedPayments = true,
            startDateJalali = "1405/06/01",
            includeQuickScenarios = false
        )

        // Avalanche saves strictly more or equal interest by attacking 24% APR first
        assertTrue(avalanche.acceleratedTotalInterestToman <= snowball.acceleratedTotalInterestToman)
        // Snowball eliminates the smallest debt ("خرید قسطی موبایل", 18M) first and earlier than Avalanche
        val snowballFirst = snowball.debtMilestones.first()
        assertEquals(2L, snowballFirst.debtId)
        val avalancheMobile = avalanche.debtMilestones.first { it.debtId == 2L }
        assertTrue(snowballFirst.acceleratedPayoffMonth <= avalancheMobile.acceleratedPayoffMonth)
    }

    @Test
    fun lumpSumAndRollover_acceleratePayoffEvenFurther() {
        val noRollover = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 2_000_000L,
            oneTimeLumpSumToman = 0L,
            strategy = PayoffSimulatorStrategy.AVALANCHE,
            rolloverFreedPayments = false,
            includeQuickScenarios = false
        )
        val withRollover = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 2_000_000L,
            oneTimeLumpSumToman = 0L,
            strategy = PayoffSimulatorStrategy.AVALANCHE,
            rolloverFreedPayments = true,
            includeQuickScenarios = false
        )
        val withLumpSum = VisualDebtPayoffSimulatorEngine.simulate(
            debts = samplePortfolio,
            extraMonthlyPaymentToman = 2_000_000L,
            oneTimeLumpSumToman = 20_000_000L,
            strategy = PayoffSimulatorStrategy.AVALANCHE,
            rolloverFreedPayments = true,
            includeQuickScenarios = false
        )

        assertTrue(withRollover.acceleratedTotalMonths < noRollover.acceleratedTotalMonths)
        assertTrue(withLumpSum.acceleratedTotalMonths < withRollover.acceleratedTotalMonths)
        assertEquals(128_000_000L, withLumpSum.monthlyTimeline.first().acceleratedTotalRemainingToman)
    }

    @Test
    fun extractActiveDebts_excludesReceivablesAndPaidInstallments() {
        val obligations = listOf(
            ObligationEntity(
                id = 1L,
                counterpartyId = 1L,
                title = "وام فعال",
                category = ObligationCategory.INSTALLMENT_LOAN.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 10_000_000L,
                firstDueDateJalali = "1405/06/01"
            ),
            ObligationEntity(
                id = 2L,
                counterpartyId = 1L,
                title = "طلب از دوست",
                category = ObligationCategory.PERSONAL_RECEIVABLE.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 5_000_000L,
                firstDueDateJalali = "1405/06/01"
            )
        )
        val installments = listOf(
            InstallmentEntity(
                id = 10L, obligationId = 1L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/06/01", amountToman = 2_000_000L, paidAmountToman = 2_000_000L,
                status = InstallmentStatus.PAID.name
            ),
            InstallmentEntity(
                id = 11L, obligationId = 1L, installmentNumber = 2, title = "قسط ۲",
                dueDateJalali = "1405/07/01", amountToman = 2_000_000L,
                status = InstallmentStatus.PENDING.name
            ),
            InstallmentEntity(
                id = 20L, obligationId = 2L, installmentNumber = 1, title = "طلب ۱",
                dueDateJalali = "1405/07/01", amountToman = 5_000_000L,
                status = InstallmentStatus.PENDING.name
            )
        )

        val extracted = VisualDebtPayoffSimulatorEngine.extractActiveDebts(obligations, installments)
        assertEquals(1, extracted.size)
        assertEquals(1L, extracted.first().id)
        assertEquals(2_000_000L, extracted.first().balanceToman)
    }
}
