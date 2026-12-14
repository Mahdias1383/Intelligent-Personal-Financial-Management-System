package com.example.domain

import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveDebtMilestonesTimelineEngineTest {

    private val counterparties = listOf(
        CounterpartyEntity(id = 1L, name = "بانک ملت", category = EntityCategory.BANK.name),
        CounterpartyEntity(id = 2L, name = "دیجی‌پی", category = EntityCategory.BNPL_PLATFORM.name),
        CounterpartyEntity(id = 3L, name = "دوست", category = EntityCategory.PERSON.name)
    )

    @Test
    fun buildScheduledTimeline_highlightsExactPayoffMonthsAndDebtFreeMonth() {
        val loanA = ObligationEntity(
            id = 10L,
            counterpartyId = 2L,
            title = "خرید اقساطی لپ‌تاپ",
            category = ObligationCategory.BNPL_PURCHASE.name,
            principalAmountToman = 6_000_000L,
            profitOrFeeToman = 0L,
            installmentCount = 3,
            firstDueDateJalali = "1405/08/15"
        )
        val loanB = ObligationEntity(
            id = 20L,
            counterpartyId = 1L,
            title = "وام مسکن",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 20_000_000L,
            profitOrFeeToman = 4_000_000L,
            installmentCount = 6,
            firstDueDateJalali = "1405/08/25"
        )
        // Receivable must be excluded from active debts
        val receivable = ObligationEntity(
            id = 30L,
            counterpartyId = 3L,
            title = "طلب از همکار",
            category = ObligationCategory.PERSONAL_RECEIVABLE.name,
            principalAmountToman = 5_000_000L,
            installmentCount = 2,
            firstDueDateJalali = "1405/09/01"
        )

        val installments = listOf(
            // Loan A: 3 unpaid installments -> 1405/08, 1405/09, 1405/10 (finishes in 1405/10!)
            InstallmentEntity(id = 1L, obligationId = 10L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/08/15", amountToman = 2_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 2L, obligationId = 10L, installmentNumber = 2, title = "قسط ۲", dueDateJalali = "1405/09/15", amountToman = 2_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 3L, obligationId = 10L, installmentNumber = 3, title = "قسط ۳", dueDateJalali = "1405/10/15", amountToman = 2_000_000L, status = InstallmentStatus.PENDING.name),

            // Loan B: 6 unpaid installments -> 1405/08 .. 1406/01 (finishes in 1406/01!)
            InstallmentEntity(id = 4L, obligationId = 20L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/08/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 5L, obligationId = 20L, installmentNumber = 2, title = "قسط ۲", dueDateJalali = "1405/09/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 6L, obligationId = 20L, installmentNumber = 3, title = "قسط ۳", dueDateJalali = "1405/10/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 7L, obligationId = 20L, installmentNumber = 4, title = "قسط ۴", dueDateJalali = "1405/11/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 8L, obligationId = 20L, installmentNumber = 5, title = "قسط ۵", dueDateJalali = "1405/12/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 9L, obligationId = 20L, installmentNumber = 6, title = "قسط ۶", dueDateJalali = "1406/01/25", amountToman = 4_000_000L, status = InstallmentStatus.PENDING.name),

            // Receivable installment (must be ignored)
            InstallmentEntity(id = 10L, obligationId = 30L, installmentNumber = 1, title = "طلب ۱", dueDateJalali = "1405/09/01", amountToman = 5_000_000L, status = InstallmentStatus.PENDING.name)
        )

        val report = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = listOf(loanA, loanB, receivable),
            installments = installments,
            counterparties = counterparties,
            todayJalali = "1405/08/10",
            accelerationMode = TimelineAccelerationMode.SCHEDULED
        )

        assertTrue(report.hasActiveDebts)
        assertEquals(2, report.activeLoansCount)
        assertEquals(30_000_000L, report.totalRemainingDebtToman)
        assertEquals("1406/01", report.debtFreeYearMonth)
        assertEquals(6, report.totalMonthsToDebtFree)
        assertEquals(listOf(1405, 1406), report.availableYears)

        // Loan A finishes in 1405/10
        val octNode = report.monthlyMilestones.find { it.yearMonth == "1405/10" }
        assertNotNull(octNode)
        assertTrue(octNode!!.isPayoffMilestoneMonth)
        assertFalse(octNode.isDebtFreeMonth)
        assertEquals(1, octNode.paidOffLoans.size)
        assertEquals(10L, octNode.paidOffLoans.first().obligationId)
        assertEquals(2_000_000L, octNode.freedMonthlyCashflowThisMonthToman)
        assertTrue(octNode.duePayments.any { it.obligationId == 10L && it.isFinalPayoffPayment })

        // Loan B finishes in 1406/01 -> Debt-Free Month!
        val finalNode = report.monthlyMilestones.last()
        assertEquals("1406/01", finalNode.yearMonth)
        assertTrue(finalNode.isPayoffMilestoneMonth)
        assertTrue(finalNode.isDebtFreeMonth)
        assertEquals(0L, finalNode.remainingPortfolioBalanceAfterMonthToman)
        assertEquals(0, finalNode.activeLoansCountAfterMonth)
        assertEquals(6_000_000L, finalNode.cumulativeFreedCashflowToman)

        // Monotonically non-increasing remaining balance across all months
        for (i in 1 until report.monthlyMilestones.size) {
            assertTrue(
                report.monthlyMilestones[i].remainingPortfolioBalanceAfterMonthToman <=
                    report.monthlyMilestones[i - 1].remainingPortfolioBalanceAfterMonthToman
            )
        }
    }

    @Test
    fun buildScheduledTimeline_capturesOverdueCarryoverAndSameMonthDoublePayoff() {
        val loan1 = ObligationEntity(
            id = 100L,
            counterpartyId = 1L,
            title = "وام اول",
            principalAmountToman = 2_000_000L,
            installmentCount = 2,
            firstDueDateJalali = "1405/07/10"
        )
        val loan2 = ObligationEntity(
            id = 200L,
            counterpartyId = 2L,
            title = "وام دوم",
            principalAmountToman = 3_000_000L,
            installmentCount = 2,
            firstDueDateJalali = "1405/08/10"
        )

        val installments = listOf(
            // Loan 1 has 1 overdue from 1405/07 and final due in 1405/09
            InstallmentEntity(id = 1L, obligationId = 100L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/07/10", amountToman = 1_000_000L, status = InstallmentStatus.OVERDUE.name),
            InstallmentEntity(id = 2L, obligationId = 100L, installmentNumber = 2, title = "قسط ۲", dueDateJalali = "1405/09/10", amountToman = 1_000_000L, status = InstallmentStatus.PENDING.name),
            // Loan 2 also finishes in 1405/09!
            InstallmentEntity(id = 3L, obligationId = 200L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/08/10", amountToman = 1_500_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 4L, obligationId = 200L, installmentNumber = 2, title = "قسط ۲", dueDateJalali = "1405/09/10", amountToman = 1_500_000L, status = InstallmentStatus.PENDING.name)
        )

        val report = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = listOf(loan1, loan2),
            installments = installments,
            counterparties = counterparties,
            todayJalali = "1405/08/20"
        )

        val currentMonthNode = report.monthlyMilestones.first()
        assertEquals("1405/08", currentMonthNode.yearMonth)
        assertTrue(currentMonthNode.overdueCarryoverCount >= 1)
        assertTrue(currentMonthNode.overdueCarryoverToman >= 1_000_000L)

        val payoffNode = report.monthlyMilestones.find { it.yearMonth == "1405/09" }
        assertNotNull(payoffNode)
        assertEquals(2, payoffNode!!.paidOffLoans.size)
        assertTrue(payoffNode.isDebtFreeMonth)
        assertEquals(2_500_000L, payoffNode.freedMonthlyCashflowThisMonthToman)
    }

    @Test
    fun buildAcceleratedTimeline_pullsExactPayoffMonthsEarlier() {
        val smallLoan = ObligationEntity(
            id = 1L,
            counterpartyId = 2L,
            title = "وام کوچک",
            principalAmountToman = 6_000_000L,
            installmentCount = 6,
            firstDueDateJalali = "1405/08/10"
        )
        val largeLoan = ObligationEntity(
            id = 2L,
            counterpartyId = 1L,
            title = "وام بزرگ",
            principalAmountToman = 24_000_000L,
            profitOrFeeToman = 6_000_000L,
            installmentCount = 10,
            firstDueDateJalali = "1405/08/15"
        )

        val installments = (0 until 6).map { idx ->
            val ym = com.example.core.JalaliCalendarEngine.addJalaliMonths("1405/08/10", idx)
            InstallmentEntity(
                id = (idx + 1).toLong(),
                obligationId = 1L,
                installmentNumber = idx + 1,
                title = "قسط ${idx + 1}",
                dueDateJalali = ym,
                amountToman = 1_000_000L,
                status = InstallmentStatus.PENDING.name
            )
        } + (0 until 10).map { idx ->
            val ym = com.example.core.JalaliCalendarEngine.addJalaliMonths("1405/08/15", idx)
            InstallmentEntity(
                id = (idx + 100).toLong(),
                obligationId = 2L,
                installmentNumber = idx + 1,
                title = "قسط ${idx + 1}",
                dueDateJalali = ym,
                amountToman = 3_000_000L,
                status = InstallmentStatus.PENDING.name
            )
        }

        val scheduledReport = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = listOf(smallLoan, largeLoan),
            installments = installments,
            counterparties = counterparties,
            todayJalali = "1405/08/01",
            accelerationMode = TimelineAccelerationMode.SCHEDULED
        )
        val snowballReport = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = listOf(smallLoan, largeLoan),
            installments = installments,
            counterparties = counterparties,
            todayJalali = "1405/08/01",
            accelerationMode = TimelineAccelerationMode.SNOWBALL,
            extraMonthlyPaymentToman = 3_000_000L
        )

        assertTrue(snowballReport.totalMonthsToDebtFree < scheduledReport.totalMonthsToDebtFree)
        assertTrue(snowballReport.monthsSavedVsScheduled > 0)
        assertEquals(0L, snowballReport.monthlyMilestones.last().remainingPortfolioBalanceAfterMonthToman)
        assertTrue(snowballReport.monthlyMilestones.last().isDebtFreeMonth)
    }

    @Test
    fun filterMilestones_andEmptyPortfolioBehavePredictably() {
        val emptyReport = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = counterparties,
            todayJalali = "1405/08/01"
        )
        assertFalse(emptyReport.hasActiveDebts)
        assertEquals(0, emptyReport.activeLoansCount)
        assertTrue(emptyReport.monthlyMilestones.isEmpty())

        val loan = ObligationEntity(
            id = 77L,
            counterpartyId = 1L,
            title = "وام تست",
            principalAmountToman = 4_000_000L,
            installmentCount = 4,
            firstDueDateJalali = "1405/10/10"
        )
        val insts = (0 until 4).map { idx ->
            InstallmentEntity(
                id = (idx + 1).toLong(),
                obligationId = 77L,
                installmentNumber = idx + 1,
                title = "قسط ${idx + 1}",
                dueDateJalali = com.example.core.JalaliCalendarEngine.addJalaliMonths("1405/10/10", idx),
                amountToman = 1_000_000L,
                status = InstallmentStatus.PENDING.name
            )
        }
        val report = ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = listOf(loan),
            installments = insts,
            counterparties = counterparties,
            todayJalali = "1405/10/01"
        )

        val payoffOnly = ActiveDebtMilestonesTimelineEngine.filterMilestones(
            report = report,
            filterMode = DebtTimelineFilterMode.PAYOFF_MILESTONES_ONLY
        )
        assertTrue(payoffOnly.any { it.isDebtFreeMonth && it.yearMonth == "1406/01" })

        val year1406Only = ActiveDebtMilestonesTimelineEngine.filterMilestones(
            report = report,
            filterMode = DebtTimelineFilterMode.ALL_MONTHS,
            selectedYear = 1406
        )
        assertEquals(1, year1406Only.size)
        assertEquals("1406/01", year1406Only.first().yearMonth)
    }
}
