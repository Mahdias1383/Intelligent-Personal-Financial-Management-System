package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests verifying [ActiveLiabilityCategoryFilterEngine] classification,
 * active-liability filtering (Mortgage, Personal, Credit Card, Custom), receivable exclusion,
 * and deterministic sorting.
 */
class ActiveLiabilityCategoryFilterEngineTest {

    private val customEducationCategory = LoanCategoryEntity(
        id = 101L,
        name = "وام تحصیلی",
        colorHex = 0xFFEA580C,
        iconKey = LoanCategoryIconKey.EDUCATION.name,
        baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
        isBuiltIn = false,
        sortOrder = 70
    )

    private val categories: List<LoanCategoryEntity> =
        LoanCustomCategoryEngine.resolveEffectiveCategories(listOf(customEducationCategory))

    private fun buildSamplePortfolio(): Pair<List<ObligationEntity>, List<InstallmentEntity>> {
        val mortgage = ObligationEntity(
            id = 1L,
            counterpartyId = 10L,
            title = "وام مسکن بانک مسکن",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 100_000_000L,
            firstDueDateJalali = "1405/09/05",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE
        )
        val personal = ObligationEntity(
            id = 2L,
            counterpartyId = 11L,
            title = "وام شخصی بانک ملی",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 30_000_000L,
            firstDueDateJalali = "1405/08/25",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_PERSONAL_LOAN
        )
        val creditCard = ObligationEntity(
            id = 3L,
            counterpartyId = 12L,
            title = "کارت اعتباری دیجی‌پی",
            category = ObligationCategory.BNPL_PURCHASE.name,
            principalAmountToman = 15_000_000L,
            firstDueDateJalali = "1405/08/20",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_CREDIT_CARD
        )
        val settledPersonal = ObligationEntity(
            id = 4L,
            counterpartyId = 11L,
            title = "وام شخصی تسویه‌شده",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 10_000_000L,
            firstDueDateJalali = "1404/05/01",
            customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_PERSONAL_LOAN
        )
        val receivable = ObligationEntity(
            id = 5L,
            counterpartyId = 13L,
            title = "طلب شخصی از همکار",
            category = ObligationCategory.PERSONAL_RECEIVABLE.name,
            principalAmountToman = 12_000_000L,
            firstDueDateJalali = "1405/08/15"
        )
        val customEdu = ObligationEntity(
            id = 6L,
            counterpartyId = 14L,
            title = "وام شهریه دانشگاه",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 20_000_000L,
            firstDueDateJalali = "1405/09/10",
            customCategoryId = customEducationCategory.id
        )

        val installments = listOf(
            // Mortgage: 90M remaining, 10% paid, due 1405/09/05
            InstallmentEntity(101L, 1L, 1, "قسط ۱", "1405/08/05", 10_000_000L, paidAmountToman = 10_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(102L, 1L, 2, "قسط ۲", "1405/09/05", 90_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            // Personal: 10M remaining, 66% paid, due 1405/08/25
            InstallmentEntity(201L, 2L, 1, "قسط ۱", "1405/07/25", 20_000_000L, paidAmountToman = 20_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(202L, 2L, 2, "قسط ۲", "1405/08/25", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            // Credit Card: 12M remaining, 20% paid, due 1405/08/20 (earliest due!)
            InstallmentEntity(301L, 3L, 1, "قسط ۱", "1405/07/20", 3_000_000L, paidAmountToman = 3_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(302L, 3L, 2, "قسط ۲", "1405/08/20", 12_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            // Settled Personal: 0 remaining
            InstallmentEntity(401L, 4L, 1, "قسط ۱", "1404/05/01", 10_000_000L, paidAmountToman = 10_000_000L, status = InstallmentStatus.PAID.name),
            // Receivable: must be excluded completely
            InstallmentEntity(501L, 5L, 1, "قسط ۱", "1405/08/15", 12_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
            // Custom Education: 15M remaining, 25% paid, due 1405/09/10
            InstallmentEntity(601L, 6L, 1, "قسط ۱", "1405/08/10", 5_000_000L, paidAmountToman = 5_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(602L, 6L, 2, "قسط ۲", "1405/09/10", 15_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name)
        )

        return listOf(mortgage, personal, creditCard, settledPersonal, receivable, customEdu) to installments
    }

    @Test
    fun `active liabilities filter excludes receivables and settled loans and counts buckets accurately`() {
        val (obs, insts) = buildSamplePortfolio()

        val result = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.All,
            sortMode = ActiveLiabilitySortMode.NEXT_DUE_DATE,
            activeOnly = true
        )

        // 4 active liabilities: Mortgage (1), Personal (2), Credit Card (3), Custom Edu (6 -> Personal bucket)
        // Excluded: Settled Personal (4), Receivable (5)
        assertEquals(4, result.totalCountAll)
        assertEquals(1, result.mortgageCount)
        assertEquals(2, result.personalCount) // Personal + Custom Education loan
        assertEquals(1, result.creditCardCount)
        assertEquals(127_000_000L, result.filteredTotalRemainingToman)
        assertTrue(result.filteredEntries.none { it.obligation.id == 4L || it.obligation.id == 5L })
    }

    @Test
    fun `filtering by Mortgage, Personal, CreditCard, and CustomCategory returns exact matching loans`() {
        val (obs, insts) = buildSamplePortfolio()

        val mortgageOnly = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.Mortgage,
            activeOnly = true
        )
        assertEquals(listOf(1L), mortgageOnly.filteredEntries.map { it.obligation.id })
        assertEquals(90_000_000L, mortgageOnly.filteredTotalRemainingToman)

        val creditCardOnly = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.CreditCard,
            activeOnly = true
        )
        assertEquals(listOf(3L), creditCardOnly.filteredEntries.map { it.obligation.id })
        assertEquals(12_000_000L, creditCardOnly.filteredTotalRemainingToman)

        val personalOnly = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.Personal,
            activeOnly = true
        )
        assertEquals(listOf(2L, 6L), personalOnly.filteredEntries.map { it.obligation.id })

        val customEduOnly = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.CustomCategory(customEducationCategory.id),
            activeOnly = true
        )
        assertEquals(listOf(6L), customEduOnly.filteredEntries.map { it.obligation.id })
    }

    @Test
    fun `sorting by NEXT_DUE_DATE, HIGHEST_REMAINING, and HIGHEST_PROGRESS orders liabilities deterministically`() {
        val (obs, insts) = buildSamplePortfolio()

        val byDueDate = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.All,
            sortMode = ActiveLiabilitySortMode.NEXT_DUE_DATE,
            activeOnly = true
        )
        // Due dates: 3 (1405/08/20) -> 2 (1405/08/25) -> 1 (1405/09/05) -> 6 (1405/09/10)
        assertEquals(listOf(3L, 2L, 1L, 6L), byDueDate.filteredEntries.map { it.obligation.id })

        val byRemaining = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.All,
            sortMode = ActiveLiabilitySortMode.HIGHEST_REMAINING,
            activeOnly = true
        )
        // Remaining: 1 (90M) -> 6 (15M) -> 3 (12M) -> 2 (10M)
        assertEquals(listOf(1L, 6L, 3L, 2L), byRemaining.filteredEntries.map { it.obligation.id })

        val byProgress = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.All,
            sortMode = ActiveLiabilitySortMode.HIGHEST_PROGRESS,
            activeOnly = true
        )
        // Progress: 2 (66.7%) -> 6 (25%) -> 3 (20%) -> 1 (10%)
        assertEquals(listOf(2L, 6L, 3L, 1L), byProgress.filteredEntries.map { it.obligation.id })
    }

    @Test
    fun `activeOnly false includes settled liabilities while still excluding receivables`() {
        val (obs, insts) = buildSamplePortfolio()

        val includeSettled = ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = obs,
            installments = insts,
            effectiveCategories = categories,
            selection = ActiveLiabilityFilterSelection.All,
            activeOnly = false
        )

        assertEquals(5, includeSettled.totalCountAll)
        assertTrue(includeSettled.filteredEntries.any { it.obligation.id == 4L })
        assertTrue(includeSettled.filteredEntries.none { it.obligation.id == 5L })
    }
}
