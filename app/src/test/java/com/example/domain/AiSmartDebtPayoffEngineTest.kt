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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiSmartDebtPayoffEngineTest {

    private val bankCp = CounterpartyEntity(id = 1L, name = "بانک ملت", category = EntityCategory.BANK.name)
    private val cardCp = CounterpartyEntity(id = 2L, name = "کارت اعتباری", category = EntityCategory.BNPL_PLATFORM.name)
    private val friendCp = CounterpartyEntity(id = 3L, name = "دوست", category = EntityCategory.PERSON.name)

    // High-APR loan (~36% effective APR) with larger balance
    private val highAprLoan = ObligationEntity(
        id = 101L,
        counterpartyId = 2L,
        title = "اعتبار خرید پرهزینه",
        category = ObligationCategory.BNPL_PURCHASE.name,
        principalAmountToman = 60_000_000L,
        profitOrFeeToman = 14_000_000L,
        installmentCount = 12,
        firstDueDateJalali = "1405/08/10"
    )

    // Low-APR loan (~10% effective APR) with smaller balance (Snowball would pick this first!)
    private val lowAprSmallLoan = ObligationEntity(
        id = 102L,
        counterpartyId = 1L,
        title = "وام قرض‌الحسنه کم‌بهره",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 24_000_000L,
        profitOrFeeToman = 1_200_000L,
        installmentCount = 12,
        firstDueDateJalali = "1405/08/15"
    )

    // Receivable (MUST be excluded!)
    private val receivableOb = ObligationEntity(
        id = 103L,
        counterpartyId = 3L,
        title = "طلب شخصی",
        category = ObligationCategory.PERSONAL_RECEIVABLE.name,
        principalAmountToman = 50_000_000L,
        installmentCount = 1,
        firstDueDateJalali = "1405/08/20"
    )

    private fun buildSampleInstallments(): List<InstallmentEntity> {
        val list = mutableListOf<InstallmentEntity>()
        // 12 unpaid installments for high-APR loan (60M total remaining)
        for (i in 1..12) {
            list.add(
                InstallmentEntity(
                    id = i.toLong(),
                    obligationId = 101L,
                    installmentNumber = i,
                    title = "قسط $i",
                    dueDateJalali = "1405/09/10",
                    amountToman = 5_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                )
            )
        }
        // 12 unpaid installments for low-APR smaller loan (24M total remaining)
        for (i in 1..12) {
            list.add(
                InstallmentEntity(
                    id = 100L + i,
                    obligationId = 102L,
                    installmentNumber = i,
                    title = "قسط $i",
                    dueDateJalali = "1405/09/15",
                    amountToman = 2_000_000L,
                    paidAmountToman = 0L,
                    status = InstallmentStatus.PENDING.name
                )
            )
        }
        // Receivable installment (must be ignored)
        list.add(
            InstallmentEntity(
                id = 500L,
                obligationId = 103L,
                installmentNumber = 1,
                title = "طلب",
                dueDateJalali = "1405/09/20",
                amountToman = 50_000_000L,
                paidAmountToman = 0L,
                status = InstallmentStatus.PENDING.name
            )
        )
        return list
    }

    @Test
    fun buildSnapshot_prioritizesHighestAprLoanToMinimizeTotalInterestAndExcludesReceivables() {
        val snapshot = AiSmartDebtPayoffEngine.buildSnapshot(
            obligations = listOf(lowAprSmallLoan, highAprLoan, receivableOb),
            installments = buildSampleInstallments(),
            counterparties = listOf(bankCp, cardCp, friendCp),
            extraMonthlyBudgetToman = 6_000_000L,
            todayJalali = "1405/08/10"
        )

        assertTrue(snapshot.hasActiveLoans)
        assertEquals(2, snapshot.activeLoans.size) // Receivable excluded!
        assertEquals(84_000_000L, snapshot.totalRemainingDebtToman)

        // Highest APR loan MUST be ranked #1 mathematically
        val topLoan = snapshot.mathematicalTopPriorityLoan
        assertNotNull(topLoan)
        assertEquals(101L, topLoan!!.obligationId)
        assertEquals(1, topLoan.avalancheRank)
        assertTrue(topLoan.effectiveAnnualRatePercent > snapshot.activeLoans[1].effectiveAnnualRatePercent)

        // Interest-Minimizer (Avalanche) MUST pay less total interest than Minimum Only and Snowball
        assertTrue(snapshot.comparison.avalancheTotalInterestToman < snapshot.comparison.minimumOnlyTotalInterestToman)
        assertTrue(snapshot.comparison.interestSavedAvalancheVsMinimumToman > 0L)
        assertTrue(snapshot.comparison.avalancheTotalInterestToman <= snapshot.comparison.snowballTotalInterestToman)
        assertTrue(snapshot.comparison.monthsSavedAvalancheVsMinimum > 0)
    }

    @Test
    fun buildRecommendationPrompt_anonymizesNamesWhenRequested() {
        val snapshot = AiSmartDebtPayoffEngine.buildSnapshot(
            obligations = listOf(highAprLoan, lowAprSmallLoan),
            installments = buildSampleInstallments(),
            counterparties = listOf(bankCp, cardCp),
            extraMonthlyBudgetToman = 5_000_000L,
            todayJalali = "1405/08/10"
        )

        val anonPrompt = AiSmartDebtPayoffEngine.buildRecommendationPrompt(
            snapshot = snapshot,
            goal = AiPayoffOptimizationGoal.MINIMIZE_INTEREST,
            anonymizeNames = true
        )
        assertFalse(anonPrompt.contains("بانک ملت"))
        assertFalse(anonPrompt.contains("اعتبار خرید پرهزینه"))
        assertTrue(anonPrompt.contains("obligationId=101"))

        val namedPrompt = AiSmartDebtPayoffEngine.buildRecommendationPrompt(
            snapshot = snapshot,
            goal = AiPayoffOptimizationGoal.MINIMIZE_INTEREST,
            anonymizeNames = false
        )
        assertTrue(namedPrompt.contains("اعتبار خرید پرهزینه"))
        assertTrue(namedPrompt.contains("بانک ملت"))
    }

    @Test
    fun parseStructuredRecommendationJson_parsesValidGeminiSchemaOutputDirectly() {
        val snapshot = AiSmartDebtPayoffEngine.buildSnapshot(
            obligations = listOf(highAprLoan, lowAprSmallLoan),
            installments = buildSampleInstallments(),
            counterparties = listOf(bankCp, cardCp),
            extraMonthlyBudgetToman = 6_000_000L,
            todayJalali = "1405/08/10"
        )

        val mockGeminiJson = """
            {
              "recommendedFirstLoanId": 101,
              "recommendedFirstLoanTitleFa": "اعتبار خرید پرهزینه",
              "strategyNameFa": "استراتژی بهمن هوشمند (حداقل‌سازی سود)",
              "headlineVerdictFa": "تسویه زودهنگام اعتبار خرید پرهزینه بیشترین کاهش سود کل را برای شما ایجاد می‌کند.",
              "whyThisLoanFirstFa": "نرخ سود مؤثر این تسهیلات بالاتر از سایر وام‌هاست و ماهانه بیشترین هزینه بهره را تحمیل می‌کند.",
              "interestSavingsExplanationFa": "این ترتیب چند میلیون تومان کمتر از روش حداقل پرداخت سود ایجاد می‌کند.",
              "orderedLoanPlan": [
                {
                  "obligationId": 101,
                  "rank": 1,
                  "titleFa": "اعتبار خرید پرهزینه",
                  "actionBadgeFa": "هدف شماره ۱",
                  "reasonFa": "بالاترین نرخ سود مؤثر در سبد بدهی",
                  "recommendedExtraMonthlyToman": 6000000
                },
                {
                  "obligationId": 102,
                  "rank": 2,
                  "titleFa": "وام قرض‌الحسنه کم‌بهره",
                  "actionBadgeFa": "حداقل قسط فعلی",
                  "reasonFa": "نرخ سود پایین‌تر؛ پس از تسویه وام اول هدف قرار می‌گیرد",
                  "recommendedExtraMonthlyToman": 0
                }
              ],
              "executionChecklistFa": [
                "تخصیص ۶ میلیون تومان مازاد ماهانه به اعتبار خرید پرهزینه",
                "پرداخت منظم حداقل قسط وام قرض‌الحسنه برای جلوگیری از جریمه",
                "بازبینی تسویه پس از ۳ ماه و انتقال قسط آزادشده به وام بعدی"
              ],
              "cautionNoteFa": "پیش از تسویه یکجا، شرایط بخشودگی سود مانده را از مؤسسه بررسی کنید."
            }
        """.trimIndent()

        val parsed = AiSmartDebtPayoffEngine.parseStructuredRecommendationJson(
            rawJson = mockGeminiJson,
            snapshot = snapshot,
            goal = AiPayoffOptimizationGoal.MINIMIZE_INTEREST,
            generatedDateJalali = "1405/08/10",
            generatedTimeDisplay = "21:00",
            modelUsed = "gemini-4-hydrogen"
        )

        assertEquals(101L, parsed.recommendedFirstLoanId)
        assertEquals("اعتبار خرید پرهزینه", parsed.recommendedFirstLoanTitleFa)
        assertEquals(2, parsed.orderedLoanPlan.size)
        assertEquals(6_000_000L, parsed.orderedLoanPlan.first().recommendedExtraMonthlyToman)
        assertEquals(3, parsed.executionChecklistFa.size)
        assertEquals("gemini-4-hydrogen", parsed.modelUsed)
    }
}
