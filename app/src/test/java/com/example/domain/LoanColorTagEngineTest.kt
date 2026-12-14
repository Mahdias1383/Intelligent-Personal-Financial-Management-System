package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanOwnershipScope
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanColorTagEngineTest {

    @Test
    fun resolveTag_defaultsToPersonalAndAppliesExplicitCustomColorAndLabel() {
        val defaultLoan = ObligationEntity(
            id = 1L,
            counterpartyId = 1L,
            title = "وام مسکن",
            principalAmountToman = 100_000_000L,
            firstDueDateJalali = "1405/09/01"
        )
        val resolvedDefault = LoanColorTagEngine.resolveTag(defaultLoan)
        assertEquals(LoanOwnershipScope.PERSONAL, resolvedDefault.scope)
        assertEquals(LoanOwnershipScope.PERSONAL.labelFa, resolvedDefault.labelFa)
        assertEquals(LoanOwnershipScope.PERSONAL.defaultColorHex, resolvedDefault.colorHex)
        assertFalse(resolvedDefault.isExplicitCustomLabel)
        assertFalse(resolvedDefault.isExplicitCustomColor)

        val businessLoan = defaultLoan.copy(
            id = 2L,
            ownershipScope = LoanOwnershipScope.BUSINESS.name,
            customTagLabel = "  شراکت   فروشگاه  ",
            customTagColorHex = 0x002563EBL // Alpha stripped -> must be sanitized opaque
        )
        val resolvedBusiness = LoanColorTagEngine.resolveTag(businessLoan)
        assertEquals(LoanOwnershipScope.BUSINESS, resolvedBusiness.scope)
        assertEquals("شراکت فروشگاه", resolvedBusiness.labelFa)
        assertEquals(0xFF2563EB, resolvedBusiness.colorHex)
        assertTrue(resolvedBusiness.isExplicitCustomLabel)
        assertTrue(resolvedBusiness.isExplicitCustomColor)
    }

    @Test
    fun matchesFilter_supportsScopeAndNormalizedCustomLabels() {
        val personalOb = ObligationEntity(
            id = 1L,
            counterpartyId = 1L,
            title = "وام شخصی",
            principalAmountToman = 10_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.PERSONAL.name
        )
        val sharedOb = ObligationEntity(
            id = 2L,
            counterpartyId = 1L,
            title = "قرض خانوادگی",
            principalAmountToman = 20_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.SHARED.name,
            customTagLabel = "شراکت مغازه",
            customTagColorHex = 0xFF8B5CF6
        )

        assertTrue(LoanColorTagEngine.matchesFilter(personalOb, LoanColorTagFilter.All))
        assertTrue(LoanColorTagEngine.matchesFilter(personalOb, LoanColorTagFilter.ByScope(LoanOwnershipScope.PERSONAL)))
        assertFalse(LoanColorTagEngine.matchesFilter(personalOb, LoanColorTagFilter.ByScope(LoanOwnershipScope.BUSINESS)))

        // Arabic kaf/yeh normalization matches Persian label cleanly
        val customFilter = LoanColorTagFilter.ByCustomLabel(
            normalizedLabel = LoanColorTagEngine.normalizeTagLabel("شراكت مغازه"),
            displayLabel = "شراکت مغازه"
        )
        assertTrue(LoanColorTagEngine.matchesFilter(sharedOb, customFilter))
        assertFalse(LoanColorTagEngine.matchesFilter(personalOb, customFilter))
    }

    @Test
    fun analyzePortfolioBreakdown_separatesPersonalBusinessSharedAndExcludesReceivablesAndPaidLoans() {
        val personalLoan = ObligationEntity(
            id = 1L,
            counterpartyId = 1L,
            title = "وام شخصی",
            principalAmountToman = 10_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.PERSONAL.name
        )
        val businessLoan = ObligationEntity(
            id = 2L,
            counterpartyId = 1L,
            title = "تسهیلات دفتر کار",
            principalAmountToman = 30_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.BUSINESS.name,
            customTagLabel = "دفتر مرکزی",
            customTagColorHex = 0xFF2563EB
        )
        val sharedLoan = ObligationEntity(
            id = 3L,
            counterpartyId = 1L,
            title = "وام مشترک خانواده",
            principalAmountToman = 15_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.SHARED.name,
            customTagLabel = "خانوادگی",
            customTagColorHex = 0xFFDB2777
        )
        val paidOffLoan = ObligationEntity(
            id = 4L,
            counterpartyId = 1L,
            title = "وام تسویه‌شده",
            principalAmountToman = 5_000_000L,
            firstDueDateJalali = "1405/01/01",
            ownershipScope = LoanOwnershipScope.BUSINESS.name
        )
        val receivable = ObligationEntity(
            id = 5L,
            counterpartyId = 1L,
            title = "طلب از مشتری",
            category = ObligationCategory.PERSONAL_RECEIVABLE.name,
            principalAmountToman = 8_000_000L,
            firstDueDateJalali = "1405/09/01",
            ownershipScope = LoanOwnershipScope.BUSINESS.name
        )

        val installments = listOf(
            InstallmentEntity(id = 1L, obligationId = 1L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/09/01", amountToman = 10_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 2L, obligationId = 2L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/09/01", amountToman = 30_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 3L, obligationId = 3L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/09/01", amountToman = 15_000_000L, status = InstallmentStatus.PENDING.name),
            InstallmentEntity(id = 4L, obligationId = 4L, installmentNumber = 1, title = "قسط ۱", dueDateJalali = "1405/01/01", amountToman = 5_000_000L, paidAmountToman = 5_000_000L, status = InstallmentStatus.PAID.name),
            InstallmentEntity(id = 5L, obligationId = 5L, installmentNumber = 1, title = "طلب ۱", dueDateJalali = "1405/09/01", amountToman = 8_000_000L, status = InstallmentStatus.PENDING.name)
        )

        val breakdown = LoanColorTagEngine.analyzePortfolioBreakdown(
            obligations = listOf(personalLoan, businessLoan, sharedLoan, paidOffLoan, receivable),
            installments = installments,
            activeOnly = true
        )

        assertEquals(3, breakdown.totalActiveLoansCount)
        assertEquals(1, breakdown.personalCount)
        assertEquals(10_000_000L, breakdown.personalRemainingToman)
        assertEquals(1, breakdown.businessCount)
        assertEquals(30_000_000L, breakdown.businessRemainingToman)
        assertEquals(1, breakdown.sharedCount)
        assertEquals(15_000_000L, breakdown.sharedRemainingToman)
        assertEquals(2, breakdown.distinctCustomLabels.size)
        assertEquals("دفتر مرکزی", breakdown.distinctCustomLabels.first().displayLabel)
    }

    @Test
    fun sanitizeTagLabel_enforcesMaxLengthAndCollapsesWhitespace() {
        val raw = "   برچسب    بسیار طولانی برای تست محدودیت حداکثر کاراکتر مجاز در سیستم   "
        val clean = LoanColorTagEngine.sanitizeTagLabel(raw)
        assertTrue(clean.length <= LoanColorTagEngine.MAX_TAG_LABEL_LENGTH)
        assertFalse(clean.contains("  "))
    }
}
