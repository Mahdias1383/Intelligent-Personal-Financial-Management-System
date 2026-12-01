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
    FULLY_COVERED("پوشش کامل با وجوه آزاد"),
    PARTIAL_COVERAGE("پوشش جزئی از وجوه آزاد"),
    OVER_ALLOCATED("فراتر از وجوه در دسترس"),
    NO_ALLOCATION("بدون نیاز به پس‌انداز")
}

/**
 * Feasibility status for reaching a specific Savings Goal by its target Jalali date
 * based on the user's current available funds (saved balance + available monthly capacity).
 */
enum class SavingsGoalTargetFeasibility(
    val labelFa: String,
    val badgeFa: String
) {
    ACHIEVED("تحقق‌یافته", "تکمیل شد ✨"),
    COVERED_BY_FUNDS("قابل تامین کامل با وجوه فعلی", "پوشش ۱۰۰٪"),
    ON_TRACK("در مسیر هدف با بودجه ماهانه", "در مسیر هدف"),
    NEEDS_ACCELERATION("نیازمند افزایش پس‌انداز", "نیاز به شتاب"),
    PAST_DUE("گذشته از تاریخ هدف", "سررسید گذشته")
}

/**
 * User-selectable view mode for 'save-to-reach' requirements (Daily vs. Monthly).
 */
enum class SaveToReachCadenceMode(val labelFa: String, val unitSuffixFa: String) {
    DAILY("نیاز پس‌انداز روزانه", "تومان / روز"),
    MONTHLY("نیاز پس‌انداز ماهانه", "تومان / ماه")
}

/**
 * Computed progress, target date countdown, and daily/monthly 'save-to-reach' requirements
 * for a single custom [SavingsGoalEntity] based on current available funds.
 */
data class CustomSavingsGoalProgress(
    val entity: SavingsGoalEntity,
    val targetAmountToman: Long,
    val savedAmountToman: Long,
    val remainingToTargetToman: Long,
    /**
     * Current available liquid funds from budget surplus (or linked budget category remaining)
     * that can immediately be applied toward this goal.
     */
    val allocatedAvailableFundsToman: Long,
    /**
     * Net gap remaining to reach the target after factoring in both [savedAmountToman]
     * and [allocatedAvailableFundsToman] (optional immediate sweep).
     */
    val netGapAfterAvailableFundsToman: Long,
    val progressFraction: Float,
    val progressPercent: Int,
    val isAchieved: Boolean,
    val targetDateJalali: String,
    val targetDateFormattedFa: String,
    val daysRemainingToTargetDate: Int,
    val monthsRemainingToTargetDate: Double,
    val wholeMonthsRemainingToTargetDate: Int,
    /**
     * Exact daily 'save-to-reach' requirement (Toman/day) from current [savedAmountToman]
     * to reach [targetAmountToman] by [targetDateJalali].
     */
    val requiredDailySaveToReachToman: Long,
    /**
     * Exact monthly 'save-to-reach' requirement (Toman/month) from current [savedAmountToman]
     * to reach [targetAmountToman] by [targetDateJalali].
     */
    val requiredMonthlySaveToReachToman: Long,
    /**
     * Adjusted daily 'save-to-reach' requirement if the user sweeps their current
     * [allocatedAvailableFundsToman] into this goal right now.
     */
    val requiredDailyAfterAvailableFundsToman: Long,
    /**
     * Adjusted monthly 'save-to-reach' requirement if the user sweeps their current
     * [allocatedAvailableFundsToman] into this goal right now.
     */
    val requiredMonthlyAfterAvailableFundsToman: Long,
    val feasibilityStatus: SavingsGoalTargetFeasibility,
    val estimatedMonthsToTarget: Int?,
    val projectedCompletionMonthFa: String?,
    val linkedBudgetCategoryName: String?,
    val linkedBudgetRemainingToman: Long
)

/**
 * Portfolio-level summary combining all custom [SavingsGoalEntity] items with the existing
 * monthly budget tracking report ([MonthlyBudgetSummaryReport]) and available funds context.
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
    /**
     * Sum of all active goals' daily 'save-to-reach' requirements based on target dates.
     */
    val totalRequiredDailySaveToReachToman: Long,
    /**
     * Sum of all active goals' monthly 'save-to-reach' requirements based on target dates.
     */
    val totalRequiredMonthlySaveToReachToman: Long,
    /**
     * Total available funds right now (unspent monthly budget surplus + free monthly cashflow).
     */
    val availableBudgetSurplusToman: Long,
    val estimatedFreeCashflowToman: Long,
    val effectiveMonthlySavingsCapacityToman: Long,
    /**
     * Daily equivalent of available monthly savings capacity (`effectiveMonthlySavingsCapacityToman / 30`).
     */
    val availableDailySavingsCapacityToman: Long,
    val budgetAlignmentStatus: SavingsBudgetAlignmentStatus,
    val budgetCoveragePercent: Int
)

/**
 * Live preview calculation for the Goal Creation / Edit dialog showing real-time
 * daily and monthly 'save-to-reach' requirements as the user types a target amount and picks a date.
 */
data class SaveToReachLiveCalculation(
    val targetAmountToman: Long,
    val currentAvailableFundsToman: Long,
    val remainingToSaveToman: Long,
    val targetDateJalali: String,
    val targetDateVerboseFa: String,
    val daysRemaining: Int,
    val monthsRemaining: Int,
    val requiredDailySaveToman: Long,
    val requiredWeeklySaveToman: Long,
    val requiredMonthlySaveToman: Long,
    val isPastDue: Boolean,
    val isAlreadyCovered: Boolean
)

/**
 * Validation result for creating or editing a custom savings goal.
 */
data class SavingsGoalValidationResult(
    val isValid: Boolean,
    val errorMessageFa: String? = null
)

/**
 * Pure domain calculation engine for user-defined Savings Goals with Target Amounts,
 * Target Jalali Dates, and Daily/Monthly 'Save-to-Reach' calculations based on current available funds.
 */
object CustomSavingsGoalsEngine {

    const val MAX_GOAL_TARGET_TOMAN = 500_000_000_000L
    private const val AVERAGE_JALALI_MONTH_DAYS = 30.0

    /**
     * Computes exact daily, weekly, and monthly 'save-to-reach' requirements given a target amount,
     * current available funds (already saved + optional available budget surplus), and a target Jalali date.
     */
    fun calculateSaveToReachRequirements(
        targetAmountToman: Long,
        currentAvailableFundsToman: Long,
        targetDateJalali: String,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): SaveToReachLiveCalculation {
        val safeTarget = targetAmountToman.coerceAtLeast(0L)
        val safeAvailable = currentAvailableFundsToman.coerceAtLeast(0L)
        val remaining = (safeTarget - safeAvailable).coerceAtLeast(0L)

        val resolvedTargetDate = if (targetDateJalali.isNotBlank() &&
            JalaliCalendarEngine.isValidJalaliDate(targetDateJalali)
        ) {
            JalaliCalendarEngine.normalizeJalaliDate(targetDateJalali)
        } else {
            JalaliCalendarEngine.addJalaliMonths(todayJalali, 6)
        }

        val rawDiffDays = JalaliCalendarEngine.diffJalaliDays(todayJalali, resolvedTargetDate)
        val isPastDue = rawDiffDays < 0 && remaining > 0L
        val effectiveDays = rawDiffDays.coerceAtLeast(1)

        val effectiveMonthsDouble = (effectiveDays.toDouble() / AVERAGE_JALALI_MONTH_DAYS).coerceAtLeast(1.0 / 30.0)
        val wholeMonths = ceil(effectiveDays.toDouble() / AVERAGE_JALALI_MONTH_DAYS).toInt().coerceAtLeast(1)

        val requiredDaily = if (remaining <= 0L) {
            0L
        } else {
            ceil(remaining.toDouble() / effectiveDays.toDouble()).toLong().coerceAtLeast(1L)
        }

        val requiredWeekly = if (remaining <= 0L) {
            0L
        } else {
            val weeks = (effectiveDays.toDouble() / 7.0).coerceAtLeast(1.0)
            ceil(remaining.toDouble() / weeks).toLong().coerceAtLeast(requiredDaily)
        }

        val requiredMonthly = if (remaining <= 0L) {
            0L
        } else if (effectiveDays <= 30) {
            remaining
        } else {
            ceil(remaining.toDouble() / effectiveMonthsDouble).toLong().coerceAtLeast(requiredDaily)
        }

        return SaveToReachLiveCalculation(
            targetAmountToman = safeTarget,
            currentAvailableFundsToman = safeAvailable,
            remainingToSaveToman = remaining,
            targetDateJalali = resolvedTargetDate,
            targetDateVerboseFa = JalaliCalendarEngine.formatJalaliShortText(resolvedTargetDate),
            daysRemaining = rawDiffDays.coerceAtLeast(0),
            monthsRemaining = if (rawDiffDays <= 0) 0 else wholeMonths,
            requiredDailySaveToman = requiredDaily,
            requiredWeeklySaveToman = requiredWeekly,
            requiredMonthlySaveToman = requiredMonthly,
            isPastDue = isPastDue,
            isAlreadyCovered = remaining == 0L && safeTarget > 0L
        )
    }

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
        val effectiveCapacity = (availableBudgetSurplus + estimatedFreeCashflow).coerceAtLeast(0L)
        val availableDailyCapacity = ceil(effectiveCapacity.toDouble() / AVERAGE_JALALI_MONTH_DAYS).toLong()

        val activeUnachievedCount = goals.count { it.savedAmountToman < it.targetAmountToman }.coerceAtLeast(1)
        val perGoalShareOfGeneralSurplus = availableBudgetSurplus / activeUnachievedCount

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

            // Resolve target date: use stored targetDateJalali if valid, otherwise derive from monthly contribution or +6 months
            val resolvedTargetDate = when {
                goal.targetDateJalali.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(goal.targetDateJalali) ->
                    JalaliCalendarEngine.normalizeJalaliDate(goal.targetDateJalali)
                goal.monthlyContributionTargetToman > 0L && remaining > 0L -> {
                    val estM = ceil(remaining.toDouble() / goal.monthlyContributionTargetToman.toDouble())
                        .toInt()
                        .coerceIn(1, 120)
                    JalaliCalendarEngine.addJalaliMonths(todayJalali, estM)
                }
                else -> JalaliCalendarEngine.addJalaliMonths(todayJalali, 6)
            }

            val baseCalc = calculateSaveToReachRequirements(
                targetAmountToman = safeTarget,
                currentAvailableFundsToman = safeSaved,
                targetDateJalali = resolvedTargetDate,
                todayJalali = todayJalali
            )

            val allocatedAvailableFunds = when {
                isAchieved -> 0L
                linkedCat != null -> minOf(linkedRemaining, remaining)
                else -> minOf(perGoalShareOfGeneralSurplus, remaining)
            }

            val afterFundsCalc = calculateSaveToReachRequirements(
                targetAmountToman = safeTarget,
                currentAvailableFundsToman = safeSaved + allocatedAvailableFunds,
                targetDateJalali = resolvedTargetDate,
                todayJalali = todayJalali
            )

            val effectiveMonthlyRate = when {
                goal.monthlyContributionTargetToman > 0L -> goal.monthlyContributionTargetToman
                baseCalc.requiredMonthlySaveToman > 0L -> baseCalc.requiredMonthlySaveToman
                linkedRemaining > 0L -> linkedRemaining
                else -> 0L
            }

            val estMonths: Int? = when {
                isAchieved -> 0
                baseCalc.monthsRemaining > 0 -> baseCalc.monthsRemaining
                effectiveMonthlyRate > 0L -> ceil(remaining.toDouble() / effectiveMonthlyRate.toDouble())
                    .toInt()
                    .coerceIn(1, 600)
                else -> null
            }

            val targetParsed = JalaliCalendarEngine.parseJalali(resolvedTargetDate)
            val projectedMonthFa = JalaliCalendarEngine.formatJalaliMonthYear(targetParsed.year, targetParsed.month)

            val feasibility = when {
                isAchieved -> SavingsGoalTargetFeasibility.ACHIEVED
                baseCalc.isPastDue -> SavingsGoalTargetFeasibility.PAST_DUE
                allocatedAvailableFunds >= remaining -> SavingsGoalTargetFeasibility.COVERED_BY_FUNDS
                (goal.monthlyContributionTargetToman >= baseCalc.requiredMonthlySaveToman && goal.monthlyContributionTargetToman > 0L) ||
                    (effectiveCapacity >= baseCalc.requiredMonthlySaveToman && baseCalc.requiredMonthlySaveToman > 0L) ->
                    SavingsGoalTargetFeasibility.ON_TRACK
                else -> SavingsGoalTargetFeasibility.NEEDS_ACCELERATION
            }

            CustomSavingsGoalProgress(
                entity = goal.copy(targetDateJalali = resolvedTargetDate),
                targetAmountToman = safeTarget,
                savedAmountToman = safeSaved,
                remainingToTargetToman = remaining,
                allocatedAvailableFundsToman = allocatedAvailableFunds,
                netGapAfterAvailableFundsToman = afterFundsCalc.remainingToSaveToman,
                progressFraction = progressFraction,
                progressPercent = progressPct,
                isAchieved = isAchieved,
                targetDateJalali = resolvedTargetDate,
                targetDateFormattedFa = JalaliCalendarEngine.formatJalaliShortText(resolvedTargetDate),
                daysRemainingToTargetDate = baseCalc.daysRemaining,
                monthsRemainingToTargetDate = (baseCalc.daysRemaining.toDouble() / AVERAGE_JALALI_MONTH_DAYS),
                wholeMonthsRemainingToTargetDate = baseCalc.monthsRemaining,
                requiredDailySaveToReachToman = baseCalc.requiredDailySaveToman,
                requiredMonthlySaveToReachToman = baseCalc.requiredMonthlySaveToman,
                requiredDailyAfterAvailableFundsToman = afterFundsCalc.requiredDailySaveToman,
                requiredMonthlyAfterAvailableFundsToman = afterFundsCalc.requiredMonthlySaveToman,
                feasibilityStatus = feasibility,
                estimatedMonthsToTarget = estMonths,
                projectedCompletionMonthFa = projectedMonthFa,
                linkedBudgetCategoryName = linkedCat?.name,
                linkedBudgetRemainingToman = linkedRemaining
            )
        }.sortedWith(
            compareBy<CustomSavingsGoalProgress> { it.isAchieved }
                .thenBy { it.daysRemainingToTargetDate }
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
        val totalRequiredDaily = activeGoals.sumOf { it.requiredDailySaveToReachToman }
        val totalRequiredMonthly = activeGoals.sumOf { it.requiredMonthlySaveToReachToman }
        val totalMonthlyPlanned = activeGoals.sumOf {
            if (it.entity.monthlyContributionTargetToman > 0L) {
                it.entity.monthlyContributionTargetToman
            } else {
                it.requiredMonthlySaveToReachToman
            }
        }

        val demandBenchmark = maxOf(totalRequiredMonthly, totalMonthlyPlanned)

        val coveragePct = when {
            demandBenchmark <= 0L -> 100
            effectiveCapacity <= 0L -> 0
            else -> ((effectiveCapacity.toDouble() / demandBenchmark.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }

        val alignment = when {
            demandBenchmark <= 0L -> SavingsBudgetAlignmentStatus.NO_ALLOCATION
            effectiveCapacity >= demandBenchmark -> SavingsBudgetAlignmentStatus.FULLY_COVERED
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
            totalRequiredDailySaveToReachToman = totalRequiredDaily,
            totalRequiredMonthlySaveToReachToman = totalRequiredMonthly,
            availableBudgetSurplusToman = availableBudgetSurplus,
            estimatedFreeCashflowToman = estimatedFreeCashflow,
            effectiveMonthlySavingsCapacityToman = effectiveCapacity,
            availableDailySavingsCapacityToman = availableDailyCapacity,
            budgetAlignmentStatus = alignment,
            budgetCoveragePercent = coveragePct
        )
    }

    fun validateSavingsGoalInput(
        title: String,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionToman: Long,
        targetDateJalali: String = ""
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
        if (targetDateJalali.isNotBlank() && !JalaliCalendarEngine.isValidJalaliDate(targetDateJalali)) {
            return SavingsGoalValidationResult(false, "تاریخ هدف واردشده در تقویم شمسی معتبر نیست.")
        }
        return SavingsGoalValidationResult(true)
    }
}
