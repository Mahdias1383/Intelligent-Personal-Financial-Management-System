package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.SavingsGoalEntity
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Alignment status between a user's planned monthly savings goals and their live monthly
 * budget tracking state (remaining budget surplus + monthly free cashflow).
 */
enum class SavingsBudgetAlignmentStatus(val labelFa: String) {
    FULLY_COVERED("پوشش کامل با مازاد بودجه"),
    PARTIAL_COVERAGE("پوشش جزئی از بودجه ماه"),
    OVER_ALLOCATED("فراتر از ظرفیت مازاد فعلی"),
    NO_ALLOCATION("بدون سهم ماهانه")
}

/**
 * Computed progress and budget-linked projection for a single custom [SavingsGoalEntity].
 */
data class CustomSavingsGoalProgress(
    val entity: SavingsGoalEntity,
    val targetAmountToman: Long,
    val savedAmountToman: Long,
    val remainingToTargetToman: Long,
    val progressFraction: Float,
    val progressPercent: Int,
    val isAchieved: Boolean,
    val estimatedMonthsToTarget: Int?,
    val projectedCompletionMonthFa: String?,
    val linkedBudgetCategoryName: String?,
    val linkedBudgetRemainingToman: Long
)

/**
 * Portfolio-level summary combining all custom [SavingsGoalEntity] items with the existing
 * monthly budget tracking report ([MonthlyBudgetSummaryReport]) and cashflow context.
 */
data class CustomSavingsGoalsPortfolioReport(
    val goals: List<CustomSavingsGoalProgress>,
    val totalTargetToman: Long,
    val totalSavedToman: Long,
    val totalRemainingToTargetToman: Long,
    val overallProgressFraction: Float,
    val overallProgressPercent: Int,
    val achievedCount: Int,
    val activeCount: Int,
    val totalMonthlyContributionTargetToman: Long,
    val availableBudgetSurplusToman: Long,
    val estimatedFreeCashflowToman: Long,
    val effectiveMonthlySavingsCapacityToman: Long,
    val budgetAlignmentStatus: SavingsBudgetAlignmentStatus,
    val budgetCoveragePercent: Int
)

/**
 * Validation result for creating or editing a custom savings goal.
 */
data class SavingsGoalValidationResult(
    val isValid: Boolean,
    val errorMessageFa: String? = null
)

/**
 * Pure domain calculation engine integrating custom user-defined Savings Goals with the
 * existing Monthly Budget Tracker ([MonthlyBudgetSummaryReport]) and income/debt cashflow.
 */
object CustomSavingsGoalsEngine {

    const val MAX_GOAL_TARGET_TOMAN = 500_000_000_000L

    fun evaluatePortfolio(
        goals: List<SavingsGoalEntity>,
        budgetReport: MonthlyBudgetSummaryReport? = null,
        budgetCategories: List<BudgetCategoryEntity> = emptyList(),
        monthlyIncomeToman: Long = 0L,
        currentMonthDebtDueToman: Long = 0L,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): CustomSavingsGoalsPortfolioReport {
        val budgetById = budgetCategories.associateBy { it.id }
        val availableBudgetSurplus = (budgetReport?.totalRemainingToman ?: 0L).coerceAtLeast(0L)

        // Compute free cashflow after tracked budget limits (or actuals) and current month debt
        val committedLivingAndBudget = maxOf(
            budgetReport?.totalLimitToman ?: 0L,
            budgetReport?.totalSpentToman ?: 0L
        )
        val estimatedFreeCashflow = if (monthlyIncomeToman > 0L) {
            (monthlyIncomeToman - currentMonthDebtDueToman.coerceAtLeast(0L) - committedLivingAndBudget)
                .coerceAtLeast(0L)
        } else {
            0L
        }
        val effectiveCapacity = availableBudgetSurplus + estimatedFreeCashflow

        val evaluatedGoals = goals.map { goal ->
            val safeTarget = goal.targetAmountToman.coerceAtLeast(1L)
            val safeSaved = goal.savedAmountToman.coerceAtLeast(0L)
            val remaining = (safeTarget - safeSaved).coerceAtLeast(0L)
            val isAchieved = safeSaved >= safeTarget
            val progressFraction = (safeSaved.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
            val progressPct = ((safeSaved.toDouble() / safeTarget.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 999)

            val linkedCat = goal.linkedBudgetCategoryId?.let { budgetById[it] }
            val linkedRemaining = linkedCat?.let {
                (it.monthlyLimitToman - it.actualSpentToman).coerceAtLeast(0L)
            } ?: 0L

            val effectiveMonthlyRate = when {
                goal.monthlyContributionTargetToman > 0L -> goal.monthlyContributionTargetToman
                linkedRemaining > 0L -> linkedRemaining
                else -> 0L
            }

            val estMonths: Int? = when {
                isAchieved -> 0
                effectiveMonthlyRate > 0L -> ceil(remaining.toDouble() / effectiveMonthlyRate.toDouble())
                    .toInt()
                    .coerceIn(1, 600)
                else -> null
            }

            val projectedMonthFa = estMonths?.takeIf { it > 0 }?.let { months ->
                val projectedDate = JalaliCalendarEngine.addJalaliMonths(todayJalali, months)
                val parsed = JalaliCalendarEngine.parseJalali(projectedDate)
                JalaliCalendarEngine.formatJalaliMonthYear(parsed.year, parsed.month)
            }

            CustomSavingsGoalProgress(
                entity = goal,
                targetAmountToman = safeTarget,
                savedAmountToman = safeSaved,
                remainingToTargetToman = remaining,
                progressFraction = progressFraction,
                progressPercent = progressPct,
                isAchieved = isAchieved,
                estimatedMonthsToTarget = estMonths,
                projectedCompletionMonthFa = projectedMonthFa,
                linkedBudgetCategoryName = linkedCat?.name,
                linkedBudgetRemainingToman = linkedRemaining
            )
        }.sortedWith(
            compareBy<CustomSavingsGoalProgress> { it.isAchieved }
                .thenByDescending { it.progressPercent }
                .thenBy { it.entity.id }
        )

        val totalTarget = evaluatedGoals.sumOf { it.targetAmountToman }
        val totalSaved = evaluatedGoals.sumOf { it.savedAmountToman }
        val totalRemaining = evaluatedGoals.sumOf { it.remainingToTargetToman }
        val overallFraction = if (totalTarget > 0L) {
            (totalSaved.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val overallPercent = if (totalTarget > 0L) {
            ((totalSaved.toDouble() / totalTarget.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 999)
        } else {
            0
        }

        val activeGoals = evaluatedGoals.filter { !it.isAchieved }
        val totalMonthlyPlanned = activeGoals.sumOf { it.entity.monthlyContributionTargetToman.coerceAtLeast(0L) }

        val coveragePct = when {
            totalMonthlyPlanned <= 0L -> 100
            effectiveCapacity <= 0L -> 0
            else -> ((effectiveCapacity.toDouble() / totalMonthlyPlanned.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }

        val alignment = when {
            totalMonthlyPlanned <= 0L -> SavingsBudgetAlignmentStatus.NO_ALLOCATION
            effectiveCapacity >= totalMonthlyPlanned -> SavingsBudgetAlignmentStatus.FULLY_COVERED
            effectiveCapacity > 0L -> SavingsBudgetAlignmentStatus.PARTIAL_COVERAGE
            else -> SavingsBudgetAlignmentStatus.OVER_ALLOCATED
        }

        return CustomSavingsGoalsPortfolioReport(
            goals = evaluatedGoals,
            totalTargetToman = totalTarget,
            totalSavedToman = totalSaved,
            totalRemainingToTargetToman = totalRemaining,
            overallProgressFraction = overallFraction,
            overallProgressPercent = overallPercent,
            achievedCount = evaluatedGoals.count { it.isAchieved },
            activeCount = activeGoals.size,
            totalMonthlyContributionTargetToman = totalMonthlyPlanned,
            availableBudgetSurplusToman = availableBudgetSurplus,
            estimatedFreeCashflowToman = estimatedFreeCashflow,
            effectiveMonthlySavingsCapacityToman = effectiveCapacity,
            budgetAlignmentStatus = alignment,
            budgetCoveragePercent = coveragePct
        )
    }

    fun validateSavingsGoalInput(
        title: String,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionToman: Long
    ): SavingsGoalValidationResult {
        if (title.trim().isEmpty()) {
            return SavingsGoalValidationResult(false, "لطفاً عنوان هدف پس‌انداز را وارد کنید.")
        }
        if (targetAmountToman <= 0L) {
            return SavingsGoalValidationResult(false, "مبلغ هدف پس‌انداز باید بیشتر از صفر باشد.")
        }
        if (targetAmountToman > MAX_GOAL_TARGET_TOMAN) {
            return SavingsGoalValidationResult(false, "مبلغ هدف بیش از حد مجاز است.")
        }
        if (savedAmountToman < 0L) {
            return SavingsGoalValidationResult(false, "مبلغ پس‌انداز فعلی نمی‌تواند منفی باشد.")
        }
        if (monthlyContributionToman < 0L) {
            return SavingsGoalValidationResult(false, "سهم ماهانه پس‌انداز نمی‌تواند منفی باشد.")
        }
        return SavingsGoalValidationResult(true)
    }
}
