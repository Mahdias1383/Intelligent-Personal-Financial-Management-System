package com.example.domain

import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroBasedBudgetingEngineTest {

    private val loanObligation = ObligationEntity(
        id = 10L,
        counterpartyId = 1L,
        title = "وام مسکن",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 180_000_000L,
        installmentCount = 12,
        firstDueDateJalali = "1405/08/10"
    )

    private val receivableObligation = ObligationEntity(
        id = 20L,
        counterpartyId = 2L,
        title = "طلب شخصی",
        category = ObligationCategory.PERSONAL_RECEIVABLE.name,
        principalAmountToman = 40_000_000L,
        installmentCount = 1,
        firstDueDateJalali = "1405/08/15"
    )

    private val sampleBills = listOf(
        RecurringBillEntity(
            id = 1L,
            title = "اجاره خانه",
            category = RecurringBillCategory.RENT_HOUSING.name,
            amountToman = 12_000_000L,
            billingCycle = RecurringBillingCycle.MONTHLY.name,
            isActive = true
        ),
        RecurringBillEntity(
            id = 2L,
            title = "اینترنت و قبوض",
            category = RecurringBillCategory.OTHER_BILL.name,
            amountToman = 1_500_000L,
            billingCycle = RecurringBillingCycle.MONTHLY.name,
            isActive = true
        ),
        RecurringBillEntity(
            id = 3L,
            title = "اشتراک غیرفعال",
            category = RecurringBillCategory.SUBSCRIPTION.name,
            amountToman = 5_000_000L,
            billingCycle = RecurringBillingCycle.MONTHLY.name,
            isActive = false
        )
    )

    @Test
    fun calculatePlan_guaranteesZeroUnassignedInvariantEvenWithNonRoundIncome() {
        val nonRoundIncome = 33_333_333L
        val installments = listOf(
            InstallmentEntity(
                id = 1L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱",
                dueDateJalali = "1405/08/10",
                amountToman = 8_500_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )

        ZeroBasedBudgetPreset.entries.forEach { preset ->
            val plan = ZeroBasedBudgetingEngine.calculatePlan(
                monthlyIncomeToman = nonRoundIncome,
                obligations = listOf(loanObligation),
                installments = installments,
                recurringBills = sampleBills,
                preset = preset,
                todayJalali = "1405/08/05"
            )

            assertEquals("Unassigned must be 0 for $preset", 0L, plan.unassignedToman)
            assertEquals("Total allocated must equal exact income for $preset", nonRoundIncome, plan.totalAllocatedToman)
            assertTrue("Plan must be marked fully zero-based for $preset", plan.isFullyBalancedZeroBased)
            assertEquals(
                nonRoundIncome,
                plan.needsBucket.allocatedToman + plan.wantsBucket.allocatedToman + plan.debtBucket.allocatedToman
            )
            assertEquals(
                100,
                plan.needsBucket.targetPercent + plan.wantsBucket.targetPercent + plan.debtBucket.targetPercent
            )
            // Every bucket's sub-items must also reconcile exactly to the bucket total
            assertEquals(plan.needsBucket.allocatedToman, plan.needsBucket.lineItems.sumOf { it.allocatedToman })
            assertEquals(plan.wantsBucket.allocatedToman, plan.wantsBucket.lineItems.sumOf { it.allocatedToman })
            assertEquals(plan.debtBucket.allocatedToman, plan.debtBucket.lineItems.sumOf { it.allocatedToman })
        }
    }

    @Test
    fun autoSmartPreset_adaptsToHighVsLowMandatoryDebtAndExcludesReceivables() {
        val income = 40_000_000L
        // High mandatory debt: 18M (45% of 40M income) + receivable 40M (must be excluded!)
        val highDebtInstallments = listOf(
            InstallmentEntity(
                id = 1L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط سنگین",
                dueDateJalali = "1405/08/12",
                amountToman = 18_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            ),
            InstallmentEntity(
                id = 2L,
                obligationId = 20L,
                installmentNumber = 1,
                title = "طلب (باید حذف شود)",
                dueDateJalali = "1405/08/15",
                amountToman = 40_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )

        val highDebtPlan = ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = income,
            obligations = listOf(loanObligation, receivableObligation),
            installments = highDebtInstallments,
            recurringBills = sampleBills,
            preset = ZeroBasedBudgetPreset.AUTO_SMART,
            todayJalali = "1405/08/05"
        )

        // Mandatory debt must reflect only the 18M loan (not the 40M receivable)
        assertEquals(18_000_000L, highDebtPlan.mandatoryMonthlyDebtDueToman)
        assertEquals(13_500_000L, highDebtPlan.recurringBillsMonthlyToman) // excludes inactive 5M bill
        // Smart preset should boost debt allocation to cover >= 45% mandatory debt
        assertTrue(highDebtPlan.debtBucket.targetPercent >= 45)
        assertEquals(0L, highDebtPlan.debtBucket.shortfallToman)
        assertEquals(0L, highDebtPlan.unassignedToman)

        // Low mandatory debt: 4M (10% of 40M income)
        val lowDebtInstallments = listOf(
            InstallmentEntity(
                id = 3L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط سبک",
                dueDateJalali = "1405/08/12",
                amountToman = 4_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )
        val lowDebtPlan = ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = income,
            obligations = listOf(loanObligation),
            installments = lowDebtInstallments,
            recurringBills = sampleBills,
            preset = ZeroBasedBudgetPreset.AUTO_SMART,
            todayJalali = "1405/08/05"
        )

        assertTrue(lowDebtPlan.debtBucket.targetPercent < highDebtPlan.debtBucket.targetPercent)
        assertTrue(lowDebtPlan.wantsBucket.targetPercent > highDebtPlan.wantsBucket.targetPercent)
        assertTrue(lowDebtPlan.extraDebtPayoffSurplusToman > 0L)
    }

    @Test
    fun classicPreset_detectsMandatoryDebtShortfallWhenDebtExceedsTwentyPercent() {
        val income = 50_000_000L
        val installments = listOf(
            InstallmentEntity(
                id = 1L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱",
                dueDateJalali = "1405/08/20",
                amountToman = 16_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )

        val plan = ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = income,
            obligations = listOf(loanObligation),
            installments = installments,
            recurringBills = emptyList(),
            preset = ZeroBasedBudgetPreset.CLASSIC_50_30_20,
            todayJalali = "1405/08/05"
        )

        // 20% of 50M = 10M allocated to debt, while mandatory debt is 16M => 6M shortfall
        assertEquals(10_000_000L, plan.debtBucket.allocatedToman)
        assertEquals(6_000_000L, plan.debtBucket.shortfallToman)
        assertEquals(0L, plan.extraDebtPayoffSurplusToman)
        assertTrue(plan.mandatoryDebtCoveragePercent < 100)
        assertEquals(0L, plan.unassignedToman)
    }

    @Test
    fun rebalancePercentages_alwaysMaintainsExactHundredPercentTotal() {
        val cases = listOf(
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.NEEDS, 65, 50, 30, 20),
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.NEEDS, 10, 50, 30, 20),
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.WANTS, 0, 50, 30, 20),
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.WANTS, 90, 50, 30, 20),
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.DEBT_REPAYMENT, 55, 50, 30, 20),
            ZeroBasedBudgetingEngine.rebalancePercentages(ZeroBasedBucketType.DEBT_REPAYMENT, 2, 50, 30, 20)
        )

        cases.forEach { (needs, wants, debt) ->
            assertEquals("Sum must always equal 100%", 100, needs + wants + debt)
            assertTrue("Needs must respect floor >= 25%", needs >= 25)
            assertTrue("Wants must be >= 0%", wants >= 0)
            assertTrue("Debt must respect floor >= 5%", debt >= 5)
        }
    }

    @Test
    fun buildRoomBudgetCategoryEntities_preservesExistingIdsAndActualSpent() {
        val plan = ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = 40_000_000L,
            obligations = listOf(loanObligation),
            installments = emptyList(),
            recurringBills = sampleBills,
            preset = ZeroBasedBudgetPreset.CLASSIC_50_30_20,
            todayJalali = "1405/08/05"
        )

        val existing = listOf(
            BudgetCategoryEntity(
                id = 77L,
                name = "خوراک و مایحتاج روزمره",
                iconKey = BudgetCategoryIconKey.FOOD.name,
                colorHex = BudgetCategoryIconKey.FOOD.colorHex,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 3_000_000L,
                actualSpentToman = 1_850_000L,
                notes = "دسته قبلی",
                createdAtJalali = "1405/08/01"
            )
        )

        val entities = ZeroBasedBudgetingEngine.buildRoomBudgetCategoryEntities(
            plan = plan,
            existingMonthCategories = existing,
            todayJalali = "1405/08/05"
        )

        val foodEntity = entities.firstOrNull { it.name == "خوراک و مایحتاج روزمره" }
        assertTrue(foodEntity != null)
        assertEquals(77L, foodEntity!!.id)
        assertEquals(1_850_000L, foodEntity.actualSpentToman)
        assertEquals("1405/08/01", foodEntity.createdAtJalali)
        assertTrue(foodEntity.monthlyLimitToman > 0L)

        // New categories should have id = 0L and actualSpent = 0L
        val otherEntities = entities.filter { it.id != 77L }
        assertTrue(otherEntities.isNotEmpty())
        assertTrue(otherEntities.all { it.id == 0L && it.actualSpentToman == 0L })
    }

    @Test
    fun zeroIncome_returnsEmptyBalancedSafeStateWithoutCrash() {
        val plan = ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = 0L,
            obligations = listOf(loanObligation),
            installments = emptyList(),
            recurringBills = sampleBills,
            todayJalali = "1405/08/05"
        )

        assertEquals(0L, plan.monthlyIncomeToman)
        assertEquals(0L, plan.totalAllocatedToman)
        assertEquals(0L, plan.unassignedToman)
        assertFalse(plan.isFullyBalancedZeroBased)
    }
}
