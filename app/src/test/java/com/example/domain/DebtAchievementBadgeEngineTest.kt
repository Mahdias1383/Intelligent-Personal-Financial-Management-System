package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtAchievementBadgeEngineTest {

    private fun debtObligation(id: Long, title: String = "وام $id") = ObligationEntity(
        id = id,
        counterpartyId = 1L,
        title = title,
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 100_000_000L,
        installmentCount = 4,
        firstDueDateJalali = "1405/08/01"
    )

    private fun receivableObligation(id: Long) = ObligationEntity(
        id = id,
        counterpartyId = 2L,
        title = "طلب شخصی",
        category = ObligationCategory.PERSONAL_RECEIVABLE.name,
        principalAmountToman = 100_000_000L,
        installmentCount = 1,
        firstDueDateJalali = "1405/08/01"
    )

    private fun installment(
        id: Long,
        obId: Long,
        amount: Long,
        paid: Long,
        status: InstallmentStatus,
        dueDate: String = "1405/09/01"
    ) = InstallmentEntity(
        id = id,
        obligationId = obId,
        installmentNumber = id.toInt(),
        title = "قسط $id",
        dueDateJalali = dueDate,
        amountToman = amount,
        paidAmountToman = paid,
        status = status.name
    )

    @Test
    fun zeroPaidDebt_unlocksNoBadgesAndTargetsOnePercentFirst() {
        val report = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(debtObligation(1L), receivableObligation(2L)),
            installments = listOf(
                installment(1L, 1L, 100_000_000L, 0L, InstallmentStatus.PENDING),
                // Fully paid receivable MUST be ignored!
                installment(2L, 2L, 100_000_000L, 100_000_000L, InstallmentStatus.PAID)
            ),
            todayJalali = "1405/08/10"
        )

        assertTrue(report.hasActiveDebtPortfolio)
        assertEquals(100_000_000L, report.totalDebtPayableToman)
        assertEquals(0L, report.totalDebtPaidToman)
        assertEquals(0, report.paidPercentageInt)
        assertEquals(0, report.unlockedCount)
        assertEquals(0, report.earnedXp)
        assertEquals("debt_pct_01", report.nextPercentageMilestone?.definition?.id)
        assertEquals(1_000_000L, report.nextPercentageMilestone?.remainingToUnlockToman)
    }

    @Test
    fun progressivePercentageMilestones_unlockAccuratelyAt25And50And100Percent() {
        val ob = debtObligation(1L)

        // 26% paid -> unlocks 1%, 10%, 25% (and zero-overdue shield if no overdue)
        val report26 = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(ob),
            installments = listOf(
                installment(1L, 1L, 26_000_000L, 26_000_000L, InstallmentStatus.PAID),
                installment(2L, 1L, 74_000_000L, 0L, InstallmentStatus.PENDING)
            ),
            todayJalali = "1405/08/10"
        )
        val unlockedPct26 = report26.percentageMilestones.filter { it.isUnlocked }.map { it.definition.targetPercent }
        assertEquals(listOf(1, 10, 25), unlockedPct26)
        assertEquals(40, report26.nextPercentageMilestone?.definition?.targetPercent)
        assertEquals(14_000_000L, report26.nextPercentageMilestone?.remainingToUnlockToman)

        // 50% paid -> unlocks 1%, 10%, 25%, 40%, 50%
        val report50 = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(ob),
            installments = listOf(
                installment(1L, 1L, 50_000_000L, 50_000_000L, InstallmentStatus.PAID),
                installment(2L, 1L, 50_000_000L, 0L, InstallmentStatus.PENDING)
            ),
            todayJalali = "1405/08/10"
        )
        val unlockedPct50 = report50.percentageMilestones.filter { it.isUnlocked }.map { it.definition.targetPercent }
        assertEquals(listOf(1, 10, 25, 40, 50), unlockedPct50)
        assertEquals(75, report50.nextPercentageMilestone?.definition?.targetPercent)
        assertEquals(25_000_000L, report50.nextPercentageMilestone?.remainingToUnlockToman)

        // 100% paid -> unlocks all 8 percentage milestones + first loan cleared + zero overdue
        val report100 = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(ob),
            installments = listOf(
                installment(1L, 1L, 50_000_000L, 50_000_000L, InstallmentStatus.PAID),
                installment(2L, 1L, 50_000_000L, 50_000_000L, InstallmentStatus.PAID)
            ),
            todayJalali = "1405/08/10"
        )
        assertEquals(100, report100.paidPercentageInt)
        assertEquals(8, report100.percentageMilestones.count { it.isUnlocked })
        assertNull(report100.nextPercentageMilestone)
        assertTrue(report100.badges.first { it.definition.id == "mastery_first_loan_cleared" }.isUnlocked)
        assertTrue(report100.badges.first { it.definition.id == "mastery_zero_overdue" }.isUnlocked)
        assertTrue(report100.currentRank.level >= 6)
    }

    @Test
    fun masteryBadges_respectOverdueBlockAndFiveInstallmentsAndThreeLoans() {
        val obs = listOf(debtObligation(1L), debtObligation(2L), debtObligation(3L), debtObligation(4L))
        val installments = listOf(
            installment(1L, 1L, 5_000_000L, 5_000_000L, InstallmentStatus.PAID),
            installment(2L, 1L, 5_000_000L, 5_000_000L, InstallmentStatus.PAID),
            installment(3L, 2L, 5_000_000L, 5_000_000L, InstallmentStatus.PAID),
            installment(4L, 2L, 5_000_000L, 5_000_000L, InstallmentStatus.PAID),
            installment(5L, 3L, 5_000_000L, 5_000_000L, InstallmentStatus.PAID),
            // Loan 4 has an overdue installment
            installment(6L, 4L, 5_000_000L, 0L, InstallmentStatus.OVERDUE, dueDate = "1405/07/01")
        )

        val report = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = obs,
            installments = installments,
            todayJalali = "1405/08/10"
        )

        assertEquals(3, report.fullyClearedLoansCount)
        assertEquals(5, report.paidInstallmentsCount)
        assertEquals(1, report.overdueDebtInstallmentsCount)
        assertTrue(report.badges.first { it.definition.id == "mastery_first_loan_cleared" }.isUnlocked)
        assertTrue(report.badges.first { it.definition.id == "mastery_three_loans_cleared" }.isUnlocked)
        assertTrue(report.badges.first { it.definition.id == "mastery_five_installments" }.isUnlocked)
        // Because loan 4 is overdue, zero-overdue shield MUST remain locked
        assertFalse(report.badges.first { it.definition.id == "mastery_zero_overdue" }.isUnlocked)
    }

    @Test
    fun detectNewlyUnlockedBadges_prioritizesHighestPercentageMilestoneAndRespectsAcknowledgedIds() {
        val ob = debtObligation(1L)
        val report = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(ob),
            installments = listOf(
                installment(1L, 1L, 55_000_000L, 55_000_000L, InstallmentStatus.PAID),
                installment(2L, 1L, 45_000_000L, 0L, InstallmentStatus.PENDING)
            ),
            todayJalali = "1405/08/10"
        )

        val acknowledged = setOf("debt_pct_01", "debt_pct_10", "debt_pct_25", "mastery_zero_overdue")
        val newlyUnlocked = DebtAchievementBadgeEngine.detectNewlyUnlockedBadges(report, acknowledged)

        assertEquals(listOf("debt_pct_50", "debt_pct_40"), newlyUnlocked.map { it.definition.id })
    }

    @Test
    fun filterBadges_partitionsCorrectlyAcrossAllFilterModes() {
        val report = DebtAchievementBadgeEngine.evaluateProgress(
            obligations = listOf(debtObligation(1L)),
            installments = listOf(
                installment(1L, 1L, 15_000_000L, 15_000_000L, InstallmentStatus.PAID),
                installment(2L, 1L, 85_000_000L, 0L, InstallmentStatus.PENDING)
            ),
            unlockedDatesByBadgeId = mapOf("debt_pct_10" to "1405/08/09"),
            todayJalali = "1405/08/10"
        )

        assertEquals(report.totalCount, DebtAchievementBadgeEngine.filterBadges(report, AchievementBadgeFilter.ALL).size)
        assertEquals(8, DebtAchievementBadgeEngine.filterBadges(report, AchievementBadgeFilter.PERCENTAGE).size)
        assertEquals(4, DebtAchievementBadgeEngine.filterBadges(report, AchievementBadgeFilter.MASTERY).size)
        val unlocked = DebtAchievementBadgeEngine.filterBadges(report, AchievementBadgeFilter.UNLOCKED)
        val locked = DebtAchievementBadgeEngine.filterBadges(report, AchievementBadgeFilter.LOCKED)
        assertEquals(report.totalCount, unlocked.size + locked.size)
        val pct10 = unlocked.firstOrNull { it.definition.id == "debt_pct_10" }
        assertNotNull(pct10)
        assertEquals("1405/08/09", pct10?.unlockedDateJalali)
    }
}
