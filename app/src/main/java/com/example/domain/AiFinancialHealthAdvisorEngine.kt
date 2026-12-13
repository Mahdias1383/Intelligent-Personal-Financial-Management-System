package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.NetWorthSnapshotEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import org.json.JSONObject
import kotlin.math.roundToInt

enum class FinancialHealthGrade(
    val code: String,
    val labelFa: String,
    val accentColorHex: Long
) {
    EXCELLENT("A+", "سلامت مالی ممتاز", 0xFF22C58B),
    GOOD("A", "وضعیت مالی قوی", 0xFF35B8AB),
    BALANCED("B", "متعادل و قابل بهبود", 0xFFDAB978),
    ELEVATED_RISK("C", "فشار بدهی محسوس", 0xFFEB904C),
    CRITICAL("D", "هشدار بحرانی بدهی", 0xFFE05D6F)
}

enum class DtiRiskZone(
    val labelFa: String,
    val shortBadgeFa: String,
    val colorHex: Long
) {
    OPTIMAL("محدوده طلایی (زیر ۲۰٪)", "طلایی", 0xFF22C58B),
    HEALTHY("سالم و ایمن (۲۰ تا ۳۰٪)", "ایمن", 0xFF35B8AB),
    CAUTIOUS("قابل مدیریت اما حساس (۳۰ تا ۴۰٪)", "حساس", 0xFFDAB978),
    STRESSED("فشار بالا بر درآمد (۴۰ تا ۵۵٪)", "پرفشار", 0xFFEB904C),
    CRITICAL("بحرانی (بالای ۵۵٪)", "بحرانی", 0xFFE05D6F)
}

enum class AiAdvisorFocusMode(
    val id: String,
    val labelFa: String,
    val promptDirectiveEn: String
) {
    BALANCED(
        id = "balanced",
        labelFa = "متعادل و جامع",
        promptDirectiveEn = "Balance debt reduction, monthly expense trimming, and emergency savings."
    ),
    DTI_REDUCTION(
        id = "dti_reduction",
        labelFa = "کاهش سریع DTI",
        promptDirectiveEn = "Prioritize aggressive debt-to-income (DTI) ratio reduction, loan restructuring, and targeting the highest monthly installment burdens first."
    ),
    MAX_SAVINGS(
        id = "max_savings",
        labelFa = "حداکثر صرفه‌جویی ماهانه",
        promptDirectiveEn = "Focus on cutting discretionary spending, over-budget categories, recurring bills, and unlocking immediate monthly cashflow savings."
    ),
    EMERGENCY_BUFFER(
        id = "emergency_buffer",
        labelFa = "ساخت سپر اضطراری",
        promptDirectiveEn = "Focus on building a 3-to-6 month emergency reserve while keeping all debt installments strictly on-time with zero late fees."
    )
}

data class FinancialHealthPillarScore(
    val id: String,
    val titleFa: String,
    val scoreOutOf100: Int,
    val weightPercent: Int,
    val metricValueFa: String,
    val statusNoteFa: String,
    val accentColorHex: Long
)

data class DebtPressureSummaryItem(
    val title: String,
    val counterpartyLabel: String,
    val monthlyDueToman: Long,
    val remainingToman: Long,
    val annualInterestRatePercent: Double,
    val overdueCount: Int
)

data class BudgetLeakSummaryItem(
    val categoryName: String,
    val plannedToman: Long,
    val spentToman: Long,
    val overBudgetToman: Long
)

data class FinancialHealthScoreSnapshot(
    val evaluatedDateJalali: String,
    val overallScore: Int,
    val grade: FinancialHealthGrade,
    val dtiPercent: Double,
    val dtiRiskZone: DtiRiskZone,
    val targetDtiPercent: Int,
    val monthlyIncomeToman: Long,
    val monthlyDebtServiceToman: Long,
    val essentialLivingExpenseToman: Long,
    val recurringBillsMonthlyToman: Long,
    val freeMonthlyCashflowToman: Long,
    val monthlyDebtReductionNeededFor30PctDtiToman: Long,
    val totalRemainingDebtToman: Long,
    val totalReceivableToman: Long,
    val debtToAnnualIncomePercent: Int,
    val overdueInstallmentCount: Int,
    val overdueTotalToman: Long,
    val onTimePaymentRatePercent: Int,
    val activeLoanCount: Int,
    val totalSavingsCurrentToman: Long,
    val totalSavingsTargetToman: Long,
    val latestNetWorthToman: Long?,
    val pillars: List<FinancialHealthPillarScore>,
    val topDebtPressures: List<DebtPressureSummaryItem>,
    val topBudgetLeaks: List<BudgetLeakSummaryItem>
)

data class AiMoneySavingInsight(
    val titleFa: String,
    val categoryFa: String,
    val descriptionFa: String,
    val estimatedMonthlySavingToman: Long,
    val difficultyFa: String,
    val actionStepFa: String
)

data class AiFinancialHealthAdvice(
    val focusMode: AiAdvisorFocusMode,
    val generatedDateJalali: String,
    val generatedTimeDisplay: String,
    val modelUsed: String,
    val executiveVerdictFa: String,
    val dtiAnalysisFa: String,
    val targetDtiPercent: Int,
    val estimatedMonthlySavingsToman: Long,
    val moneySavingInsights: List<AiMoneySavingInsight>,
    val thirtyDayActionPlanFa: List<String>,
    val riskWatchoutFa: String
)

object AiFinancialHealthAdvisorEngine {

    private const val TARGET_SAFE_DTI_PERCENT = 30

    /**
     * Evaluates the user's real obligations, installments, budget categories, recurring bills,
     * savings goals, and net worth history into a weighted 0..100 Financial Health Score and
     * detailed Debt-to-Income (DTI) diagnostic snapshot.
     */
    fun evaluateSnapshot(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        budgetCategories: List<BudgetCategoryEntity>,
        recurringBills: List<RecurringBillEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        netWorthSnapshots: List<NetWorthSnapshotEntity>,
        monthlyIncomeToman: Long,
        livingExpensePercent: Int,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): FinancialHealthScoreSnapshot {
        val safeIncome = monthlyIncomeToman.coerceAtLeast(0L)
        val safeLivingPct = livingExpensePercent.coerceIn(10, 85)
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)
        val currentYearMonth = normalizedToday.take(7)

        val counterpartyById = counterparties.associateBy { it.id }
        val debtObligations = obligations.filter { !it.categoryEnum.isReceivable }
        val receivableObligations = obligations.filter { it.categoryEnum.isReceivable }
        val debtObIds = debtObligations.map { it.id }.toHashSet()
        val receivableObIds = receivableObligations.map { it.id }.toHashSet()

        val debtInstallments = installments.filter { it.obligationId in debtObIds }
        val receivableInstallments = installments.filter { it.obligationId in receivableObIds }

        val totalRemainingDebt = debtInstallments.sumOf { it.remainingToman.coerceAtLeast(0L) }
        val totalDebtPayable = debtInstallments.sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }
        val totalDebtPaid = debtInstallments.sumOf { it.paidAmountToman.coerceAtLeast(0L) }
        val totalReceivable = receivableInstallments.sumOf { it.remainingToman.coerceAtLeast(0L) }

        // Current-month scheduled debt service (all installments due in the current Jalali month)
        val currentMonthDebtInstallments = debtInstallments.filter { it.dueDateJalali.startsWith(currentYearMonth) }
        val currentMonthDebtDue = currentMonthDebtInstallments.sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }

        // Fallback average monthly debt service if the user has future scheduled loans but none in the exact current month
        val activeUnpaidByMonth = debtInstallments
            .filter { it.status != InstallmentStatus.PAID.name && it.remainingToman > 0L }
            .groupBy { it.dueDateJalali.take(7) }
        val effectiveMonthlyDebtService = if (currentMonthDebtDue > 0L) {
            currentMonthDebtDue
        } else if (activeUnpaidByMonth.isNotEmpty()) {
            activeUnpaidByMonth.values.map { list -> list.sumOf { it.remainingToman } }.average().roundToInt().toLong()
        } else {
            0L
        }

        // Essential living expenses & active recurring bills
        val livingExpenseToman = (safeIncome * safeLivingPct) / 100L
        val recurringBillsMonthly = recurringBills
            .filter { it.isActive }
            .sumOf { bill -> bill.monthlyEquivalentToman.coerceAtLeast(0L) }

        val combinedLivingAndBills = maxOf(livingExpenseToman, recurringBillsMonthly)
        val freeMonthlyCashflow = safeIncome - effectiveMonthlyDebtService - combinedLivingAndBills

        // Core Debt-to-Income Ratio (%)
        val dtiPercent = when {
            effectiveMonthlyDebtService <= 0L -> 0.0
            safeIncome <= 0L -> 100.0
            else -> ((effectiveMonthlyDebtService.toDouble() / safeIncome.toDouble()) * 100.0).coerceIn(0.0, 200.0)
        }
        val dtiRiskZone = classifyDtiRiskZone(dtiPercent)

        val safe30PctCeiling = (safeIncome * TARGET_SAFE_DTI_PERCENT) / 100L
        val debtReductionNeededFor30Pct = (effectiveMonthlyDebtService - safe30PctCeiling).coerceAtLeast(0L)

        // Overdue & Payment Punctuality
        val overdueInstallments = debtInstallments.filter { inst ->
            inst.status != InstallmentStatus.PAID.name &&
                inst.remainingToman > 0L &&
                JalaliCalendarEngine.diffJalaliDays(normalizedToday, inst.dueDateJalali) < 0
        }
        val overdueCount = overdueInstallments.size
        val overdueTotal = overdueInstallments.sumOf { it.remainingToman.coerceAtLeast(0L) }

        val paidOrPastDueCount = debtInstallments.count { inst ->
            inst.status == InstallmentStatus.PAID.name ||
                JalaliCalendarEngine.diffJalaliDays(normalizedToday, inst.dueDateJalali) < 0
        }
        val onTimePaidCount = debtInstallments.count { inst ->
            inst.status == InstallmentStatus.PAID.name &&
                (inst.paidDateJalali.isBlank() ||
                    JalaliCalendarEngine.diffJalaliDays(inst.dueDateJalali, inst.paidDateJalali) <= 0)
        }
        val onTimeRatePercent = if (paidOrPastDueCount == 0) {
            100
        } else {
            ((onTimePaidCount.toDouble() / paidOrPastDueCount.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }

        val annualIncome = (safeIncome * 12L).coerceAtLeast(1L)
        val debtToAnnualIncomePct = if (totalRemainingDebt <= 0L) {
            0
        } else {
            ((totalRemainingDebt.toDouble() / annualIncome.toDouble()) * 100.0).roundToInt().coerceIn(0, 500)
        }

        val settlementProgressPct = if (totalDebtPayable <= 0L) {
            100
        } else {
            ((totalDebtPaid.toDouble() / totalDebtPayable.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }

        // Savings & Net Worth
        val totalSavingsCurrent = savingsGoals.sumOf { it.savedAmountToman.coerceAtLeast(0L) }
        val totalSavingsTarget = savingsGoals.sumOf { it.targetAmountToman.coerceAtLeast(0L) }
        val savingsCompletionPct = if (totalSavingsTarget > 0L) {
            ((totalSavingsCurrent.toDouble() / totalSavingsTarget.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else if (freeMonthlyCashflow > 0L) {
            60
        } else {
            30
        }

        val latestNetWorthSnapshot = netWorthSnapshots.maxByOrNull { it.yearMonthJalali }
        val latestNetWorthToman = latestNetWorthSnapshot?.let { snap ->
            val assets = snap.cashAndBankToman + snap.investmentsAndGoldToman + snap.propertyAndOtherAssetsToman
            val liabilities = totalRemainingDebt + snap.extraLiabilitiesToman
            assets - liabilities
        }

        // 5 Weighted Pillar Scores (Total Weight = 100%)
        // Pillar 1: DTI Ratio (35%)
        val dtiScore = when {
            dtiPercent <= 15.0 -> 100
            dtiPercent <= 25.0 -> (100.0 - (dtiPercent - 15.0) * 1.2).roundToInt()
            dtiPercent <= 35.0 -> (88.0 - (dtiPercent - 25.0) * 2.0).roundToInt()
            dtiPercent <= 50.0 -> (68.0 - (dtiPercent - 35.0) * 2.4).roundToInt()
            dtiPercent <= 75.0 -> (32.0 - (dtiPercent - 50.0) * 0.9).roundToInt()
            else -> 8
        }.coerceIn(5, 100)

        // Pillar 2: Free Monthly Cashflow Buffer (20%)
        val freeCashflowRatioPct = if (safeIncome > 0L) {
            ((freeMonthlyCashflow.toDouble() / safeIncome.toDouble()) * 100.0).roundToInt()
        } else {
            0
        }
        val cashflowScore = when {
            freeCashflowRatioPct >= 25 -> 100
            freeCashflowRatioPct >= 15 -> 84 + ((freeCashflowRatioPct - 15) * 1.5).roundToInt()
            freeCashflowRatioPct >= 5 -> 60 + ((freeCashflowRatioPct - 5) * 2.3).roundToInt()
            freeCashflowRatioPct >= 0 -> 45 + (freeCashflowRatioPct * 3)
            freeCashflowRatioPct >= -15 -> (40 + freeCashflowRatioPct * 2).coerceAtLeast(12)
            else -> 8
        }.coerceIn(5, 100)

        // Pillar 3: Payment Punctuality & Zero Overdue (20%)
        val overduePenalty = (overdueCount * 16).coerceAtMost(65)
        val punctualityScore = ((onTimeRatePercent * 0.65).roundToInt() + 35 - overduePenalty).coerceIn(5, 100)

        // Pillar 4: Total Debt Load & Settlement Velocity (15%)
        val annualLoadScore = when {
            debtToAnnualIncomePct <= 25 -> 100
            debtToAnnualIncomePct <= 60 -> 85 - ((debtToAnnualIncomePct - 25) * 0.5).roundToInt()
            debtToAnnualIncomePct <= 120 -> 67 - ((debtToAnnualIncomePct - 60) * 0.55).roundToInt()
            else -> 25
        }.coerceIn(10, 100)
        val debtLoadScore = ((annualLoadScore * 0.65) + (settlementProgressPct * 0.35)).roundToInt().coerceIn(5, 100)

        // Pillar 5: Savings Cushion & Net Worth Posture (10%)
        val netWorthBonus = when {
            latestNetWorthToman == null -> 0
            latestNetWorthToman > 0L -> 15
            else -> -10
        }
        val savingsScore = (savingsCompletionPct + netWorthBonus).coerceIn(10, 100)

        val overallScore = (
            dtiScore * 0.35 +
                cashflowScore * 0.20 +
                punctualityScore * 0.20 +
                debtLoadScore * 0.15 +
                savingsScore * 0.10
            ).roundToInt().coerceIn(0, 100)

        val grade = classifyGrade(overallScore)

        val pillars = listOf(
            FinancialHealthPillarScore(
                id = "dti",
                titleFa = "نسبت بدهی به درآمد (DTI)",
                scoreOutOf100 = dtiScore,
                weightPercent = 35,
                metricValueFa = "${dtiPercent.roundToInt()}٪",
                statusNoteFa = dtiRiskZone.labelFa,
                accentColorHex = dtiRiskZone.colorHex
            ),
            FinancialHealthPillarScore(
                id = "cashflow",
                titleFa = "حاشیه نقدینگی آزاد ماهانه",
                scoreOutOf100 = cashflowScore,
                weightPercent = 20,
                metricValueFa = if (freeCashflowRatioPct >= 0) "${freeCashflowRatioPct}٪ درآمد" else "کسری ${-freeCashflowRatioPct}٪",
                statusNoteFa = if (freeMonthlyCashflow >= 0L) "مازاد قابل پس‌انداز" else "نیاز به اصلاح هزینه",
                accentColorHex = if (freeMonthlyCashflow >= 0L) 0xFF35B8AB else 0xFFE05D6F
            ),
            FinancialHealthPillarScore(
                id = "punctuality",
                titleFa = "خوش‌حسابی و اقساط معوقه",
                scoreOutOf100 = punctualityScore,
                weightPercent = 20,
                metricValueFa = if (overdueCount == 0) "بدون معوقه" else "$overdueCount معوقه",
                statusNoteFa = "نرخ پرداخت به‌موقع: ${onTimeRatePercent}٪",
                accentColorHex = if (overdueCount == 0) 0xFF22C58B else 0xFFEB904C
            ),
            FinancialHealthPillarScore(
                id = "debt_load",
                titleFa = "حجم کل بدهی و سرعت تسویه",
                scoreOutOf100 = debtLoadScore,
                weightPercent = 15,
                metricValueFa = "${settlementProgressPct}٪ تسویه",
                statusNoteFa = "بدهی به درآمد سالانه: ${debtToAnnualIncomePct}٪",
                accentColorHex = 0xFF6FA3F2
            ),
            FinancialHealthPillarScore(
                id = "savings",
                titleFa = "ذخیره پس‌انداز و ثروت خالص",
                scoreOutOf100 = savingsScore,
                weightPercent = 10,
                metricValueFa = "${savingsCompletionPct}٪ هدف",
                statusNoteFa = if (latestNetWorthToman != null && latestNetWorthToman >= 0L) "دارایی خالص مثبت" else "نیاز به تقویت سپر مالی",
                accentColorHex = 0xFFDAB978
            )
        )

        val topDebtPressures = debtObligations.mapNotNull { ob ->
            val obInsts = debtInstallments.filter { it.obligationId == ob.id }
            val rem = obInsts.sumOf { it.remainingToman.coerceAtLeast(0L) }
            if (rem <= 0L) return@mapNotNull null
            val monthDue = obInsts
                .filter { it.dueDateJalali.startsWith(currentYearMonth) }
                .sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }
                .takeIf { it > 0L }
                ?: obInsts.firstOrNull { it.status != InstallmentStatus.PAID.name }?.remainingToman
                ?: 0L
            val obOverdue = obInsts.count {
                it.status != InstallmentStatus.PAID.name &&
                    it.remainingToman > 0L &&
                    JalaliCalendarEngine.diffJalaliDays(normalizedToday, it.dueDateJalali) < 0
            }
            val effectiveCostRatePct = if (ob.principalAmountToman > 0L && ob.profitOrFeeToman > 0L) {
                (((ob.profitOrFeeToman.toDouble() / ob.principalAmountToman.toDouble()) * 100.0) * 10.0)
                    .roundToInt() / 10.0
            } else {
                0.0
            }
            DebtPressureSummaryItem(
                title = ob.title,
                counterpartyLabel = counterpartyById[ob.counterpartyId]?.name ?: ob.categoryEnum.labelFa,
                monthlyDueToman = monthDue,
                remainingToman = rem,
                annualInterestRatePercent = effectiveCostRatePct,
                overdueCount = obOverdue
            )
        }.sortedWith(
            compareByDescending<DebtPressureSummaryItem> { it.overdueCount }
                .thenByDescending { it.monthlyDueToman }
                .thenByDescending { it.annualInterestRatePercent }
        ).take(5)

        val currentMonthBudgets = budgetCategories.filter { it.yearMonthJalali == currentYearMonth }
            .ifEmpty { budgetCategories }
        val topBudgetLeaks = currentMonthBudgets
            .filter { it.monthlyLimitToman > 0L }
            .map { cat ->
                BudgetLeakSummaryItem(
                    categoryName = cat.name,
                    plannedToman = cat.monthlyLimitToman,
                    spentToman = cat.actualSpentToman,
                    overBudgetToman = (cat.actualSpentToman - cat.monthlyLimitToman).coerceAtLeast(0L)
                )
            }
            .sortedByDescending { it.overBudgetToman.takeIf { over -> over > 0L } ?: it.spentToman }
            .take(4)

        val activeLoanCount = debtObligations.count { ob ->
            debtInstallments.any { it.obligationId == ob.id && it.remainingToman > 0L }
        }

        return FinancialHealthScoreSnapshot(
            evaluatedDateJalali = todayJalali,
            overallScore = overallScore,
            grade = grade,
            dtiPercent = (dtiPercent * 10.0).roundToInt() / 10.0,
            dtiRiskZone = dtiRiskZone,
            targetDtiPercent = if (dtiPercent > TARGET_SAFE_DTI_PERCENT) TARGET_SAFE_DTI_PERCENT else 20,
            monthlyIncomeToman = safeIncome,
            monthlyDebtServiceToman = effectiveMonthlyDebtService,
            essentialLivingExpenseToman = livingExpenseToman,
            recurringBillsMonthlyToman = recurringBillsMonthly,
            freeMonthlyCashflowToman = freeMonthlyCashflow,
            monthlyDebtReductionNeededFor30PctDtiToman = debtReductionNeededFor30Pct,
            totalRemainingDebtToman = totalRemainingDebt,
            totalReceivableToman = totalReceivable,
            debtToAnnualIncomePercent = debtToAnnualIncomePct,
            overdueInstallmentCount = overdueCount,
            overdueTotalToman = overdueTotal,
            onTimePaymentRatePercent = onTimeRatePercent,
            activeLoanCount = activeLoanCount,
            totalSavingsCurrentToman = totalSavingsCurrent,
            totalSavingsTargetToman = totalSavingsTarget,
            latestNetWorthToman = latestNetWorthToman,
            pillars = pillars,
            topDebtPressures = topDebtPressures,
            topBudgetLeaks = topBudgetLeaks
        )
    }

    fun classifyDtiRiskZone(dtiPercent: Double): DtiRiskZone = when {
        dtiPercent < 20.0 -> DtiRiskZone.OPTIMAL
        dtiPercent <= 30.0 -> DtiRiskZone.HEALTHY
        dtiPercent <= 40.0 -> DtiRiskZone.CAUTIOUS
        dtiPercent <= 55.0 -> DtiRiskZone.STRESSED
        else -> DtiRiskZone.CRITICAL
    }

    fun classifyGrade(overallScore: Int): FinancialHealthGrade = when {
        overallScore >= 85 -> FinancialHealthGrade.EXCELLENT
        overallScore >= 72 -> FinancialHealthGrade.GOOD
        overallScore >= 56 -> FinancialHealthGrade.BALANCED
        overallScore >= 40 -> FinancialHealthGrade.ELEVATED_RISK
        else -> FinancialHealthGrade.CRITICAL
    }

    /**
     * Builds a dense, privacy-respecting analytical prompt for Gemini Firebase AI Logic
     * containing the user's exact DTI ratio, 5-pillar score breakdown, top loans, and budget leaks.
     */
    fun buildAdvisorPrompt(
        snapshot: FinancialHealthScoreSnapshot,
        focusMode: AiAdvisorFocusMode,
        anonymizeNames: Boolean
    ): String {
        val debtLines = if (snapshot.topDebtPressures.isEmpty()) {
            "- No active debt obligations."
        } else {
            snapshot.topDebtPressures.mapIndexed { idx, item ->
                val label = if (anonymizeNames) "Loan #${idx + 1}" else "${item.title} (${item.counterpartyLabel})"
                "- $label: monthly_due=${item.monthlyDueToman} Toman, remaining=${item.remainingToman} Toman, apr=${item.annualInterestRatePercent}%, overdue_count=${item.overdueCount}"
            }.joinToString("\n")
        }

        val budgetLines = if (snapshot.topBudgetLeaks.isEmpty()) {
            "- No monthly budget categories configured."
        } else {
            snapshot.topBudgetLeaks.mapIndexed { idx, leak ->
                val catLabel = if (anonymizeNames) "Expense Category #${idx + 1}" else leak.categoryName
                "- $catLabel: spent=${leak.spentToman} Toman / limit=${leak.plannedToman} Toman (over_budget=${leak.overBudgetToman} Toman)"
            }.joinToString("\n")
        }

        val pillarLines = snapshot.pillars.joinToString("\n") { p ->
            "- ${p.id}: ${p.scoreOutOf100}/100 (weight ${p.weightPercent}%, metric: ${p.metricValueFa})"
        }

        return """
Analyze the user's real personal financial health metrics below and return strictly valid JSON matching the schema.
All user-facing text fields MUST be written in natural, empathetic, crisp Persian (فارسی) using Iranian Toman (تومان).

FOCUS MODE: ${focusMode.labelFa} — ${focusMode.promptDirectiveEn}
DATE (Jalali): ${snapshot.evaluatedDateJalali}

CORE FINANCIAL HEALTH & DTI METRICS (Toman):
- Overall Financial Health Score: ${snapshot.overallScore}/100 (Grade ${snapshot.grade.code}: ${snapshot.grade.labelFa})
- Debt-to-Income Ratio (DTI): ${snapshot.dtiPercent}% (Risk Zone: ${snapshot.dtiRiskZone.labelFa})
- Recommended Safe DTI Ceiling: ${snapshot.targetDtiPercent}%
- Monthly Income: ${snapshot.monthlyIncomeToman} Toman
- Monthly Debt Installments: ${snapshot.monthlyDebtServiceToman} Toman
- Monthly Debt Reduction Needed to Reach 30% DTI: ${snapshot.monthlyDebtReductionNeededFor30PctDtiToman} Toman
- Essential Living Expenses Estimate: ${snapshot.essentialLivingExpenseToman} Toman
- Active Recurring Bills (Monthly Equivalent): ${snapshot.recurringBillsMonthlyToman} Toman
- Net Free Monthly Cashflow: ${snapshot.freeMonthlyCashflowToman} Toman
- Total Remaining Debt: ${snapshot.totalRemainingDebtToman} Toman (Debt-to-Annual-Income: ${snapshot.debtToAnnualIncomePercent}%)
- Active Loans Count: ${snapshot.activeLoanCount}
- Overdue Installments: ${snapshot.overdueInstallmentCount} (Overdue Total: ${snapshot.overdueTotalToman} Toman, On-time Rate: ${snapshot.onTimePaymentRatePercent}%)
- Savings Progress: ${snapshot.totalSavingsCurrentToman} / ${snapshot.totalSavingsTargetToman} Toman
- Latest Net Worth: ${snapshot.latestNetWorthToman?.let { "$it Toman" } ?: "Not recorded"}

5-PILLAR SCORE BREAKDOWN:
$pillarLines

TOP DEBT BURDENS:
$debtLines

TOP BUDGET / SPENDING CATEGORIES:
$budgetLines

REQUIREMENTS:
1. Reference the user's exact DTI (${snapshot.dtiPercent}%), score (${snapshot.overallScore}/100), and real Toman figures in your Persian analysis.
2. Provide 3 to 5 concrete, personalized money-saving insights tailored to their actual debt structure, APRs, budget overages, or free cashflow.
3. Ensure each insight's `estimatedMonthlySavingToman` is a realistic, non-negative integer in Toman proportional to their monthly income (${snapshot.monthlyIncomeToman} Toman).
4. Provide 3 specific steps for `thirtyDayActionPlanFa` and 1 clear `riskWatchoutFa`.
        """.trimIndent()
    }

    fun buildFollowUpQuestionPrompt(
        snapshot: FinancialHealthScoreSnapshot,
        questionFa: String,
        anonymizeNames: Boolean
    ): String {
        val debtSummary = snapshot.topDebtPressures.take(3).mapIndexed { idx, d ->
            val label = if (anonymizeNames) "وام شماره ${idx + 1}" else d.title
            "$label (قسط ماهانه ${d.monthlyDueToman} تومان، مانده ${d.remainingToman} تومان، سود ${d.annualInterestRatePercent}٪)"
        }.joinToString(" | ").ifBlank { "بدون بدهی فعال" }

        return """
اطلاعات مالی واقعی کاربر در اپلیکیشن ترازینو:
- امتیاز سلامت مالی: ${snapshot.overallScore} از ۱۰۰ (${snapshot.grade.labelFa})
- نسبت بدهی به درآمد (DTI): ${snapshot.dtiPercent}٪ (${snapshot.dtiRiskZone.labelFa})
- درآمد ماهانه: ${snapshot.monthlyIncomeToman} تومان
- مجموع اقساط ماهانه: ${snapshot.monthlyDebtServiceToman} تومان
- نقدینگی آزاد ماهانه: ${snapshot.freeMonthlyCashflowToman} تومان
- اقساط معوقه: ${snapshot.overdueInstallmentCount} عدد (${snapshot.overdueTotalToman} تومان)
- کل بدهی مانده: ${snapshot.totalRemainingDebtToman} تومان
- مهم‌ترین بدهی‌ها: $debtSummary

پرسش کاربر:
$questionFa

پاسخ را کاملاً شخصی‌سازی‌شده، کاربردی، عددی (بر حسب تومان) و کوتاه (حداکثر ۵ تا ۷ خط، با بولت‌پوینت خوانا به زبان فارسی) ارائه بده.
        """.trimIndent()
    }

    /**
     * Parses raw structured JSON emitted by Gemini (`responseMimeType = "application/json"` + `responseSchema`)
     * directly into [AiFinancialHealthAdvice] without regex/code-fence hacks.
     */
    fun parseStructuredAdviceJson(
        rawJson: String,
        focusMode: AiAdvisorFocusMode,
        generatedDateJalali: String,
        generatedTimeDisplay: String,
        modelUsed: String,
        fallbackTargetDti: Int = TARGET_SAFE_DTI_PERCENT
    ): AiFinancialHealthAdvice {
        val root = JSONObject(rawJson.trim())

        val executiveVerdict = root.optString("executiveVerdictFa").trim()
        val dtiAnalysis = root.optString("dtiAnalysisFa").trim()
        val targetDti = root.optInt("targetDtiPercent", fallbackTargetDti).coerceIn(10, 50)
        val estimatedTotalSavings = root.optLong("estimatedMonthlySavingsToman", 0L).coerceAtLeast(0L)
        val riskWatchout = root.optString("riskWatchoutFa").trim()

        val insightsJson = root.optJSONArray("moneySavingInsights")
        val insights = buildList {
            if (insightsJson != null) {
                for (i in 0 until insightsJson.length()) {
                    val obj = insightsJson.optJSONObject(i) ?: continue
                    val title = obj.optString("titleFa").trim()
                    val desc = obj.optString("descriptionFa").trim()
                    if (title.isBlank() || desc.isBlank()) continue
                    add(
                        AiMoneySavingInsight(
                            titleFa = title,
                            categoryFa = obj.optString("categoryFa").trim().ifBlank { "صرفه‌جویی" },
                            descriptionFa = desc,
                            estimatedMonthlySavingToman = obj.optLong("estimatedMonthlySavingToman", 0L).coerceAtLeast(0L),
                            difficultyFa = obj.optString("difficultyFa").trim().ifBlank { "متوسط" },
                            actionStepFa = obj.optString("actionStepFa").trim().ifBlank { desc }
                        )
                    )
                }
            }
        }

        val planJson = root.optJSONArray("thirtyDayActionPlanFa")
        val actionPlan = buildList {
            if (planJson != null) {
                for (i in 0 until planJson.length()) {
                    val step = planJson.optString(i).trim()
                    if (step.isNotBlank()) add(step)
                }
            }
        }

        val resolvedMonthlySavings = if (estimatedTotalSavings > 0L) {
            estimatedTotalSavings
        } else {
            insights.sumOf { it.estimatedMonthlySavingToman }
        }

        require(executiveVerdict.isNotBlank() && insights.isNotEmpty()) {
            "Structured AI health advice response was missing required fields."
        }

        return AiFinancialHealthAdvice(
            focusMode = focusMode,
            generatedDateJalali = generatedDateJalali,
            generatedTimeDisplay = generatedTimeDisplay,
            modelUsed = modelUsed,
            executiveVerdictFa = executiveVerdict,
            dtiAnalysisFa = dtiAnalysis.ifBlank { executiveVerdict },
            targetDtiPercent = targetDti,
            estimatedMonthlySavingsToman = resolvedMonthlySavings,
            moneySavingInsights = insights,
            thirtyDayActionPlanFa = actionPlan,
            riskWatchoutFa = riskWatchout
        )
    }

    fun formatShareableAdvisorReport(
        snapshot: FinancialHealthScoreSnapshot,
        advice: AiFinancialHealthAdvice?
    ): String {
        val sb = StringBuilder()
        sb.appendLine("گزارش مشاور هوشمند سلامت مالی ترازینو (${snapshot.evaluatedDateJalali})")
        sb.appendLine("امتیاز کل سلامت مالی: ${snapshot.overallScore} از ۱۰۰ (${snapshot.grade.code} - ${snapshot.grade.labelFa})")
        sb.appendLine("نسبت بدهی به درآمد (DTI): ${snapshot.dtiPercent}٪ (${snapshot.dtiRiskZone.labelFa})")
        sb.appendLine("اقساط ماهانه: ${snapshot.monthlyDebtServiceToman} تومان | درآمد ماهانه: ${snapshot.monthlyIncomeToman} تومان")
        if (advice != null) {
            sb.appendLine()
            sb.appendLine("جمع‌بندی هوش مصنوعی:")
            sb.appendLine(advice.executiveVerdictFa)
            sb.appendLine()
            sb.appendLine("تحلیل DTI:")
            sb.appendLine(advice.dtiAnalysisFa)
            sb.appendLine()
            sb.appendLine("راهکارهای شخصی‌سازی‌شده صرفه‌جویی (برآورد صرفه‌جویی ماهانه: ${advice.estimatedMonthlySavingsToman} تومان):")
            advice.moneySavingInsights.forEachIndexed { i, item ->
                sb.appendLine("${i + 1}. ${item.titleFa} (~${item.estimatedMonthlySavingToman} تومان/ماه): ${item.actionStepFa}")
            }
            if (advice.thirtyDayActionPlanFa.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("برنامه اقدام ۳۰ روزه:")
                advice.thirtyDayActionPlanFa.forEachIndexed { i, step ->
                    sb.appendLine("- گام ${i + 1}: $step")
                }
            }
        }
        return sb.toString().trim()
    }
}
