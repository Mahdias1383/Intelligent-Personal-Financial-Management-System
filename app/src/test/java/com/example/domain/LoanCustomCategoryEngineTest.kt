package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanCustomCategoryEngineTest {

    @Test
    fun builtInStarterCategories_includeMortgagePersonalLoanCreditCardWithDistinctColors() {
        val starters = LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES
        assertTrue(starters.size >= 6)
        assertNotNull(starters.firstOrNull { it.id == LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE && it.name == "وام مسکن" })
        assertNotNull(starters.firstOrNull { it.id == LoanCustomCategoryEngine.BUILT_IN_ID_PERSONAL_LOAN && it.name == "وام شخصی" })
        assertNotNull(starters.firstOrNull { it.id == LoanCustomCategoryEngine.BUILT_IN_ID_CREDIT_CARD && it.name == "کارت اعتباری" })

        val distinctColors = starters.map { it.colorHex }.toSet()
        assertEquals(starters.size, distinctColors.size)
        starters.forEach { cat ->
            assertEquals(0xFFL, (cat.colorHex ushr 24) and 0xFFL)
        }
    }

    @Test
    fun resolveEffectiveCategories_mergesBuiltInOverridesAndCustomCategories() {
        val customizedMortgage = LoanCategoryEntity(
            id = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE,
            name = "وام مسکن اول",
            colorHex = 0xFFE11D48,
            iconKey = LoanCategoryIconKey.MORTGAGE.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = true,
            sortOrder = 10
        )
        val userCustom = LoanCategoryEntity(
            id = 5L,
            name = "وام تحصیل ارشد",
            colorHex = 0xFF4F46E5,
            iconKey = LoanCategoryIconKey.EDUCATION.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = false,
            sortOrder = 70
        )

        val effective = LoanCustomCategoryEngine.resolveEffectiveCategories(
            listOf(customizedMortgage, userCustom)
        )

        assertEquals(LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES.size + 1, effective.size)
        val mortgage = effective.first { it.id == LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE }
        assertEquals("وام مسکن اول", mortgage.name)
        assertEquals(0xFFE11D48, mortgage.colorHex)
        assertTrue(effective.any { it.id == 5L && it.name == "وام تحصیل ارشد" && !it.isBuiltIn })
    }

    @Test
    fun validateCategoryDraft_rejectsBlankDuplicateAndOverlongNames() {
        val existing = LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES

        val blankRes = LoanCustomCategoryEngine.validateCategoryDraft(
            draftId = 0L,
            rawName = "   ",
            colorHex = 0xFF10B981,
            iconKey = LoanCategoryIconKey.CUSTOM,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN,
            existingCategories = existing
        )
        assertTrue(blankRes is LoanCategoryValidationResult.Invalid)

        val duplicateRes = LoanCustomCategoryEngine.validateCategoryDraft(
            draftId = 0L,
            rawName = "  وام   مسکن ",
            colorHex = 0xFF10B981,
            iconKey = LoanCategoryIconKey.MORTGAGE,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN,
            existingCategories = existing
        )
        assertTrue(duplicateRes is LoanCategoryValidationResult.Invalid)

        val longRes = LoanCustomCategoryEngine.validateCategoryDraft(
            draftId = 0L,
            rawName = "ا".repeat(40),
            colorHex = 0xFF10B981,
            iconKey = LoanCategoryIconKey.CUSTOM,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN,
            existingCategories = existing
        )
        assertTrue(longRes is LoanCategoryValidationResult.Invalid)

        // Updating the same built-in category with its own name is allowed
        val selfEditRes = LoanCustomCategoryEngine.validateCategoryDraft(
            draftId = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE,
            rawName = "وام مسکن",
            colorHex = 0x002563EB, // alpha=0 gets sanitized to opaque 0xFF2563EB
            iconKey = LoanCategoryIconKey.MORTGAGE,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN,
            existingCategories = existing
        )
        assertTrue(selfEditRes is LoanCategoryValidationResult.Valid)
        val valid = selfEditRes as LoanCategoryValidationResult.Valid
        assertEquals(0xFF2563EB, valid.sanitized.colorHex)
        assertTrue(valid.sanitized.isBuiltIn)
    }

    @Test
    fun resolveCategoryAndSummarizePortfolio_respectsExplicitCustomCategoryAndExcludesReceivables() {
        val customEducation = LoanCategoryEntity(
            id = 42L,
            name = "وام شهریه دانشگاه",
            colorHex = 0xFF4F46E5,
            iconKey = LoanCategoryIconKey.EDUCATION.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = false,
            sortOrder = 80
        )
        val categories = LoanCustomCategoryEngine.resolveEffectiveCategories(listOf(customEducation))

        val obCustom = ObligationEntity(
            id = 1L,
            counterpartyId = 10L,
            title = "اقساط دانشگاه",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 30_000_000L,
            firstDueDateJalali = "1405/09/01",
            customCategoryId = 42L
        )
        val obMortgageInferred = ObligationEntity(
            id = 2L,
            counterpartyId = 11L,
            title = "وام مسکن بانک ملی",
            category = ObligationCategory.INSTALLMENT_LOAN.name,
            principalAmountToman = 70_000_000L,
            firstDueDateJalali = "1405/09/05",
            customCategoryId = null
        )
        val obReceivable = ObligationEntity(
            id = 3L,
            counterpartyId = 12L,
            title = "طلب از همکار",
            category = ObligationCategory.PERSONAL_RECEIVABLE.name,
            principalAmountToman = 20_000_000L,
            firstDueDateJalali = "1405/09/10",
            customCategoryId = 42L
        )

        val installments = listOf(
            InstallmentEntity(
                id = 101L,
                obligationId = 1L,
                installmentNumber = 1,
                title = "قسط ۱",
                dueDateJalali = "1405/09/01",
                amountToman = 30_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            ),
            InstallmentEntity(
                id = 102L,
                obligationId = 2L,
                installmentNumber = 1,
                title = "قسط ۱ مسکن",
                dueDateJalali = "1405/09/05",
                amountToman = 70_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            ),
            InstallmentEntity(
                id = 103L,
                obligationId = 3L,
                installmentNumber = 1,
                title = "طلب",
                dueDateJalali = "1405/09/10",
                amountToman = 20_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )

        assertEquals(42L, LoanCustomCategoryEngine.resolveCategoryForObligation(obCustom, categories).id)
        assertEquals(
            LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE,
            LoanCustomCategoryEngine.resolveCategoryForObligation(obMortgageInferred, categories).id
        )

        val filteredCustom = LoanCustomCategoryEngine.filterObligationsByCategory(
            obligations = listOf(obCustom, obMortgageInferred),
            selectedCategoryId = 42L,
            effectiveCategories = categories
        )
        assertEquals(listOf(1L), filteredCustom.map { it.id })

        val summaries = LoanCustomCategoryEngine.summarizePortfolioByCategory(
            obligations = listOf(obCustom, obMortgageInferred, obReceivable),
            installments = installments,
            effectiveCategories = categories
        )
        val eduSummary = summaries.first { it.category.id == 42L }
        val mortgageSummary = summaries.first { it.category.id == LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE }

        assertEquals(1, eduSummary.obligationsCount)
        assertEquals(30_000_000L, eduSummary.remainingToman)
        assertEquals(30, eduSummary.sharePercent)

        assertEquals(1, mortgageSummary.obligationsCount)
        assertEquals(70_000_000L, mortgageSummary.remainingToman)
        assertEquals(70, mortgageSummary.sharePercent)
    }
}
