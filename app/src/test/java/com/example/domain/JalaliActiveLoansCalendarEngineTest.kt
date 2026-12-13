package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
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

class JalaliActiveLoansCalendarEngineTest {

    @Test
    fun buildMonthCalendar_highlightsScheduledPaymentsAndMilestonesAcrossActiveLoans() {
        val bankCp = CounterpartyEntity(
            id = 1L,
            name = "بانک مسکن",
            category = EntityCategory.BANK.name
        )
        val activeMortgage = ObligationEntity(
            id = 10L,
            counterpartyId = 1L,
            title = "وام مسکن",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 40_000_000L,
            firstDueDateJalali = "1405/08/05",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE
        )
        val paidOffLoan = ObligationEntity(
            id = 11L,
            counterpartyId = 1L,
            title = "وام تسویه‌شده",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 5_000_000L,
            firstDueDateJalali = "1405/08/10"
        )
        val receivable = ObligationEntity(
            id = 12L,
            counterpartyId = 1L,
            title = "طلب شخصی",
            category = ObligationCategory.PERSONAL_RECEIVABLE.name,
            principalAmountToman = 10_000_000L,
            firstDueDateJalali = "1405/08/12"
        )

        val installments = listOf(
            // 4 installments for activeMortgage -> #1 First, #2 Halfway (50%), #4 Final Payoff
            InstallmentEntity(1L, 10L, 1, "قسط ۱", "1405/08/05", 10_000_000L, paidAmountToman = 10_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(2L, 10L, 2, "قسط ۲", "1405/09/05", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(3L, 10L, 3, "قسط ۳", "1405/10/05", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(4L, 10L, 4, "قسط ۴", "1405/11/05", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            // Paid-off loan should not count as an active loan
            InstallmentEntity(5L, 11L, 1, "قسط تسویه‌شده", "1405/09/10", 5_000_000L, paidAmountToman = 5_000_000L, status = InstallmentStatus.PAID.name),
            // Receivable should be excluded from active loans calendar
            InstallmentEntity(6L, 12L, 1, "طلب", "1405/09/12", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name)
        )

        val customGoal = DebtPayoffGoalEntity(
            id = 1L,
            obligationId = 10L,
            targetPayoffDateJalali = "1405/09/25"
        )

        val azarCal = JalaliActiveLoansCalendarEngine.buildMonthCalendar(
            year = 1405,
            month = 9,
            obligations = listOf(activeMortgage, paidOffLoan, receivable),
            installments = installments,
            counterparties = listOf(bankCp),
            debtPayoffGoals = listOf(customGoal),
            todayJalali = "1405/09/01"
        )

        assertEquals(1, azarCal.activeLoansCount)
        assertEquals(30, azarCal.monthLength) // Azar has 30 days
        assertEquals(1, azarCal.monthScheduledPaymentsCount)
        assertEquals(10_000_000L, azarCal.monthUnpaidDueToman)

        val day5 = azarCal.days.first { it.dayOfMonth == 5 }
        assertEquals(1, day5.payments.size)
        assertTrue(day5.hasMajorMilestone)
        assertEquals(LoanDueMilestoneType.HALFWAY_PAYOFF, day5.milestones.first().milestoneType)
        assertTrue(day5.accentColorHexes.contains(0xFF2563EB)) // Mortgage blue color label

        val day25 = azarCal.days.first { it.dayOfMonth == 25 }
        assertTrue(day25.hasMajorMilestone)
        assertEquals(LoanDueMilestoneType.CUSTOM_GOAL_TARGET, day25.milestones.first().milestoneType)

        // Upcoming milestones across ALL months must include Halfway (09/05), Goal (09/25), and Final Payoff (11/05)
        assertTrue(azarCal.allUpcomingMilestones.any { it.milestoneType == LoanDueMilestoneType.HALFWAY_PAYOFF && it.dateJalali == "1405/09/05" })
        assertTrue(azarCal.allUpcomingMilestones.any { it.milestoneType == LoanDueMilestoneType.CUSTOM_GOAL_TARGET && it.dateJalali == "1405/09/25" })
        assertTrue(azarCal.allUpcomingMilestones.any { it.milestoneType == LoanDueMilestoneType.FINAL_PAYOFF && it.dateJalali == "1405/11/05" })
        assertNotNull(azarCal.nextMilestoneJumpTarget)
        assertEquals("1405/09/05", azarCal.nextMilestoneJumpTarget?.dateJalali)
    }

    @Test
    fun buildMonthCalendar_respectsJalaliMonthLengthsAndLoanFiltering() {
        val cp = CounterpartyEntity(id = 2L, name = "بانک ملت", category = EntityCategory.BANK.name)
        val loanA = ObligationEntity(
            id = 20L,
            counterpartyId = 2L,
            title = "وام خودرو",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 12_000_000L,
            firstDueDateJalali = "1403/12/15",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_AUTO_LOAN
        )
        val loanB = ObligationEntity(
            id = 21L,
            counterpartyId = 2L,
            title = "کارت اعتباری",
            category = ObligationCategory.BNPL_PURCHASE.name,
            principalAmountToman = 6_000_000L,
            firstDueDateJalali = "1403/12/15",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_CREDIT_CARD
        )
        val insts = listOf(
            InstallmentEntity(201L, 20L, 1, "قسط خودرو", "1403/12/15", 12_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(202L, 21L, 1, "قسط کارت", "1403/12/15", 6_000_000L, status = InstallmentStatus.OVERDUE.name)
        )

        // 1403 is a Jalali leap year -> Esfand (month 12) has 30 days
        assertTrue(JalaliCalendarEngine.isJalaliLeapYear(1403))
        val fullCal = JalaliActiveLoansCalendarEngine.buildMonthCalendar(
            year = 1403,
            month = 12,
            obligations = listOf(loanA, loanB),
            installments = insts,
            counterparties = listOf(cp),
            todayJalali = "1403/12/20"
        )
        assertEquals(30, fullCal.monthLength)
        assertEquals(2, fullCal.activeLoansCount)
        val day15Full = fullCal.days.first { it.dayOfMonth == 15 }
        assertEquals(2, day15Full.payments.size)
        assertEquals(2, day15Full.accentColorHexes.size)
        assertTrue(day15Full.hasOverdue)

        // Filter specifically to loanA
        val filteredCal = JalaliActiveLoansCalendarEngine.buildMonthCalendar(
            year = 1403,
            month = 12,
            obligations = listOf(loanA, loanB),
            installments = insts,
            counterparties = listOf(cp),
            filterObligationId = 20L,
            todayJalali = "1403/12/10"
        )
        assertEquals(1, filteredCal.activeLoansCount)
        assertEquals(12_000_000L, filteredCal.monthUnpaidDueToman)
        val day15Filtered = filteredCal.days.first { it.dayOfMonth == 15 }
        assertEquals(1, day15Filtered.payments.size)
        assertFalse(day15Filtered.hasOverdue)
    }
}
