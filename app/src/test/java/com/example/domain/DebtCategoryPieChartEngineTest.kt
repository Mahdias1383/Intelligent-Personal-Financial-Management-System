package com.example.domain

import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtCategoryPieChartEngineTest {

    private val bankCounterparty = CounterpartyEntity(
        id = 1L,
        name = "بانک ملی",
        category = EntityCategory.BANK.name
    )

    private val bnplCounterparty = CounterpartyEntity(
        id = 2L,
        name = "اسنپ‌پی",
        category = EntityCategory.BNPL_PLATFORM.name
    )

    private val personCounterparty = CounterpartyEntity(
        id = 3L,
        name = "رضا کریمی",
        category = EntityCategory.PERSON.name
    )

    private val customCategories = LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES + LoanCategoryEntity(
        id = 101L,
        name = "وام تحصیلی",
        colorHex = 0xFF4F46E5,
        iconKey = LoanCategoryIconKey.EDUCATION.name,
        baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
        isBuiltIn = false,
        sortOrder = 70
    )

    private val mortgageOb = ObligationEntity(
        id = 10L,
        counterpartyId = 1L,
        title = "وام مسکن اول",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 60_000_000L,
        installmentCount = 6,
        firstDueDateJalali = "1405/07/01",
        customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE
    )

    private val bnplOb = ObligationEntity(
        id = 20L,
        counterpartyId = 2L,
        title = "خرید لپ‌تاپ قسطی",
        category = ObligationCategory.BNPL_PURCHASE.name,
        principalAmountToman = 20_000_000L,
        installmentCount = 4,
        firstDueDateJalali = "1405/08/01",
        customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_BNPL
    )

    private val educationOb = ObligationEntity(
        id = 30L,
        counterpartyId = 1L,
        title = "تسهیلات دانشگاه",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 20_000_000L,
        installmentCount = 4,
        firstDueDateJalali = "1405/08/05",
        customCategoryId = 101L
    )

    private val receivableOb = ObligationEntity(
        id = 40L,
        counterpartyId = 3L,
        title = "طلب از دوست",
        category = ObligationCategory.PERSONAL_RECEIVABLE.name,
        principalAmountToman = 50_000_000L,
        installmentCount = 1,
        firstDueDateJalali = "1405/08/20"
    )

    private val sampleInstallments = listOf(
        // Mortgage: 10M paid, 50M remaining (20M overdue + 15M current month + 15M next month)
        InstallmentEntity(1L, 10L, 1, "قسط ۱", "1405/06/15", 10_000_000L, paidAmountToman = 10_000_000L, status = InstallmentStatus.PAID.name),
        InstallmentEntity(2L, 10L, 2, "قسط ۲", "1405/07/15", 20_000_000L, paidAmountToman = 0L, status = InstallmentStatus.OVERDUE.name),
        InstallmentEntity(3L, 10L, 3, "قسط ۳", "1405/08/15", 15_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        InstallmentEntity(4L, 10L, 4, "قسط ۴", "1405/09/15", 15_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        // BNPL: 20M remaining (10M current month + 10M next month)
        InstallmentEntity(5L, 20L, 1, "قسط ۱", "1405/08/10", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        InstallmentEntity(6L, 20L, 2, "قسط ۲", "1405/09/10", 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        // Education custom category: 30M remaining (5M current month + 25M next month)
        InstallmentEntity(7L, 30L, 1, "قسط ۱", "1405/08/20", 5_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        InstallmentEntity(8L, 30L, 2, "قسط ۲", "1405/09/20", 25_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name),
        // Receivable (MUST be excluded from debt distribution!)
        InstallmentEntity(9L, 40L, 1, "طلب ۱", "1405/08/20", 50_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING.name)
    )

    @Test
    fun buildReport_groupsByCustomLoanCategoriesAndExcludesReceivables() {
        val report = DebtCategoryPieChartEngine.buildReport(
            obligations = listOf(mortgageOb, bnplOb, educationOb, receivableOb),
            installments = sampleInstallments,
            counterparties = listOf(bankCounterparty, bnplCounterparty, personCounterparty),
            loanCategories = customCategories,
            metricMode = DebtPieMetricMode.REMAINING_DEBT,
            groupingMode = DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY,
            todayJalali = "1405/08/08"
        )

        // Total remaining debt = 50M + 20M + 30M = 100M (receivable 50M excluded)
        assertEquals(100_000_000L, report.totalVisibleAmountToman)
        assertEquals(3, report.activeSlices.size)
        assertEquals("وام مسکن", report.dominantSlice?.labelFa)
        assertEquals(50.0, report.dominantSlice?.sharePercent ?: 0.0, 0.1)
        assertEquals(1, report.dominantSlice?.overdueInstallmentsCount)
        assertEquals(20_000_000L, report.dominantSlice?.overdueAmountToman)

        // Sweep angles sum cleanly to 360 degrees
        val totalSweep = report.activeSlices.sumOf { it.sweepAngleDeg.toDouble() }
        assertEquals(360.0, totalSweep, 0.1)
    }

    @Test
    fun buildReport_supportsInteractiveLegendHidingAndRecalculatesShares() {
        val report = DebtCategoryPieChartEngine.buildReport(
            obligations = listOf(mortgageOb, bnplOb, educationOb),
            installments = sampleInstallments,
            counterparties = listOf(bankCounterparty, bnplCounterparty),
            loanCategories = customCategories,
            metricMode = DebtPieMetricMode.REMAINING_DEBT,
            groupingMode = DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY,
            hiddenCategoryKeys = setOf("loan_cat_${LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE}"),
            todayJalali = "1405/08/08"
        )

        // Remaining visible = 30M (Education) + 20M (BNPL) = 50M
        assertEquals(50_000_000L, report.totalVisibleAmountToman)
        assertEquals(100_000_000L, report.totalAllCategoriesAmountToman)
        assertEquals(2, report.activeSlices.size)
        assertEquals(3, report.allLegendSlices.size)
        assertEquals("وام تحصیلی", report.activeSlices[0].labelFa)
        assertEquals(60.0, report.activeSlices[0].sharePercent, 0.1)
        assertEquals(40.0, report.activeSlices[1].sharePercent, 0.1)
    }

    @Test
    fun buildReport_switchesMetricToCurrentMonthAndGroupingToCounterpartyType() {
        val report = DebtCategoryPieChartEngine.buildReport(
            obligations = listOf(mortgageOb, bnplOb, educationOb),
            installments = sampleInstallments,
            counterparties = listOf(bankCounterparty, bnplCounterparty),
            loanCategories = customCategories,
            metricMode = DebtPieMetricMode.CURRENT_MONTH_INSTALLMENTS,
            groupingMode = DebtPieGroupingMode.COUNTERPARTY_TYPE,
            todayJalali = "1405/08/08"
        )

        // Current month 1405/08: Bank (15M mortgage + 5M education = 20M) + BNPL (10M) = 30M
        assertEquals(30_000_000L, report.totalVisibleAmountToman)
        assertEquals(2, report.activeSlices.size)
        assertEquals(EntityCategory.BANK.labelFa, report.activeSlices[0].labelFa)
        assertEquals(20_000_000L, report.activeSlices[0].metricAmountToman)
        assertEquals(EntityCategory.BNPL_PLATFORM.labelFa, report.activeSlices[1].labelFa)
        assertEquals(10_000_000L, report.activeSlices[1].metricAmountToman)
    }

    @Test
    fun hitTestSlice_mapsPolarCoordinatesCorrectlyAndIgnoresCenterHole() {
        val report = DebtCategoryPieChartEngine.buildReport(
            obligations = listOf(mortgageOb, bnplOb, educationOb),
            installments = sampleInstallments,
            counterparties = listOf(bankCounterparty, bnplCounterparty),
            loanCategories = customCategories,
            metricMode = DebtPieMetricMode.REMAINING_DEBT,
            todayJalali = "1405/08/08"
        )

        // First slice is Mortgage = 50% -> spans -90 deg (12 o'clock) to +90 deg (6 o'clock), right semicircle (+X)
        val rightTap = DebtCategoryPieChartEngine.hitTestSlice(
            slices = report.activeSlices,
            tapX = 180f,
            tapY = 100f,
            centerX = 100f,
            centerY = 100f,
            innerRadiusPx = 40f,
            outerRadiusPx = 95f
        )
        assertNotNull(rightTap)
        assertEquals("وام مسکن", rightTap?.labelFa)

        // Tap inside center hole -> null (clears selection)
        val centerTap = DebtCategoryPieChartEngine.hitTestSlice(
            slices = report.activeSlices,
            tapX = 105f,
            tapY = 105f,
            centerX = 100f,
            centerY = 100f,
            innerRadiusPx = 40f,
            outerRadiusPx = 95f
        )
        assertNull(centerTap)

        // Tap outside outer radius -> null
        val outsideTap = DebtCategoryPieChartEngine.hitTestSlice(
            slices = report.activeSlices,
            tapX = 250f,
            tapY = 100f,
            centerX = 100f,
            centerY = 100f,
            innerRadiusPx = 40f,
            outerRadiusPx = 95f
        )
        assertNull(outsideTap)
        assertTrue(report.activeSlices.all { it.sweepAngleDeg > 0f })
    }
}
