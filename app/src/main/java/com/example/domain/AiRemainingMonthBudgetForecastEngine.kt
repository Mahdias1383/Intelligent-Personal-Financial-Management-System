package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.MonthlyMilestoneExpenseAggregate
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class RemainingMonthForecastVerdict(
    val labelFa: String,
    val badgeFa: String,
    val colorHex: Long
) {
    STAY_WITHIN_BUDGET(
        labelFa = "پیش‌بینی ماندن در محدوده امن بودجه تا پایان ماه",
        badgeFa = "در مسیر امن بودجه",
        colorHex = 0xFF2E9E7B
    ),
    AT_RISK_TIGHT_BUFFER(
        labelFa = "در مرز سقف بودجه — نیازمند کنترل مخارج روزهای باقیمانده",
        badgeFa = "مرز حساس بودجه",
        colorHex = 0xFFD89B3C
    ),
    PROJECTED_OVERSPEND(
        labelFa = "پیش‌بینی عبور از سقف بودجه در روزهای باقیمانده ماه",
        badgeFa = "هشدار عبور از بودجه",
        colorHex = 0xFFD95C5C
    )
}

data class DailyBudgetTrajectoryPoint(
    val dayOfMonth: Int,
    val isElapsedDay: Boolean,
    val isToday: Boolean,
    val actualCumulativeToman: Long?,
    val projectedCumulativeToman: Long,
    val historicalPaceCumulativeToman: Long,
    val budgetCeilingLineToman: Long
)

data class CategoryVelocityForecastItem(
    val categoryNameFa: String,
    val iconKey: BudgetCategoryIconKey,
    val colorHex: Long,
    val monthlyLimitToman: Long,
    val currentSpentToman: Long,
    val historicalMonthlyAvgToman: Long,
    val currentDailyBurnToman: Long,
    val projectedEndOfMonthToman: Long,
    val projectedUtilizationPercent: Int,
    val vsHistoricalDeltaPercent: Int,
    val isProjectedOverLimit: Boolean
)

data class AiRemainingMonthBudgetForecastReport(
    val todayJalali: String,
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val elapsedDays: Int,
    val remainingDays: Int,
    val totalDaysInMonth: Int,
    val monthlyBudgetLimitToman: Long,
    val variableSpentSoFarToman: Long,
    val autoDeductedRecurringBillsToman: Long,
    val upcomingBillsRemainingDaysToman: Long,
    val upcomingInstallmentsRemainingDaysToman: Long,
    val totalSpentSoFarToman: Long,
    val remainingBudgetForRestOfMonthToman: Long,
    val currentDailyBurnRateToman: Long,
    val historicalAvgDailyBurnRateToman: Long,
    val historicalAvgMonthlySpendToman: Long,
    val historicalMonthsAnalyzedCount: Int,
    val historicalTrendSlopePercent: Int,
    val blendedProjectedDailyBurnRateToman: Long,
    val projectedRemainingDaysSpendToman: Long,
    val projectedEndOfMonthTotalSpendToman: Long,
    val projectedVarianceToman: Long,
    val safeDailyAllowanceRemainingDaysToman: Long,
    val requiredDailyReductionToman: Long,
    val willStayWithinBudget: Boolean,
    val stayWithinBudgetProbabilityPercent: Int,
    val projectedUtilizationPercent: Int,
    val estimatedExhaustionDayOfMonth: Int?,
    val verdict: RemainingMonthForecastVerdict,
    val summaryHeadlineFa: String,
    val historicalComparisonInsightFa: String,
    val actionableRecommendationsFa: List<String>,
    val categoryVelocityDrivers: List<CategoryVelocityForecastItem>,
    val dailyTrajectoryPoints: List<DailyBudgetTrajectoryPoint>
)

data class GeminiRemainingMonthForecastInsight(
    val willStayWithinBudget: Boolean,
    val verdictHeadlineFa: String,
    val historicalPatternAnalysisFa: String,
    val remainingDaysForecastFa: String,
    val recommendedDailyCapToman: Long,
    val topRiskCategoryFa: String,
    val actionableAdjustmentStepsFa: List<String>,
    val confidenceBadgeFa: String,
    val generatedDateJalali: String
)

sealed interface GeminiBudgetForecastUiState {
    data object Idle : GeminiBudgetForecastUiState
    data object Loading : GeminiBudgetForecastUiState
    data class Success(val insight: GeminiRemainingMonthForecastInsight) : GeminiBudgetForecastUiState
    data class Error(val messageFa: String) : GeminiBudgetForecastUiState
}

/**
 * AI-driven & statistical forecasting engine that analyzes historical spending patterns
 * (past months' category budgets, historical payment milestone aggregates, recurring monthly bills,
 * and current month daily burn velocity) to predict whether the user will stay within their
 * monthly budget for the remaining days of the current Persian (Jalali) month.
 */
object AiRemainingMonthBudgetForecastEngine {

    fun analyzeRemainingMonthForecast(
        budgetCategories: List<BudgetCategoryEntity>,
        recurringBills: List<RecurringBillEntity> = emptyList(),
        historicalMilestoneExpenses: List<MonthlyMilestoneExpenseAggregate> = emptyList(),
        installments: List<InstallmentEntity> = emptyList(),
        obligations: List<ObligationEntity> = emptyList(),
        monthlyIncomeToman: Long = 0L,
        livingExpensePercent: Int = 50,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        targetYear: Int? = null,
        targetMonth: Int? = null
    ): AiRemainingMonthBudgetForecastReport {
        val parsedToday = JalaliCalendarEngine.parseJalali(todayJalali)
        val activeYear = targetYear ?: parsedToday.year
        val activeMonth = targetMonth ?: parsedToday.month
        val yearMonthKey = "%04d/%02d".format(java.util.Locale.US, activeYear, activeMonth)
        val monthTitleFa = "${JalaliCalendarEngine.getMonthName(activeMonth)} ${
            PersianCurrencyEngine.toPersianDigits(activeYear.toString())
        }"

        val totalDaysInMonth = JalaliCalendarEngine.getJalaliMonthLength(activeYear, activeMonth)
        val isCurrentMonth = (activeYear == parsedToday.year && activeMonth == parsedToday.month)
        val isPastMonth = (activeYear < parsedToday.year) ||
            (activeYear == parsedToday.year && activeMonth < parsedToday.month)

        val elapsedDays = when {
            isCurrentMonth -> parsedToday.day.coerceIn(1, totalDaysInMonth)
            isPastMonth -> totalDaysInMonth
            else -> 1
        }
        val remainingDays = (totalDaysInMonth - elapsedDays).coerceAtLeast(0)

        // 1. Current month categories & budget limit
        val currentMonthCategories = budgetCategories.filter {
            it.yearMonthJalali.trim() == yearMonthKey
        }
        val categoryLimitSum = currentMonthCategories.sumOf { it.monthlyLimitToman.coerceAtLeast(0L) }
        val variableSpentSoFar = currentMonthCategories.sumOf { it.actualSpentToman.coerceAtLeast(0L) }

        // 2. Recurring bills impact for the current month
        val activeAutoDeductBills = recurringBills.filter { it.isActive && it.autoDeductFromBudget }
        val autoDeductedRecurringBillsToman = activeAutoDeductBills.sumOf { bill ->
            bill.monthlyEquivalentToman
        }
        val upcomingBillsRemainingDaysToman = activeAutoDeductBills
            .filter { bill ->
                bill.lastPaidYearMonthJalali.trim() != yearMonthKey && bill.dueDayOfMonth > elapsedDays
            }
            .sumOf { bill ->
                bill.monthlyEquivalentToman
            }

        val billsAlreadyIncurredToman = (autoDeductedRecurringBillsToman - upcomingBillsRemainingDaysToman)
            .coerceAtLeast(0L)

        // 3. Upcoming debt installments due in the remaining days of the current month
        val debtObIds = obligations
            .filter { !it.categoryEnum.isReceivable }
            .map { it.id }
            .toSet()
        val upcomingInstallmentsRemainingDaysToman = installments
            .filter { inst ->
                (debtObIds.isEmpty() || inst.obligationId in debtObIds) &&
                    inst.statusEnum != InstallmentStatus.PAID &&
                    inst.remainingToman > 0L &&
                    JalaliCalendarEngine.isInJalaliMonth(inst.dueDateJalali, activeYear, activeMonth) &&
                    JalaliCalendarEngine.parseJalali(inst.dueDateJalali).day > elapsedDays
            }
            .sumOf { it.remainingToman }

        // Determine effective monthly budget ceiling
        val fallbackIncomeBudget = if (monthlyIncomeToman > 0L) {
            (monthlyIncomeToman * livingExpensePercent.coerceIn(15, 90).toLong()) / 100L
        } else {
            25_000_000L
        }
        val monthlyBudgetLimitToman = when {
            categoryLimitSum > 0L -> categoryLimitSum + autoDeductedRecurringBillsToman
            autoDeductedRecurringBillsToman > 0L -> max(fallbackIncomeBudget, autoDeductedRecurringBillsToman * 2L)
            else -> fallbackIncomeBudget
        }.coerceAtLeast(1_000_000L)

        // Total spent/incurred up to today
        val totalSpentSoFarToman = variableSpentSoFar + billsAlreadyIncurredToman

        // 4. Analyze Historical Spending Patterns across prior months
        val historicalCategoriesByMonth = budgetCategories
            .filter { it.yearMonthJalali.trim() != yearMonthKey && it.yearMonthJalali.trim() < yearMonthKey }
            .groupBy { it.yearMonthJalali.trim() }
            .toSortedMap()

        val historicalMonthlyTotals = mutableListOf<Long>()
        historicalCategoriesByMonth.values.forEach { monthCats ->
            val monthSpent = monthCats.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
            if (monthSpent > 0L) {
                historicalMonthlyTotals.add(monthSpent + autoDeductedRecurringBillsToman)
            }
        }

        // Supplement with historical milestone expense aggregates if category history is sparse
        historicalMilestoneExpenses
            .filter { it.yearMonth.trim() < yearMonthKey && it.totalAmountToman > 0L }
            .sortedBy { it.yearMonth }
            .forEach { agg ->
                if (historicalCategoriesByMonth[agg.yearMonth.trim()] == null) {
                    historicalMonthlyTotals.add(agg.totalAmountToman)
                }
            }

        val historicalMonthsAnalyzedCount = historicalMonthlyTotals.size
        val historicalAvgMonthlySpendToman = if (historicalMonthlyTotals.isNotEmpty()) {
            historicalMonthlyTotals.average().roundToLong()
        } else {
            // Baseline estimate when user is in their first month of tracking
            ((totalSpentSoFarToman.toDouble() / elapsedDays.coerceAtLeast(1)) * totalDaysInMonth.toDouble())
                .roundToLong()
                .coerceAtLeast(monthlyBudgetLimitToman * 75 / 100)
        }
        val historicalAvgDailyBurnRateToman = (historicalAvgMonthlySpendToman.toDouble() / totalDaysInMonth.toDouble())
            .roundToLong()
            .coerceAtLeast(1L)

        // Calculate historical month-over-month trend slope (%)
        val historicalTrendSlopePercent = if (historicalMonthlyTotals.size >= 2) {
            val firstAvg = historicalMonthlyTotals.take(historicalMonthlyTotals.size / 2).average().coerceAtLeast(1.0)
            val secondAvg = historicalMonthlyTotals.takeLast(historicalMonthlyTotals.size / 2).average()
            (((secondAvg - firstAvg) / firstAvg) * 100.0).roundToInt().coerceIn(-60, 120)
        } else {
            0
        }

        // 5. Current daily burn velocity & Bayesian / Holt blended remaining-days projection
        val currentVariableDailyBurnRate = (variableSpentSoFar.toDouble() / elapsedDays.coerceAtLeast(1).toDouble())
        val currentTotalDailyBurnRateToman = (totalSpentSoFarToman.toDouble() / elapsedDays.coerceAtLeast(1).toDouble())
            .roundToLong()

        // Weight given to current month observed velocity increases as more days of the month elapse
        val monthProgressFraction = (elapsedDays.toDouble() / totalDaysInMonth.toDouble()).coerceIn(0.08, 1.0)
        val observedVelocityWeight = if (historicalMonthlyTotals.isNotEmpty()) {
            (0.45 + 0.45 * monthProgressFraction).coerceIn(0.45, 0.90)
        } else {
            0.88
        }
        val historicalPriorWeight = 1.0 - observedVelocityWeight

        val historicalVariableDailyPrior = max(
            0.0,
            (historicalAvgMonthlySpendToman - autoDeductedRecurringBillsToman).toDouble() / totalDaysInMonth.toDouble()
        )
        val trendMultiplier = (1.0 + (historicalTrendSlopePercent.coerceIn(-25, 35) / 100.0) * 0.25)

        val blendedVariableDailyBurn = (currentVariableDailyBurnRate * observedVelocityWeight) +
            (historicalVariableDailyPrior * trendMultiplier * historicalPriorWeight)

        val projectedVariableRemainingSpend = (blendedVariableDailyBurn * remainingDays.toDouble())
            .roundToLong()
            .coerceAtLeast(0L)

        val projectedRemainingDaysSpendToman = if (remainingDays > 0) {
            projectedVariableRemainingSpend + upcomingBillsRemainingDaysToman
        } else {
            0L
        }

        val blendedProjectedDailyBurnRateToman = if (remainingDays > 0) {
            (projectedRemainingDaysSpendToman.toDouble() / remainingDays.toDouble()).roundToLong()
        } else {
            currentTotalDailyBurnRateToman
        }

        val projectedEndOfMonthTotalSpendToman = totalSpentSoFarToman + projectedRemainingDaysSpendToman
        val remainingBudgetForRestOfMonthToman = (monthlyBudgetLimitToman - totalSpentSoFarToman).coerceAtLeast(0L)
        val projectedVarianceToman = monthlyBudgetLimitToman - projectedEndOfMonthTotalSpendToman

        val safeDailyAllowanceRemainingDaysToman = if (remainingDays > 0) {
            remainingBudgetForRestOfMonthToman / remainingDays.toLong()
        } else {
            remainingBudgetForRestOfMonthToman
        }

        val requiredDailyReductionToman = if (remainingDays > 0 && projectedEndOfMonthTotalSpendToman > monthlyBudgetLimitToman) {
            (blendedProjectedDailyBurnRateToman - safeDailyAllowanceRemainingDaysToman).coerceAtLeast(0L)
        } else {
            0L
        }

        val willStayWithinBudget = projectedEndOfMonthTotalSpendToman <= monthlyBudgetLimitToman
        val projectedUtilizationPercent = ((projectedEndOfMonthTotalSpendToman.toDouble() / monthlyBudgetLimitToman.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 999)

        // 6. Calibrated Probability of Staying Within Budget for Remaining Days
        val marginRatio = projectedVarianceToman.toDouble() / monthlyBudgetLimitToman.toDouble()
        val burnVsSafeRatio = if (safeDailyAllowanceRemainingDaysToman > 0L) {
            blendedProjectedDailyBurnRateToman.toDouble() / safeDailyAllowanceRemainingDaysToman.toDouble()
        } else if (totalSpentSoFarToman > monthlyBudgetLimitToman) {
            2.2
        } else {
            1.0
        }
        val logit = (marginRatio * 7.5) - ((burnVsSafeRatio - 0.92) * 2.4) + (monthProgressFraction * 0.45)
        val rawProb = (1.0 / (1.0 + exp(-logit.coerceIn(-12.0, 12.0))))
        val stayWithinBudgetProbabilityPercent = when {
            totalSpentSoFarToman > monthlyBudgetLimitToman -> (rawProb * 100.0).roundToInt().coerceIn(3, 18)
            willStayWithinBudget && projectedUtilizationPercent <= 85 -> (rawProb * 100.0).roundToInt().coerceIn(76, 98)
            willStayWithinBudget -> (rawProb * 100.0).roundToInt().coerceIn(55, 84)
            else -> (rawProb * 100.0).roundToInt().coerceIn(10, 48)
        }

        // 7. Estimate day of month when budget ceiling will be exhausted if overspending
        val estimatedExhaustionDayOfMonth: Int? = when {
            totalSpentSoFarToman >= monthlyBudgetLimitToman -> {
                val dailyRate = currentTotalDailyBurnRateToman.coerceAtLeast(1L)
                (monthlyBudgetLimitToman.toDouble() / dailyRate.toDouble()).roundToInt().coerceIn(1, elapsedDays)
            }
            projectedEndOfMonthTotalSpendToman > monthlyBudgetLimitToman && blendedProjectedDailyBurnRateToman > 0L -> {
                val daysUntilExhausted = (remainingBudgetForRestOfMonthToman.toDouble() / blendedProjectedDailyBurnRateToman.toDouble())
                    .roundToInt()
                (elapsedDays + daysUntilExhausted).coerceIn(elapsedDays + 1, totalDaysInMonth)
            }
            else -> null
        }

        // 8. Determine Forecast Verdict
        val verdict = when {
            !willStayWithinBudget || totalSpentSoFarToman > monthlyBudgetLimitToman ->
                RemainingMonthForecastVerdict.PROJECTED_OVERSPEND
            projectedUtilizationPercent >= 90 || stayWithinBudgetProbabilityPercent < 65 ->
                RemainingMonthForecastVerdict.AT_RISK_TIGHT_BUFFER
            else ->
                RemainingMonthForecastVerdict.STAY_WITHIN_BUDGET
        }

        // 9. Category-level historical velocity comparison
        val historicalByIconKey = budgetCategories
            .filter { it.yearMonthJalali.trim() < yearMonthKey }
            .groupBy { it.iconKeyEnum }
            .mapValues { (_, list) ->
                list.map { it.actualSpentToman }.average().roundToLong()
            }

        val categoryVelocityDrivers = currentMonthCategories.map { cat ->
            val iconKey = cat.iconKeyEnum
            val histAvg = historicalByIconKey[iconKey]
                ?: (cat.monthlyLimitToman * 82 / 100).coerceAtLeast(1L)
            val catDailyBurn = (cat.actualSpentToman.toDouble() / elapsedDays.coerceAtLeast(1).toDouble())
            val catHistDaily = (histAvg.toDouble() / totalDaysInMonth.toDouble())
            val catBlendedDaily = (catDailyBurn * observedVelocityWeight) + (catHistDaily * historicalPriorWeight)
            val catProjectedTotal = cat.actualSpentToman + (catBlendedDaily * remainingDays.toDouble()).roundToLong()
            val limitSafe = cat.monthlyLimitToman.coerceAtLeast(1L)
            val catUtilPct = ((catProjectedTotal.toDouble() / limitSafe.toDouble()) * 100.0).roundToInt().coerceIn(0, 999)
            val vsHistPct = if (histAvg > 0L) {
                (((catProjectedTotal - histAvg).toDouble() / histAvg.toDouble()) * 100.0).roundToInt().coerceIn(-95, 300)
            } else {
                0
            }

            CategoryVelocityForecastItem(
                categoryNameFa = cat.name.ifBlank { iconKey.defaultNameFa },
                iconKey = iconKey,
                colorHex = iconKey.colorHex,
                monthlyLimitToman = cat.monthlyLimitToman,
                currentSpentToman = cat.actualSpentToman,
                historicalMonthlyAvgToman = histAvg,
                currentDailyBurnToman = catDailyBurn.roundToLong(),
                projectedEndOfMonthToman = catProjectedTotal,
                projectedUtilizationPercent = catUtilPct,
                vsHistoricalDeltaPercent = vsHistPct,
                isProjectedOverLimit = cat.monthlyLimitToman > 0L && catProjectedTotal > cat.monthlyLimitToman
            )
        }.sortedWith(
            compareByDescending<CategoryVelocityForecastItem> { it.isProjectedOverLimit }
                .thenByDescending { it.projectedUtilizationPercent }
                .thenByDescending { it.projectedEndOfMonthToman }
        )

        // 10. Build Day-by-Day Cumulative Trajectory Points (Day 1 .. totalDaysInMonth)
        val dailyTrajectoryPoints = (1..totalDaysInMonth).map { day ->
            val isElapsed = day <= elapsedDays
            val actualCum = if (isElapsed) {
                if (day == elapsedDays) {
                    totalSpentSoFarToman
                } else {
                    // Smooth deterministic cumulative curve leading to today's actual spend
                    val progress = day.toDouble() / elapsedDays.coerceAtLeast(1).toDouble()
                    (totalSpentSoFarToman.toDouble() * progress).roundToLong()
                }
            } else {
                null
            }

            val projectedCum = if (isElapsed) {
                actualCum ?: 0L
            } else {
                val remStep = day - elapsedDays
                totalSpentSoFarToman + (blendedProjectedDailyBurnRateToman * remStep)
            }

            val histCum = (historicalAvgDailyBurnRateToman * day).coerceAtLeast(0L)

            DailyBudgetTrajectoryPoint(
                dayOfMonth = day,
                isElapsedDay = isElapsed,
                isToday = (day == elapsedDays),
                actualCumulativeToman = actualCum,
                projectedCumulativeToman = projectedCum,
                historicalPaceCumulativeToman = histCum,
                budgetCeilingLineToman = monthlyBudgetLimitToman
            )
        }

        // 11. Build Persian headlines & recommendations
        val remDaysFa = PersianCurrencyEngine.toPersianDigits(remainingDays.toString())
        val probFa = PersianCurrencyEngine.toPersianDigits(stayWithinBudgetProbabilityPercent.toString())
        val summaryHeadlineFa = when (verdict) {
            RemainingMonthForecastVerdict.STAY_WITHIN_BUDGET -> {
                val surplusStr = PersianCurrencyEngine.formatNumberWithCommas(projectedVarianceToman.coerceAtLeast(0L), true)
                "با ادامه روند فعلی در $remDaysFa روز باقیمانده، با احتمال $probFa٪ در سقف بودجه می‌مانید و حدود $surplusStr تومان ذخیره پایان ماه خواهید داشت."
            }
            RemainingMonthForecastVerdict.AT_RISK_TIGHT_BUFFER -> {
                val safeStr = PersianCurrencyEngine.formatNumberWithCommas(safeDailyAllowanceRemainingDaysToman, true)
                "مصرف ماه جاری نزدیک به سقف بودجه است؛ برای عبور امن از $remDaysFa روز باقیمانده، مخارج روزانه را حداکثر روی $safeStr تومان نگه دارید."
            }
            RemainingMonthForecastVerdict.PROJECTED_OVERSPEND -> {
                val deficitStr = PersianCurrencyEngine.formatNumberWithCommas(abs(projectedVarianceToman), true)
                val exhaustText = if (estimatedExhaustionDayOfMonth != null) {
                    " (تخلیه کامل سقف بودجه در روز ${PersianCurrencyEngine.toPersianDigits(estimatedExhaustionDayOfMonth.toString())} ماه)"
                } else ""
                "هشدار: با سرعت خرج‌کرد فعلی، در پایان ماه حدود $deficitStr تومان از سقف بودجه عبور خواهید کرد$exhaustText."
            }
        }

        val burnDiffVsHistPct = if (historicalAvgDailyBurnRateToman > 0L) {
            (((currentTotalDailyBurnRateToman - historicalAvgDailyBurnRateToman).toDouble() /
                historicalAvgDailyBurnRateToman.toDouble()) * 100.0).roundToInt().coerceIn(-90, 250)
        } else {
            0
        }
        val historicalComparisonInsightFa = when {
            burnDiffVsHistPct > 12 ->
                "نرخ مصرف روزانه این ماه ${PersianCurrencyEngine.toPersianDigits(burnDiffVsHistPct.toString())}٪ سریع‌تر از میانگین تاریخی ماه‌های گذشته شماست."
            burnDiffVsHistPct < -10 ->
                "نرخ مصرف روزانه این ماه ${PersianCurrencyEngine.toPersianDigits(abs(burnDiffVsHistPct).toString())}٪ کم‌شتاب‌تر و بهینه‌تر از الگوی تاریخی ماه‌های قبل است."
            else ->
                "شتاب خرج‌کرد روزانه این ماه هم‌راستا با الگوی تاریخی ماه‌های گذشته شما در حرکت است."
        }

        val recommendations = buildActionableRecommendations(
            verdict = verdict,
            remainingDays = remainingDays,
            safeDailyAllowanceToman = safeDailyAllowanceRemainingDaysToman,
            requiredDailyReductionToman = requiredDailyReductionToman,
            upcomingBillsRemainingToman = upcomingBillsRemainingDaysToman,
            upcomingInstallmentsRemainingToman = upcomingInstallmentsRemainingDaysToman,
            topOverLimitCategory = categoryVelocityDrivers.firstOrNull { it.isProjectedOverLimit }
                ?: categoryVelocityDrivers.firstOrNull()
        )

        return AiRemainingMonthBudgetForecastReport(
            todayJalali = todayJalali,
            yearMonthJalali = yearMonthKey,
            monthTitleFa = monthTitleFa,
            elapsedDays = elapsedDays,
            remainingDays = remainingDays,
            totalDaysInMonth = totalDaysInMonth,
            monthlyBudgetLimitToman = monthlyBudgetLimitToman,
            variableSpentSoFarToman = variableSpentSoFar,
            autoDeductedRecurringBillsToman = autoDeductedRecurringBillsToman,
            upcomingBillsRemainingDaysToman = upcomingBillsRemainingDaysToman,
            upcomingInstallmentsRemainingDaysToman = upcomingInstallmentsRemainingDaysToman,
            totalSpentSoFarToman = totalSpentSoFarToman,
            remainingBudgetForRestOfMonthToman = remainingBudgetForRestOfMonthToman,
            currentDailyBurnRateToman = currentTotalDailyBurnRateToman,
            historicalAvgDailyBurnRateToman = historicalAvgDailyBurnRateToman,
            historicalAvgMonthlySpendToman = historicalAvgMonthlySpendToman,
            historicalMonthsAnalyzedCount = historicalMonthsAnalyzedCount,
            historicalTrendSlopePercent = historicalTrendSlopePercent,
            blendedProjectedDailyBurnRateToman = blendedProjectedDailyBurnRateToman,
            projectedRemainingDaysSpendToman = projectedRemainingDaysSpendToman,
            projectedEndOfMonthTotalSpendToman = projectedEndOfMonthTotalSpendToman,
            projectedVarianceToman = projectedVarianceToman,
            safeDailyAllowanceRemainingDaysToman = safeDailyAllowanceRemainingDaysToman,
            requiredDailyReductionToman = requiredDailyReductionToman,
            willStayWithinBudget = willStayWithinBudget,
            stayWithinBudgetProbabilityPercent = stayWithinBudgetProbabilityPercent,
            projectedUtilizationPercent = projectedUtilizationPercent,
            estimatedExhaustionDayOfMonth = estimatedExhaustionDayOfMonth,
            verdict = verdict,
            summaryHeadlineFa = summaryHeadlineFa,
            historicalComparisonInsightFa = historicalComparisonInsightFa,
            actionableRecommendationsFa = recommendations,
            categoryVelocityDrivers = categoryVelocityDrivers,
            dailyTrajectoryPoints = dailyTrajectoryPoints
        )
    }

    private fun buildActionableRecommendations(
        verdict: RemainingMonthForecastVerdict,
        remainingDays: Int,
        safeDailyAllowanceToman: Long,
        requiredDailyReductionToman: Long,
        upcomingBillsRemainingToman: Long,
        upcomingInstallmentsRemainingToman: Long,
        topOverLimitCategory: CategoryVelocityForecastItem?
    ): List<String> {
        val tips = mutableListOf<String>()
        val remDaysFa = PersianCurrencyEngine.toPersianDigits(remainingDays.toString())
        val safeStr = PersianCurrencyEngine.formatNumberWithCommas(safeDailyAllowanceToman, true)

        if (remainingDays > 0) {
            when (verdict) {
                RemainingMonthForecastVerdict.PROJECTED_OVERSPEND -> {
                    val redStr = PersianCurrencyEngine.formatNumberWithCommas(requiredDailyReductionToman, true)
                    tips.add(
                        "برای جلوگیری از کسری بودجه در $remDaysFa روز باقیمانده، لازم است مخارج روزانه خود را روزانه $redStr تومان کاهش دهید (سقف مجاز روزانه: $safeStr تومان)."
                    )
                }
                RemainingMonthForecastVerdict.AT_RISK_TIGHT_BUFFER -> {
                    tips.add(
                        "در $remDaysFa روز پایانی ماه، سقف خرج روزانه متغیر را روی حداکثر $safeStr تومان قفل کنید تا حاشیه امن بودجه حفظ شود."
                    )
                }
                RemainingMonthForecastVerdict.STAY_WITHIN_BUDGET -> {
                    tips.add(
                        "سقف مجاز خرج روزانه شما برای $remDaysFa روز باقیمانده $safeStr تومان است؛ حفظ مصرف فعلی باعث ایجاد ذخیره مازاد در پایان ماه می‌شود."
                    )
                }
            }
        }

        if (topOverLimitCategory != null) {
            val catProjPct = PersianCurrencyEngine.toPersianDigits(topOverLimitCategory.projectedUtilizationPercent.toString())
            if (topOverLimitCategory.isProjectedOverLimit) {
                tips.add(
                    "سرفصل «${topOverLimitCategory.categoryNameFa}» با پیش‌بینی مصرف $catProjPct٪ از سقف خود، اصلی‌ترین محرک فشار بر بودجه این ماه است."
                )
            } else {
                tips.add(
                    "بیشترین سهم مصرف ماه جاری مربوط به دسته «${topOverLimitCategory.categoryNameFa}» ($catProjPct٪ سقف دسته) است."
                )
            }
        }

        if (upcomingBillsRemainingToman > 0L || upcomingInstallmentsRemainingToman > 0L) {
            val committedTotal = upcomingBillsRemainingToman + upcomingInstallmentsRemainingToman
            val committedStr = PersianCurrencyEngine.formatNumberWithCommas(committedTotal, true)
            tips.add(
                "مبلغ $committedStr تومان تعهد قطعی (قبوض دوره‌ای و اقساط سررسیددار) در روزهای باقیمانده این ماه پیش‌رو دارید که باید نقدینگی آن رزرو بماند."
            )
        }

        return tips.take(3)
    }

    fun buildGeminiPrompt(
        report: AiRemainingMonthBudgetForecastReport,
        currencyUnit: CurrencyUnit
    ): String {
        fun fmt(toman: Long): String = PersianCurrencyEngine.formatAmount(toman, currencyUnit)
        val categoriesSummary = if (report.categoryVelocityDrivers.isEmpty()) {
            "تفکیک دسته‌ای ثبت نشده است"
        } else {
            report.categoryVelocityDrivers.take(5).joinToString(" | ") { item ->
                "${item.categoryNameFa}: مصرف فعلی ${fmt(item.currentSpentToman)} از سقف ${fmt(item.monthlyLimitToman)} (پیش‌بینی پایان ماه: ${fmt(item.projectedEndOfMonthToman)} یعنی ${item.projectedUtilizationPercent}% سقف، تغییر نسبت به میانگین تاریخی: ${item.vsHistoricalDeltaPercent}%)"
            }
        }

        return buildString {
            appendLine("تو موتور هوش مصنوعی پیش‌بینی بودجه در اپلیکیشن مالی فارسی «ترازینو» هستی.")
            appendLine("وظیفه تو تحلیل الگوی مخارج تاریخی و سرعت مصرف روزانه کاربر در ماه جاری (${report.monthTitleFa}) است تا پیش‌بینی کنی آیا کاربر در ${report.remainingDays} روز باقیمانده از ماه جاری در محدوده سقف بودجه خود باقی می‌ماند یا خیر.")
            appendLine()
            appendLine("داده‌های کمی و تاریخی استخراج‌شده کاربر (واحد نمایش: ${currencyUnit.labelFa}):")
            appendLine("- تاریخ امروز: ${report.todayJalali} (${report.elapsedDays} روز سپری‌شده از ${report.totalDaysInMonth} روز ماه، ${report.remainingDays} روز باقیمانده)")
            appendLine("- سقف کل بودجه ماه جاری: ${fmt(report.monthlyBudgetLimitToman)}")
            appendLine("- کل هزینه ثبت‌شده تا امروز: ${fmt(report.totalSpentSoFarToman)} (مخارج متغیر دسته‌ها: ${fmt(report.variableSpentSoFarToman)} | قبوض ثابت دوره‌ای: ${fmt(report.autoDeductedRecurringBillsToman)})")
            appendLine("- بودجه باقیمانده برای ${report.remainingDays} روز پایانی ماه: ${fmt(report.remainingBudgetForRestOfMonthToman)}")
            appendLine("- نرخ مصرف روزانه فعلی در این ماه: ${fmt(report.currentDailyBurnRateToman)} در روز")
            appendLine("- میانگین تاریخی مصرف روزانه در ماه‌های گذشته: ${fmt(report.historicalAvgDailyBurnRateToman)} در روز (میانگین کل ماهانه تاریخی: ${fmt(report.historicalAvgMonthlySpendToman)})")
            appendLine("- سقف مجاز خرج روزانه برای ماندن در بودجه در روزهای باقیمانده: ${fmt(report.safeDailyAllowanceRemainingDaysToman)} در روز")
            appendLine("- پیش‌بینی آماری کل مخارج پایان ماه: ${fmt(report.projectedEndOfMonthTotalSpendToman)} (${report.projectedUtilizationPercent}% از سقف بودجه)")
            appendLine("- تراز پیش‌بینی‌شده پایان ماه (مثبت=ذخیره، منفی=کسری): ${fmt(report.projectedVarianceToman)}")
            appendLine("- قبوض دوره‌ای پرداخت‌نشده در روزهای باقیمانده ماه: ${fmt(report.upcomingBillsRemainingDaysToman)}")
            appendLine("- اقساط سررسیددار در روزهای باقیمانده ماه: ${fmt(report.upcomingInstallmentsRemainingDaysToman)}")
            appendLine("- وضعیت شتاب دسته‌های بودجه نسبت به الگوی تاریخی: $categoriesSummary")
            appendLine()
            appendLine("قواعد الزامی خروجی:")
            appendLine("1. تمام متن‌ها را به فارسی روان، دقیق و حرفه‌ای بنویس و به ارقام واقعی همین کاربر اشاره کن.")
            appendLine("2. صراحتاً مشخص کن آیا کاربر با روند فعلی تا پایان ماه در بودجه می‌ماند یا خیر و چه سقف خرج روزانه‌ای را برای ${report.remainingDays} روز باقیمانده رعایت کند.")
            appendLine("3. خروجی را دقیقاً مطابق اسکیمای JSON برگردان.")
        }
    }
}
