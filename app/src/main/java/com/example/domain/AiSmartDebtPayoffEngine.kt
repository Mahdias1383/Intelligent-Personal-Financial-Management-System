package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class AiPayoffOptimizationGoal(
    val labelFa: String,
    val shortHintFa: String
) {
    MINIMIZE_INTEREST(
        labelFa = "حداقل‌سازی سود کل",
        shortHintFa = "تمرکز حداکثری روی حذف بالاترین نرخ سود (بهمن هوشمند)"
    ),
    BALANCED_CASHFLOW(
        labelFa = "تعادل سود و نقدینگی",
        shortHintFa = "کاهش سود ضمن آزادسازی سریع‌تر اقساط سنگین ماهانه"
    ),
    QUICK_MOMENTUM(
        labelFa = "پیروزی سریع + کمترین سود",
        shortHintFa = "بستن سریع‌تر اولین وام همراه با کنترل نرخ‌های سود بالا"
    )
}

data class LoanInterestProfile(
    val obligationId: Long,
    val titleFa: String,
    val counterpartyNameFa: String,
    val category: ObligationCategory,
    val remainingBalanceToman: Long,
    val effectiveAnnualRatePercent: Double,
    val isEstimatedRate: Boolean,
    val monthlyInterestBurnToman: Long,
    val estimatedRemainingInterestMinimumToman: Long,
    val averageMonthlyPaymentToman: Long,
    val remainingInstallmentsCount: Int,
    val overdueInstallmentsCount: Int,
    val overdueAmountToman: Long,
    val avalancheRank: Int,
    val projectedMonthsToClearWithAvalanche: Int
)

data class DebtPayoffStrategyComparison(
    val minimumOnlyTotalInterestToman: Long,
    val minimumOnlyMonths: Int,
    val snowballTotalInterestToman: Long,
    val snowballMonths: Int,
    val avalancheTotalInterestToman: Long,
    val avalancheMonths: Int,
    val interestSavedAvalancheVsMinimumToman: Long,
    val interestSavedAvalancheVsSnowballToman: Long,
    val monthsSavedAvalancheVsMinimum: Int
)

data class SmartDebtPayoffSnapshot(
    val evaluatedDateJalali: String = "",
    val extraMonthlyBudgetToman: Long = 0L,
    val totalRemainingDebtToman: Long = 0L,
    val totalMonthlyMinimumPaymentsToman: Long = 0L,
    val totalMonthlyInterestBurnToman: Long = 0L,
    val weightedAverageAprPercent: Double = 0.0,
    val activeLoans: List<LoanInterestProfile> = emptyList(),
    val mathematicalTopPriorityLoan: LoanInterestProfile? = null,
    val comparison: DebtPayoffStrategyComparison = DebtPayoffStrategyComparison(
        minimumOnlyTotalInterestToman = 0L,
        minimumOnlyMonths = 0,
        snowballTotalInterestToman = 0L,
        snowballMonths = 0,
        avalancheTotalInterestToman = 0L,
        avalancheMonths = 0,
        interestSavedAvalancheVsMinimumToman = 0L,
        interestSavedAvalancheVsSnowballToman = 0L,
        monthsSavedAvalancheVsMinimum = 0
    ),
    val hasActiveLoans: Boolean = false
)

data class AiRankedLoanAction(
    val obligationId: Long,
    val rank: Int,
    val titleFa: String,
    val actionBadgeFa: String,
    val reasonFa: String,
    val recommendedExtraMonthlyToman: Long
)

data class AiSmartDebtPayoffRecommendation(
    val goal: AiPayoffOptimizationGoal,
    val extraMonthlyBudgetToman: Long,
    val recommendedFirstLoanId: Long,
    val recommendedFirstLoanTitleFa: String,
    val strategyNameFa: String,
    val headlineVerdictFa: String,
    val whyThisLoanFirstFa: String,
    val interestSavingsExplanationFa: String,
    val orderedLoanPlan: List<AiRankedLoanAction>,
    val executionChecklistFa: List<String>,
    val cautionNoteFa: String,
    val generatedDateJalali: String,
    val generatedTimeDisplay: String,
    val modelUsed: String
)

/**
 * Pure JVM domain engine that computes exact per-loan interest burn, runs multi-strategy
 * month-by-month amortization simulations (Minimum Only vs Snowball vs Avalanche), constructs
 * grounded Firebase AI Logic prompts, and parses structured Gemini JSON responses.
 */
object AiSmartDebtPayoffEngine {

    private const val MAX_SIMULATION_MONTHS = 240

    /**
     * Derives the effective annual interest rate (APR %) for a debt obligation.
     * Uses recorded `profitOrFeeToman` vs `principalAmountToman` annualized over `installmentCount`,
     * falling back to realistic Iranian market defaults when profit/fee is unrecorded.
     */
    fun estimateEffectiveAnnualRate(obligation: ObligationEntity): Pair<Double, Boolean> {
        val principal = obligation.principalAmountToman.coerceAtLeast(0L)
        val profit = obligation.profitOrFeeToman.coerceAtLeast(0L)
        val months = obligation.installmentCount.coerceAtLeast(1)

        if (principal > 0L && profit > 0L) {
            // Simple-to-amortizing APR approximation: for equal monthly installments over N months,
            // average outstanding principal is roughly (N+1)/(2N) * principal.
            val years = (months.toDouble() / 12.0).coerceAtLeast(1.0 / 12.0)
            val averagePrincipalFactor = ((months + 1.0) / (2.0 * months)).coerceIn(0.5, 1.0)
            val approxApr = ((profit.toDouble() / (principal.toDouble() * averagePrincipalFactor)) / years) * 100.0
            return approxApr.coerceIn(1.0, 65.0) to false
        }

        val fallbackRate = when (obligation.categoryEnum) {
            ObligationCategory.INSTALLMENT_LOAN -> 23.0
            ObligationCategory.BNPL_PURCHASE -> 18.0
            ObligationCategory.CHECK_OR_BILL -> 12.0
            ObligationCategory.PERSONAL_DEBT -> 0.0
            ObligationCategory.PERSONAL_RECEIVABLE -> 0.0
        }
        return fallbackRate to true
    }

    /**
     * Builds the complete mathematical payoff snapshot strictly from payable debt obligations
     * (excluding `PERSONAL_RECEIVABLE` and fully settled debts).
     */
    fun buildSnapshot(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        extraMonthlyBudgetToman: Long,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): SmartDebtPayoffSnapshot {
        val safeExtra = extraMonthlyBudgetToman.coerceAtLeast(0L)
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)
        val cpNameById = counterparties.associate { it.id to it.name }
        val instByOb = installments.groupBy { it.obligationId }

        val rawProfiles = obligations
            .filter { !it.categoryEnum.isReceivable }
            .mapNotNull { ob ->
                val obInsts = instByOb[ob.id].orEmpty()
                val unpaidInsts = obInsts.filter {
                    it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L
                }
                val remainingBalance = if (unpaidInsts.isNotEmpty()) {
                    unpaidInsts.sumOf { it.remainingToman.coerceAtLeast(0L) }
                } else {
                    0L
                }
                if (remainingBalance <= 0L) return@mapNotNull null

                val (apr, isEstimated) = estimateEffectiveAnnualRate(ob)
                val monthlyRate = (apr / 100.0) / 12.0
                val monthlyBurn = (remainingBalance * monthlyRate).roundToLong().coerceAtLeast(0L)

                val remainingCount = unpaidInsts.size.coerceAtLeast(1)
                val avgMonthlyPayment = (remainingBalance.toDouble() / remainingCount.toDouble())
                    .roundToLong()
                    .coerceAtLeast(50_000L)
                    .coerceAtMost(remainingBalance)

                val overdueInsts = unpaidInsts.filter { inst ->
                    inst.statusEnum == InstallmentStatus.OVERDUE ||
                        JalaliCalendarEngine.diffJalaliDays(normalizedToday, inst.dueDateJalali) < 0
                }
                val overdueAmount = overdueInsts.sumOf { it.remainingToman.coerceAtLeast(0L) }

                // Estimate standalone remaining interest under minimum monthly payment
                val standaloneMinSim = simulateSingleLoanMinimumInterest(
                    balance = remainingBalance,
                    annualRatePercent = apr,
                    monthlyPayment = max(avgMonthlyPayment, monthlyBurn + (remainingBalance / (remainingCount * 2L).coerceAtLeast(1L)))
                )

                LoanInterestProfile(
                    obligationId = ob.id,
                    titleFa = ob.title.ifBlank { "وام #${ob.id}" },
                    counterpartyNameFa = cpNameById[ob.counterpartyId] ?: "تأمین‌کننده مالی",
                    category = ob.categoryEnum,
                    remainingBalanceToman = remainingBalance,
                    effectiveAnnualRatePercent = (apr * 10.0).roundToInt() / 10.0,
                    isEstimatedRate = isEstimated,
                    monthlyInterestBurnToman = monthlyBurn,
                    estimatedRemainingInterestMinimumToman = standaloneMinSim,
                    averageMonthlyPaymentToman = avgMonthlyPayment,
                    remainingInstallmentsCount = remainingCount,
                    overdueInstallmentsCount = overdueInsts.size,
                    overdueAmountToman = overdueAmount,
                    avalancheRank = 0,
                    projectedMonthsToClearWithAvalanche = remainingCount
                )
            }

        if (rawProfiles.isEmpty()) {
            return SmartDebtPayoffSnapshot(
                evaluatedDateJalali = normalizedToday,
                extraMonthlyBudgetToman = safeExtra,
                hasActiveLoans = false
            )
        }

        // Rank by Avalanche interest-minimization priority: highest APR first, tie-break by overdue then smaller balance
        val sortedAvalanche = rawProfiles.sortedWith(
            compareByDescending<LoanInterestProfile> { it.effectiveAnnualRatePercent }
                .thenByDescending { it.overdueAmountToman }
                .thenBy { it.remainingBalanceToman }
        )

        val minSim = simulatePortfolio(sortedAvalanche, extraMonthly = 0L, strategy = PortfolioSimStrategy.AVALANCHE)
        val snowballSim = simulatePortfolio(sortedAvalanche, extraMonthly = safeExtra, strategy = PortfolioSimStrategy.SNOWBALL)
        val avalancheSim = simulatePortfolio(sortedAvalanche, extraMonthly = safeExtra, strategy = PortfolioSimStrategy.AVALANCHE)

        val rankedProfiles = sortedAvalanche.mapIndexed { idx, profile ->
            profile.copy(
                avalancheRank = idx + 1,
                projectedMonthsToClearWithAvalanche = avalancheSim.payoffMonthByLoanId[profile.obligationId]
                    ?: profile.remainingInstallmentsCount
            )
        }

        val totalRemaining = rankedProfiles.sumOf { it.remainingBalanceToman }
        val totalMinPayment = rankedProfiles.sumOf { it.averageMonthlyPaymentToman }
        val totalMonthlyBurn = rankedProfiles.sumOf { it.monthlyInterestBurnToman }
        val weightedApr = if (totalRemaining > 0L) {
            val weightedSum = rankedProfiles.sumOf { it.remainingBalanceToman.toDouble() * it.effectiveAnnualRatePercent }
            ((weightedSum / totalRemaining.toDouble()) * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }

        val comparison = DebtPayoffStrategyComparison(
            minimumOnlyTotalInterestToman = minSim.totalInterestPaidToman,
            minimumOnlyMonths = minSim.totalMonths,
            snowballTotalInterestToman = snowballSim.totalInterestPaidToman,
            snowballMonths = snowballSim.totalMonths,
            avalancheTotalInterestToman = avalancheSim.totalInterestPaidToman,
            avalancheMonths = avalancheSim.totalMonths,
            interestSavedAvalancheVsMinimumToman = (minSim.totalInterestPaidToman - avalancheSim.totalInterestPaidToman).coerceAtLeast(0L),
            interestSavedAvalancheVsSnowballToman = (snowballSim.totalInterestPaidToman - avalancheSim.totalInterestPaidToman).coerceAtLeast(0L),
            monthsSavedAvalancheVsMinimum = (minSim.totalMonths - avalancheSim.totalMonths).coerceAtLeast(0)
        )

        return SmartDebtPayoffSnapshot(
            evaluatedDateJalali = normalizedToday,
            extraMonthlyBudgetToman = safeExtra,
            totalRemainingDebtToman = totalRemaining,
            totalMonthlyMinimumPaymentsToman = totalMinPayment,
            totalMonthlyInterestBurnToman = totalMonthlyBurn,
            weightedAverageAprPercent = weightedApr,
            activeLoans = rankedProfiles,
            mathematicalTopPriorityLoan = rankedProfiles.firstOrNull(),
            comparison = comparison,
            hasActiveLoans = true
        )
    }

    private enum class PortfolioSimStrategy { AVALANCHE, SNOWBALL }

    private data class PortfolioSimResult(
        val totalInterestPaidToman: Long,
        val totalMonths: Int,
        val payoffMonthByLoanId: Map<Long, Int>
    )

    private fun simulateSingleLoanMinimumInterest(
        balance: Long,
        annualRatePercent: Double,
        monthlyPayment: Long
    ): Long {
        if (balance <= 0L || annualRatePercent <= 0.0) return 0L
        val r = (annualRatePercent / 100.0) / 12.0
        var rem = balance.toDouble()
        var interestSum = 0.0
        val payment = monthlyPayment.toDouble().coerceAtLeast(rem * r + 1_000.0)
        var month = 0
        while (rem > 1.0 && month < MAX_SIMULATION_MONTHS) {
            month++
            val interest = rem * r
            interestSum += interest
            val principalPay = (payment - interest).coerceAtLeast(1.0)
            rem = (rem - principalPay).coerceAtLeast(0.0)
        }
        return interestSum.roundToLong()
    }

    private fun simulatePortfolio(
        loans: List<LoanInterestProfile>,
        extraMonthly: Long,
        strategy: PortfolioSimStrategy
    ): PortfolioSimResult {
        if (loans.isEmpty()) return PortfolioSimResult(0L, 0, emptyMap())

        val balances = loans.associate { it.obligationId to it.remainingBalanceToman.toDouble() }.toMutableMap()
        val monthlyRates = loans.associate { it.obligationId to ((it.effectiveAnnualRatePercent / 100.0) / 12.0) }
        val minPayments = loans.associate { it.obligationId to it.averageMonthlyPaymentToman.toDouble().coerceAtLeast(50_000.0) }
        val payoffMonths = mutableMapOf<Long, Int>()

        var totalInterest = 0.0
        var month = 0

        while (balances.values.any { it > 1.0 } && month < MAX_SIMULATION_MONTHS) {
            month++
            var freedPool = extraMonthly.toDouble()

            // 1. Accrue monthly interest and pay minimum on every active loan
            loans.forEach { loan ->
                val bal = balances[loan.obligationId] ?: 0.0
                if (bal <= 1.0) {
                    // Paid-off loans roll their minimum payment into the snowball/avalanche pool when extra > 0
                    if (extraMonthly > 0L) {
                        freedPool += minPayments[loan.obligationId] ?: 0.0
                    }
                } else {
                    val interest = bal * (monthlyRates[loan.obligationId] ?: 0.0)
                    totalInterest += interest
                    val dueWithInterest = bal + interest
                    val minPay = (minPayments[loan.obligationId] ?: 0.0).coerceAtLeast(interest + 10_000.0)
                    val actualMinPay = minPay.coerceAtMost(dueWithInterest)
                    val newBal = (dueWithInterest - actualMinPay).coerceAtLeast(0.0)
                    balances[loan.obligationId] = newBal
                    if (newBal <= 1.0) {
                        balances[loan.obligationId] = 0.0
                        payoffMonths.putIfAbsent(loan.obligationId, month)
                        if (extraMonthly > 0L) {
                            freedPool += (minPay - actualMinPay).coerceAtLeast(0.0)
                        }
                    }
                }
            }

            // 2. Direct extra + rolled-over funds to the highest-priority active loan
            if (freedPool > 1.0) {
                val activeOrdered = loans
                    .filter { (balances[it.obligationId] ?: 0.0) > 1.0 }
                    .let { active ->
                        when (strategy) {
                            PortfolioSimStrategy.AVALANCHE -> active.sortedWith(
                                compareByDescending<LoanInterestProfile> { it.effectiveAnnualRatePercent }
                                    .thenByDescending { it.overdueAmountToman }
                                    .thenBy { balances[it.obligationId] ?: Double.MAX_VALUE }
                            )
                            PortfolioSimStrategy.SNOWBALL -> active.sortedWith(
                                compareBy<LoanInterestProfile> { balances[it.obligationId] ?: Double.MAX_VALUE }
                                    .thenByDescending { it.effectiveAnnualRatePercent }
                            )
                        }
                    }

                for (target in activeOrdered) {
                    if (freedPool <= 1.0) break
                    val bal = balances[target.obligationId] ?: 0.0
                    if (bal <= 1.0) continue
                    val applied = freedPool.coerceAtMost(bal)
                    val newBal = (bal - applied).coerceAtLeast(0.0)
                    balances[target.obligationId] = newBal
                    freedPool -= applied
                    if (newBal <= 1.0) {
                        balances[target.obligationId] = 0.0
                        payoffMonths.putIfAbsent(target.obligationId, month)
                    }
                }
            }
        }

        loans.forEach { loan ->
            payoffMonths.putIfAbsent(loan.obligationId, month)
        }

        return PortfolioSimResult(
            totalInterestPaidToman = totalInterest.roundToLong(),
            totalMonths = month,
            payoffMonthByLoanId = payoffMonths
        )
    }

    /**
     * Builds the grounded prompt sent to Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`).
     */
    fun buildRecommendationPrompt(
        snapshot: SmartDebtPayoffSnapshot,
        goal: AiPayoffOptimizationGoal,
        anonymizeNames: Boolean
    ): String {
        val loansJsonLines = snapshot.activeLoans.mapIndexed { idx, loan ->
            val safeTitle = if (anonymizeNames) "وام شماره ${idx + 1} (${loan.category.labelFa})" else loan.titleFa
            val safeLender = if (anonymizeNames) "مؤسسه ${idx + 1}" else loan.counterpartyNameFa
            "  - obligationId=${loan.obligationId}, title=\"$safeTitle\", lender=\"$safeLender\", " +
                "remainingBalanceToman=${loan.remainingBalanceToman}, effectiveAprPercent=${loan.effectiveAnnualRatePercent}, " +
                "monthlyInterestBurnToman=${loan.monthlyInterestBurnToman}, avgMonthlyPaymentToman=${loan.averageMonthlyPaymentToman}, " +
                "remainingInstallments=${loan.remainingInstallmentsCount}, overdueAmountToman=${loan.overdueAmountToman}, " +
                "avalancheRank=${loan.avalancheRank}, projectedMonthsWithAvalanche=${loan.projectedMonthsToClearWithAvalanche}"
        }.joinToString("\n")

        return buildString {
            appendLine("Analyze this user's Iranian debt portfolio and recommend the exact loan to pay off FIRST to minimize total interest cost.")
            appendLine("Optimization Goal: ${goal.name} (${goal.labelFa} — ${goal.shortHintFa})")
            appendLine("Evaluation Jalali Date: ${snapshot.evaluatedDateJalali}")
            appendLine("Total Remaining Debt: ${snapshot.totalRemainingDebtToman} Toman")
            appendLine("Weighted Average Annual Interest Rate (APR): ${snapshot.weightedAverageAprPercent}%")
            appendLine("Total Monthly Minimum Payments: ${snapshot.totalMonthlyMinimumPaymentsToman} Toman")
            appendLine("Current Monthly Interest Cost Burn: ${snapshot.totalMonthlyInterestBurnToman} Toman")
            appendLine("Extra Monthly Payoff Budget Available: ${snapshot.extraMonthlyBudgetToman} Toman")
            appendLine()
            appendLine("Exact Simulation Results (Toman):")
            appendLine("- Minimum Payments Only: totalInterest=${snapshot.comparison.minimumOnlyTotalInterestToman}, months=${snapshot.comparison.minimumOnlyMonths}")
            appendLine("- Snowball (Smallest Balance First): totalInterest=${snapshot.comparison.snowballTotalInterestToman}, months=${snapshot.comparison.snowballMonths}")
            appendLine("- Interest-Minimizer (Avalanche / Highest APR First): totalInterest=${snapshot.comparison.avalancheTotalInterestToman}, months=${snapshot.comparison.avalancheMonths}")
            appendLine("- Interest Saved (Avalanche vs Minimum): ${snapshot.comparison.interestSavedAvalancheVsMinimumToman} Toman")
            appendLine("- Extra Interest Saved (Avalanche vs Snowball): ${snapshot.comparison.interestSavedAvalancheVsSnowballToman} Toman")
            appendLine("- Months Saved vs Minimum: ${snapshot.comparison.monthsSavedAvalancheVsMinimum}")
            appendLine()
            appendLine("Active Payable Loans:")
            appendLine(loansJsonLines)
            appendLine()
            appendLine("Strict Rules:")
            appendLine("1. Always respond in natural, clear, motivating Persian (فارسی).")
            appendLine("2. Use ONLY obligationId values from the Active Payable Loans list above; never invent IDs or loans.")
            appendLine("3. For MINIMIZE_INTEREST, prioritize the highest APR loan first (unless an overdue penalty risk demands immediate clearance first, which you should explain clearly).")
            appendLine("4. Cite exact Toman savings and APR percentages from the simulation above.")
            appendLine("5. In orderedLoanPlan, rank ALL active loans (up to 6 loans) with clear actionBadgeFa (e.g. 'هدف شماره ۱', 'اولویت دوم', 'حداقل قسط').")
            appendLine("6. Keep every explanation crisp, practical, and tailored to Iranian banking/installment practices.")
        }
    }

    /**
     * Builds the grounded prompt for streaming follow-up Q&A on the debt payoff plan.
     */
    fun buildFollowUpPrompt(
        snapshot: SmartDebtPayoffSnapshot,
        currentRecommendation: AiSmartDebtPayoffRecommendation?,
        userQuestionFa: String,
        anonymizeNames: Boolean
    ): String {
        val topLoan = snapshot.mathematicalTopPriorityLoan
        val topName = if (anonymizeNames) "وام اولویت ۱" else (topLoan?.titleFa ?: "نامشخص")
        return buildString {
            appendLine("You are Tarazino's AI Debt Payoff Strategist. Answer the user's question in concise, helpful Persian (فارسی) with bullet points where useful.")
            appendLine("Portfolio Summary: totalRemainingDebt=${snapshot.totalRemainingDebtToman} Toman, weightedAPR=${snapshot.weightedAverageAprPercent}%, extraBudget=${snapshot.extraMonthlyBudgetToman} Toman.")
            appendLine("Mathematical #1 Interest-Minimizer Loan: $topName (APR=${topLoan?.effectiveAnnualRatePercent ?: 0.0}%, remaining=${topLoan?.remainingBalanceToman ?: 0L} Toman).")
            appendLine("Simulated Interest Savings: ${snapshot.comparison.interestSavedAvalancheVsMinimumToman} Toman vs minimum, ${snapshot.comparison.interestSavedAvalancheVsSnowballToman} Toman vs snowball.")
            currentRecommendation?.let { rec ->
                appendLine("Current AI Top Recommendation: ${rec.recommendedFirstLoanTitleFa} — ${rec.headlineVerdictFa}")
            }
            appendLine("Active Loans Count: ${snapshot.activeLoans.size}")
            snapshot.activeLoans.forEachIndexed { idx, loan ->
                val label = if (anonymizeNames) "وام ${idx + 1}" else loan.titleFa
                appendLine("  * $label: remaining=${loan.remainingBalanceToman} Toman, APR=${loan.effectiveAnnualRatePercent}%, overdue=${loan.overdueAmountToman}")
            }
            appendLine()
            appendLine("User Question: $userQuestionFa")
            appendLine("Give a direct, mathematically accurate Persian answer in 3-6 concise sentences.")
        }
    }

    /**
     * Parses raw JSON directly from Gemini's `Schema.obj(...)` output (no regex or fence stripping).
     */
    fun parseStructuredRecommendationJson(
        rawJson: String,
        snapshot: SmartDebtPayoffSnapshot,
        goal: AiPayoffOptimizationGoal,
        generatedDateJalali: String,
        generatedTimeDisplay: String,
        modelUsed: String
    ): AiSmartDebtPayoffRecommendation {
        val json = JSONObject(rawJson)
        val validIds = snapshot.activeLoans.associateBy { it.obligationId }
        val fallbackTop = snapshot.mathematicalTopPriorityLoan

        val rawFirstId = json.optLong("recommendedFirstLoanId", fallbackTop?.obligationId ?: 0L)
        val resolvedFirstLoan = validIds[rawFirstId] ?: fallbackTop
        val resolvedFirstId = resolvedFirstLoan?.obligationId ?: rawFirstId
        val resolvedFirstTitle = json.optString("recommendedFirstLoanTitleFa", "").trim()
            .ifBlank { resolvedFirstLoan?.titleFa ?: "وام با بالاترین نرخ سود" }

        val strategyName = json.optString("strategyNameFa", "").trim()
            .ifBlank { "استراتژی بهمن هوشمند (حداقل‌سازی سود)" }
        val headline = json.optString("headlineVerdictFa", "").trim()
            .ifBlank { "پرداخت زودهنگام «$resolvedFirstTitle» بیشترین کاهش را در هزینه سود کل شما ایجاد می‌کند." }
        val whyFirst = json.optString("whyThisLoanFirstFa", "").trim()
            .ifBlank { "این وام بیشترین نرخ سود مؤثر سالانه را در سبد بدهی‌های شما دارد." }
        val savingsExpl = json.optString("interestSavingsExplanationFa", "").trim()
            .ifBlank {
                val savedFa = PersianCurrencyEngine.formatAmount(snapshot.comparison.interestSavedAvalancheVsMinimumToman)
                "با اجرای این اولویت‌بندی، حدود $savedFa در سود کل صرفه‌جویی می‌شود."
            }

        val orderedList = mutableListOf<AiRankedLoanAction>()
        val planArray = json.optJSONArray("orderedLoanPlan")
        if (planArray != null) {
            for (i in 0 until planArray.length()) {
                val obj = planArray.optJSONObject(i) ?: continue
                val id = obj.optLong("obligationId", 0L)
                val matched = validIds[id]
                val title = obj.optString("titleFa", "").trim().ifBlank { matched?.titleFa ?: "وام #${i + 1}" }
                val rank = obj.optInt("rank", i + 1).coerceAtLeast(1)
                val badge = obj.optString("actionBadgeFa", "").trim()
                    .ifBlank { if (rank == 1) "هدف شماره ۱" else "اولویت $rank" }
                val reason = obj.optString("reasonFa", "").trim()
                    .ifBlank { "تخصیص پس از تسویه وام‌های پرسودتر" }
                val extraAmt = obj.optLong("recommendedExtraMonthlyToman", 0L).coerceAtLeast(0L)
                orderedList.add(
                    AiRankedLoanAction(
                        obligationId = matched?.obligationId ?: id,
                        rank = rank,
                        titleFa = title,
                        actionBadgeFa = badge,
                        reasonFa = reason,
                        recommendedExtraMonthlyToman = extraAmt
                    )
                )
            }
        }
        val finalOrderedPlan = if (orderedList.isNotEmpty()) {
            orderedList.sortedBy { it.rank }
        } else {
            snapshot.activeLoans.mapIndexed { idx, loan ->
                AiRankedLoanAction(
                    obligationId = loan.obligationId,
                    rank = idx + 1,
                    titleFa = loan.titleFa,
                    actionBadgeFa = if (idx == 0) "هدف شماره ۱" else "حداقل قسط",
                    reasonFa = "نرخ سود مؤثر ${loan.effectiveAnnualRatePercent}٪",
                    recommendedExtraMonthlyToman = if (idx == 0) snapshot.extraMonthlyBudgetToman else 0L
                )
            }
        }

        val checklist = mutableListOf<String>()
        val checkArr = json.optJSONArray("executionChecklistFa")
        if (checkArr != null) {
            for (i in 0 until checkArr.length()) {
                val item = checkArr.optString(i, "").trim()
                if (item.isNotBlank()) checklist.add(item)
            }
        }

        val caution = json.optString("cautionNoteFa", "").trim()
            .ifBlank { "پیش از تسویه زودهنگام، شرایط بخشودگی سود مانده را از بانک یا مؤسسه استعلام بگیرید." }

        return AiSmartDebtPayoffRecommendation(
            goal = goal,
            extraMonthlyBudgetToman = snapshot.extraMonthlyBudgetToman,
            recommendedFirstLoanId = resolvedFirstId,
            recommendedFirstLoanTitleFa = resolvedFirstTitle,
            strategyNameFa = strategyName,
            headlineVerdictFa = headline,
            whyThisLoanFirstFa = whyFirst,
            interestSavingsExplanationFa = savingsExpl,
            orderedLoanPlan = finalOrderedPlan,
            executionChecklistFa = checklist,
            cautionNoteFa = caution,
            generatedDateJalali = generatedDateJalali,
            generatedTimeDisplay = generatedTimeDisplay,
            modelUsed = modelUsed
        )
    }

    fun buildSnapshotSignature(
        snapshot: SmartDebtPayoffSnapshot,
        goal: AiPayoffOptimizationGoal
    ): String {
        val loansSig = snapshot.activeLoans.joinToString("|") {
            "${it.obligationId}:${it.remainingBalanceToman}:${it.effectiveAnnualRatePercent}:${it.overdueAmountToman}"
        }
        return "${goal.name}:${snapshot.extraMonthlyBudgetToman}:${snapshot.totalRemainingDebtToman}:$loansSig"
    }
}
