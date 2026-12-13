package com.example.domain

import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.NetWorthSnapshotEntity
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import com.example.data.SavingsGoalCategory
import com.example.data.SavingsGoalEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiFinancialHealthAdvisorEngineTest {

    private fun sampleCounterparty(id: Long = 1L, name: String = "بانک ملت") = CounterpartyEntity(
        id = id,
        name = name,
        category = EntityCategory.BANK.name,
        trustPriority = "HIGH_PRIORITY",
        createdAtJalali = "1405/01/01"
    )

    private fun sampleObligation(
        id: Long = 10L,
        title: String = "وام مسکن",
        profitToman: Long = 20_000_000L,
        category: ObligationCategory = ObligationCategory.INSTALLMENT_LOAN
    ) = ObligationEntity(
        id = id,
        counterpartyId = 1L,
        title = title,
        category = category.name,
        principalAmountToman = 100_000_000L,
        profitOrFeeToman = profitToman,
        installmentCount = 12,
        firstDueDateJalali = "1405/01/01"
    )

    private fun sampleInstallment(
        id: Long,
        obligationId: Long = 10L,
        dueDateJalali: String = "1405/08/15",
        amountToman: Long = 10_000_000L,
        paidAmountToman: Long = 0L,
        status: InstallmentStatus = InstallmentStatus.PENDING,
        paidDateJalali: String = ""
    ) = InstallmentEntity(
        id = id,
        obligationId = obligationId,
        installmentNumber = id.toInt(),
        title = "قسط $id",
        dueDateJalali = dueDateJalali,
        amountToman = amountToman,
        paidAmountToman = paidAmountToman,
        paidDateJalali = paidDateJalali,
        status = status.name
    )

    @Test
    fun evaluateSnapshot_computesHealthyDtiAndHighScoreForLowDebt() {
        val snapshot = AiFinancialHealthAdvisorEngine.evaluateSnapshot(
            obligations = listOf(sampleObligation()),
            installments = listOf(
                sampleInstallment(
                    id = 1L,
                    dueDateJalali = "1405/07/15",
                    amountToman = 5_000_000L,
                    paidAmountToman = 5_000_000L,
                    status = InstallmentStatus.PAID,
                    paidDateJalali = "1405/07/14"
                ),
                sampleInstallment(
                    id = 2L,
                    dueDateJalali = "1405/08/20",
                    amountToman = 5_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING
                )
            ),
            counterparties = listOf(sampleCounterparty()),
            budgetCategories = emptyList(),
            recurringBills = emptyList(),
            savingsGoals = listOf(
                SavingsGoalEntity(
                    id = 1L,
                    title = "صندوق اضطراری",
                    category = SavingsGoalCategory.EMERGENCY_FUND.name,
                    targetAmountToman = 50_000_000L,
                    savedAmountToman = 45_000_000L,
                    monthlyContributionTargetToman = 5_000_000L,
                    createdAtJalali = "1405/01/01"
                )
            ),
            netWorthSnapshots = listOf(
                NetWorthSnapshotEntity(
                    id = 1L,
                    yearMonthJalali = "1405/08",
                    cashAndBankToman = 80_000_000L,
                    investmentsAndGoldToman = 40_000_000L,
                    propertyAndOtherAssetsToman = 0L,
                    extraLiabilitiesToman = 0L,
                    recordedAtJalali = "1405/08/10"
                )
            ),
            monthlyIncomeToman = 40_000_000L,
            livingExpensePercent = 45,
            todayJalali = "1405/08/10"
        )

        // 5M / 40M = 12.5% DTI
        assertEquals(12.5, snapshot.dtiPercent, 0.1)
        assertEquals(DtiRiskZone.OPTIMAL, snapshot.dtiRiskZone)
        assertEquals(0L, snapshot.monthlyDebtReductionNeededFor30PctDtiToman)
        assertEquals(0, snapshot.overdueInstallmentCount)
        assertEquals(5, snapshot.pillars.size)
        assertEquals(100, snapshot.pillars.sumOf { it.weightPercent })
        assertTrue("Expected high score >= 85 but got ${snapshot.overallScore}", snapshot.overallScore >= 85)
        assertEquals(FinancialHealthGrade.EXCELLENT, snapshot.grade)
    }

    @Test
    fun evaluateSnapshot_detectsCriticalDtiOverdueAndReductionNeeded() {
        val snapshot = AiFinancialHealthAdvisorEngine.evaluateSnapshot(
            obligations = listOf(sampleObligation(profitToman = 28_000_000L)),
            installments = listOf(
                sampleInstallment(1L, dueDateJalali = "1405/07/10", amountToman = 10_000_000L, paidAmountToman = 0L, status = InstallmentStatus.OVERDUE),
                sampleInstallment(2L, dueDateJalali = "1405/08/15", amountToman = 20_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING),
                sampleInstallment(3L, dueDateJalali = "1405/09/15", amountToman = 20_000_000L, paidAmountToman = 0L, status = InstallmentStatus.PENDING)
            ),
            counterparties = listOf(sampleCounterparty()),
            budgetCategories = listOf(
                BudgetCategoryEntity(
                    id = 1L,
                    name = "خوراک و رستوران",
                    yearMonthJalali = "1405/08",
                    monthlyLimitToman = 6_000_000L,
                    actualSpentToman = 9_500_000L,
                    createdAtJalali = "1405/08/01"
                )
            ),
            recurringBills = listOf(
                RecurringBillEntity(
                    id = 1L,
                    title = "اجاره خانه",
                    category = RecurringBillCategory.RENT_HOUSING.name,
                    amountToman = 12_000_000L,
                    billingCycle = RecurringBillingCycle.MONTHLY.name,
                    dueDayOfMonth = 1,
                    isActive = true,
                    createdAtJalali = "1405/01/01"
                )
            ),
            savingsGoals = emptyList(),
            netWorthSnapshots = emptyList(),
            monthlyIncomeToman = 30_000_000L,
            livingExpensePercent = 50,
            todayJalali = "1405/08/10"
        )

        // 20M / 30M = 66.7% DTI -> CRITICAL
        assertEquals(66.7, snapshot.dtiPercent, 0.2)
        assertEquals(DtiRiskZone.CRITICAL, snapshot.dtiRiskZone)
        // Safe 30% ceiling = 9M -> reduction needed = 11M
        assertEquals(11_000_000L, snapshot.monthlyDebtReductionNeededFor30PctDtiToman)
        assertEquals(1, snapshot.overdueInstallmentCount)
        assertTrue("Expected low score <= 45 but got ${snapshot.overallScore}", snapshot.overallScore <= 45)
        assertEquals(1, snapshot.topBudgetLeaks.size)
        assertEquals(3_500_000L, snapshot.topBudgetLeaks.first().overBudgetToman)
    }

    @Test
    fun buildAdvisorPrompt_respectsAnonymizationFlag() {
        val snapshot = AiFinancialHealthAdvisorEngine.evaluateSnapshot(
            obligations = listOf(sampleObligation(title = "وام خرید خودرو علی")),
            installments = listOf(sampleInstallment(1L, dueDateJalali = "1405/08/20", amountToman = 8_000_000L)),
            counterparties = listOf(sampleCounterparty(name = "بانک خصوصی تست")),
            budgetCategories = emptyList(),
            recurringBills = emptyList(),
            savingsGoals = emptyList(),
            netWorthSnapshots = emptyList(),
            monthlyIncomeToman = 32_000_000L,
            livingExpensePercent = 50,
            todayJalali = "1405/08/10"
        )

        val anonymizedPrompt = AiFinancialHealthAdvisorEngine.buildAdvisorPrompt(
            snapshot = snapshot,
            focusMode = AiAdvisorFocusMode.DTI_REDUCTION,
            anonymizeNames = true
        )
        assertTrue(anonymizedPrompt.contains("Loan #1"))
        assertTrue(!anonymizedPrompt.contains("بانک خصوصی تست"))
        assertTrue(anonymizedPrompt.contains("25.0%"))
    }

    @Test
    fun parseStructuredAdviceJson_parsesValidGeminiPayloadDirectly() {
        val rawJson = """
            {
              "executiveVerdictFa": "وضعیت سلامت مالی شما با امتیاز ۶۸ قابل قبول است اما کاهش DTI به زیر ۳۰٪ اولویت دارد.",
              "dtiAnalysisFa": "نسبت بدهی به درآمد فعلی ۳۸٪ است که کمی بالاتر از سقف ایمن ۳۰٪ قرار دارد.",
              "targetDtiPercent": 28,
              "estimatedMonthlySavingsToman": 4500000,
              "moneySavingInsights": [
                {
                  "titleFa": "کنترل مازاد بودجه خوراک",
                  "categoryFa": "مدیریت بودجه",
                  "descriptionFa": "هزینه خوراک شما ۳.۵ میلیون تومان بالاتر از سقف ماهانه بوده است.",
                  "estimatedMonthlySavingToman": 2500000,
                  "difficultyFa": "آسان",
                  "actionStepFa": "تعیین سقف هفتگی ۱.۵ میلیون تومان برای خریدهای روزمره"
                },
                {
                  "titleFa": "تسویه زودهنگام وام با سود ۲۸٪",
                  "categoryFa": "کاهش بهره",
                  "descriptionFa": "تخصیص ۲ میلیون تومان اضافه به وام پرهزینه، فشار اقساط را سریع‌تر کم می‌کند.",
                  "estimatedMonthlySavingToman": 2000000,
                  "difficultyFa": "متوسط",
                  "actionStepFa": "واریز خودکار ۲ میلیون تومان بلافاصله پس از دریافت حقوق"
                }
              ],
              "thirtyDayActionPlanFa": [
                "تسویه قسط معوقه تا پایان هفته اول",
                "محدود کردن هزینه‌های غیرضروری به سقف بودجه",
                "انتقال ۱۰٪ درآمد به صندوق اضطراری"
              ],
              "riskWatchoutFa": "از برداشتن هرگونه قسط جدید تا کاهش DTI به زیر ۳۰٪ خودداری کنید."
            }
        """.trimIndent()

        val parsed = AiFinancialHealthAdvisorEngine.parseStructuredAdviceJson(
            rawJson = rawJson,
            focusMode = AiAdvisorFocusMode.BALANCED,
            generatedDateJalali = "1405/08/10",
            generatedTimeDisplay = "14:25",
            modelUsed = "gemini-4-hydrogen"
        )

        assertEquals(28, parsed.targetDtiPercent)
        assertEquals(4_500_000L, parsed.estimatedMonthlySavingsToman)
        assertEquals(2, parsed.moneySavingInsights.size)
        assertEquals("کنترل مازاد بودجه خوراک", parsed.moneySavingInsights[0].titleFa)
        assertEquals(3, parsed.thirtyDayActionPlanFa.size)
        assertEquals("gemini-4-hydrogen", parsed.modelUsed)
    }
}
