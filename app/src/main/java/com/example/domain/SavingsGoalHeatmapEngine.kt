package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import kotlin.math.roundToInt

/**
 * 5-tier heat intensity classification for the Savings Goal Consistency Calendar Heatmap.
 * Visually distinguishes months where savings goals were consistently exceeded/met versus
 * months with moderate or lower saving activity.
 */
enum class SavingsHeatmapIntensityLevel(
    val levelIndex: Int,
    val labelFa: String,
    val shortLabelFa: String
) {
    INACTIVE_OR_UPCOMING(0, "بدون فعالیت / آتی", "خالی"),
    LOW_ACTIVITY(1, "فعالیت کم / افت پس‌انداز", "کم‌فعالیت"),
    MODERATE_ACTIVITY(2, "فعالیت متوسط (بخشی از هدف)", "متوسط"),
    GOAL_MET(3, "هدف پس‌انداز محقق‌شده", "محقق‌شده"),
    CONSISTENTLY_EXCEEDED(4, "فراتر از هدف (عملکرد ممتاز)", "ممتاز");

    val isGoalMet: Boolean
        get() = this == GOAL_MET || this == CONSISTENTLY_EXCEEDED

    val isLowerActivity: Boolean
        get() = this == LOW_ACTIVITY || this == MODERATE_ACTIVITY
}

/**
 * Filter chips allowing users to isolate consistently met months vs. lower-activity months
 * directly on the calendar heatmap grid.
 */
enum class SavingsHeatmapFilterMode(val labelFa: String) {
    ALL_MONTHS("همه ماه‌ها"),
    GOALS_MET_ONLY("اهداف محقق‌شده"),
    LOWER_ACTIVITY_ONLY("ماه‌های کم‌فعالیت")
}

/**
 * View mode toggling between a 4-season (4×3) Shamsi calendar grid for the selected year
 * and a multi-year (Years × 12 Months) comparison heatmap matrix.
 */
enum class SavingsHeatmapViewMode(val labelFa: String) {
    SEASONAL_CALENDAR("تقویم فصلی سال"),
    MULTI_YEAR_MATRIX("ماتریس چندساله")
}

/**
 * Single Persian calendar month cell in the Savings Goal Consistency Heatmap.
 */
data class SavingsHeatmapMonthCell(
    val year: Int,
    val month: Int, // 1..12
    val yearMonthKey: String,
    val monthNameFa: String,
    val shortMonthFa: String,
    val seasonIndex: Int, // 1..4
    val seasonTitleFa: String,
    val savingsToman: Long,
    val savingsTargetToman: Long,
    val totalSpendingToman: Long,
    val gapToTargetToman: Long,
    val goalAttainmentPercent: Int,
    val intensityLevel: SavingsHeatmapIntensityLevel,
    val heatScore: Float, // 0f..1f
    val isCurrentMonth: Boolean,
    val isFutureMonth: Boolean,
    val hasRecordedActivity: Boolean,
    val statusNoteFa: String
) {
    val metGoal: Boolean
        get() = intensityLevel.isGoalMet

    val isLowerActivity: Boolean
        get() = intensityLevel.isLowerActivity

    fun matchesFilter(filter: SavingsHeatmapFilterMode): Boolean = when (filter) {
        SavingsHeatmapFilterMode.ALL_MONTHS -> true
        SavingsHeatmapFilterMode.GOALS_MET_ONLY -> metGoal
        SavingsHeatmapFilterMode.LOWER_ACTIVITY_ONLY -> isLowerActivity
    }
}

/**
 * 3-month seasonal calendar row (بهار، تابستان، پاییز، زمستان).
 */
data class SavingsHeatmapSeasonRow(
    val seasonIndex: Int, // 1..4
    val titleFa: String,
    val months: List<SavingsHeatmapMonthCell>,
    val goalsMetCount: Int,
    val lowerActivityCount: Int,
    val evaluatedCount: Int,
    val averageAttainmentPercent: Int
)

/**
 * Single row in the multi-year calendar comparison matrix (1 Shamsi year × 12 months).
 */
data class SavingsHeatmapYearRow(
    val year: Int,
    val cells: List<SavingsHeatmapMonthCell>,
    val goalsMetCount: Int,
    val lowerActivityCount: Int,
    val evaluatedCount: Int,
    val consistencyRatePercent: Int
)

/**
 * Complete calendar-based savings goal heatmap report for a selected Shamsi year
 * plus a multi-year comparison matrix.
 */
data class SavingsGoalHeatmapReport(
    val selectedYear: Int,
    val availableYears: List<Int>,
    val monthCells: List<SavingsHeatmapMonthCell>,
    val seasonRows: List<SavingsHeatmapSeasonRow>,
    val multiYearRows: List<SavingsHeatmapYearRow>,
    val effectiveMonthlyTargetToman: Long,
    val goalsMetMonthsCount: Int,
    val exceededMonthsCount: Int,
    val moderateActivityMonthsCount: Int,
    val lowActivityMonthsCount: Int,
    val lowerActivityMonthsCount: Int,
    val inactiveOrUpcomingCount: Int,
    val evaluatedMonthsCount: Int,
    val consistencyRatePercent: Int,
    val currentMetStreakMonths: Int,
    val longestMetStreakMonths: Int,
    val totalYearSavedToman: Long,
    val totalYearTargetEvaluatedToman: Long,
    val strongestMonth: SavingsHeatmapMonthCell?,
    val lowestActivityMonth: SavingsHeatmapMonthCell?,
    val activeSavingsGoalsCount: Int,
    val achievedSavingsGoalsCount: Int,
    val headlineInsightFa: String,
    val hasAnyRecordedData: Boolean
)

/**
 * Pure-JVM domain engine that transforms Room financial & savings records into a
 * calendar-based heatmap comparing months where savings goals were consistently met
 * against months of lower activity across one or multiple Persian (Jalali) years.
 */
object SavingsGoalHeatmapEngine {

    private val SEASON_TITLES_FA = arrayOf("بهار", "تابستان", "پاییز", "زمستان")

    fun buildHeatmapReport(
        selectedYear: Int,
        budgetCategories: List<BudgetCategoryEntity>,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        recurringBills: List<RecurringBillEntity>,
        events: List<EventEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        monthlyIncomeToman: Long,
        monthlySavingsTargetToman: Long,
        currentMonthRecordedSavingsToman: Long,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): SavingsGoalHeatmapReport {
        val annualReport = AnnualFinancialDashboardEngine.buildAnnualReport(
            selectedYear = selectedYear,
            budgetCategories = budgetCategories,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            recurringBills = recurringBills,
            events = events,
            savingsGoals = savingsGoals,
            monthlyIncomeToman = monthlyIncomeToman,
            monthlySavingsTargetToman = monthlySavingsTargetToman,
            currentMonthRecordedSavingsToman = currentMonthRecordedSavingsToman,
            includeProjectedMonths = false,
            todayJalali = todayJalali
        )

        val monthCells = annualReport.monthlyPoints.map { point ->
            mapPointToHeatmapCell(point)
        }

        val seasonRows = (1..4).map { seasonIdx ->
            val startIdx = (seasonIdx - 1) * 3
            val slice = monthCells.subList(startIdx, (startIdx + 3).coerceAtMost(monthCells.size))
            val evaluated = slice.filter { it.hasRecordedActivity && !it.isFutureMonth }
            val metCount = evaluated.count { it.metGoal }
            val lowerCount = evaluated.count { it.isLowerActivity }
            val avgAttainment = if (evaluated.isNotEmpty()) {
                evaluated.map { it.goalAttainmentPercent }.average().roundToInt()
            } else {
                0
            }
            SavingsHeatmapSeasonRow(
                seasonIndex = seasonIdx,
                titleFa = SEASON_TITLES_FA[seasonIdx - 1],
                months = slice,
                goalsMetCount = metCount,
                lowerActivityCount = lowerCount,
                evaluatedCount = evaluated.size,
                averageAttainmentPercent = avgAttainment
            )
        }

        // Build multi-year calendar comparison strip (up to 3 consecutive years centered around selectedYear)
        val availableYears = annualReport.availableYears
        val multiYearSelection = selectMultiYearWindow(
            selectedYear = selectedYear,
            availableYears = availableYears
        )
        val multiYearRows = multiYearSelection.map { yr ->
            if (yr == selectedYear) {
                buildYearRow(yr, monthCells)
            } else {
                val yrAnnual = AnnualFinancialDashboardEngine.buildAnnualReport(
                    selectedYear = yr,
                    budgetCategories = budgetCategories,
                    obligations = obligations,
                    installments = installments,
                    counterparties = counterparties,
                    recurringBills = recurringBills,
                    events = events,
                    savingsGoals = savingsGoals,
                    monthlyIncomeToman = monthlyIncomeToman,
                    monthlySavingsTargetToman = monthlySavingsTargetToman,
                    currentMonthRecordedSavingsToman = currentMonthRecordedSavingsToman,
                    includeProjectedMonths = false,
                    todayJalali = todayJalali
                )
                val yrCells = yrAnnual.monthlyPoints.map { mapPointToHeatmapCell(it) }
                buildYearRow(yr, yrCells)
            }
        }

        val evaluatedCells = monthCells.filter { it.hasRecordedActivity && !it.isFutureMonth }
        val exceededCount = evaluatedCells.count { it.intensityLevel == SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED }
        val metOnlyCount = evaluatedCells.count { it.intensityLevel == SavingsHeatmapIntensityLevel.GOAL_MET }
        val goalsMetCount = exceededCount + metOnlyCount
        val moderateCount = evaluatedCells.count { it.intensityLevel == SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY }
        val lowCount = evaluatedCells.count { it.intensityLevel == SavingsHeatmapIntensityLevel.LOW_ACTIVITY }
        val lowerActivityCount = moderateCount + lowCount
        val inactiveOrUpcomingCount = monthCells.count { it.intensityLevel == SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING }

        val consistencyRate = if (evaluatedCells.isNotEmpty()) {
            ((goalsMetCount.toDouble() / evaluatedCells.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        val (currentStreak, longestStreak) = computeMetStreaks(monthCells)
        val totalSaved = evaluatedCells.sumOf { it.savingsToman.coerceAtLeast(0L) }
        val totalTargetEval = evaluatedCells.sumOf { it.savingsTargetToman.coerceAtLeast(0L) }

        val strongestMonth = evaluatedCells.maxWithOrNull(
            compareBy<SavingsHeatmapMonthCell> { it.goalAttainmentPercent }
                .thenBy { it.savingsToman }
        )
        val lowestActivityMonth = evaluatedCells
            .filter { it.isLowerActivity }
            .minWithOrNull(
                compareBy<SavingsHeatmapMonthCell> { it.goalAttainmentPercent }
                    .thenBy { it.savingsToman }
            )

        val achievedGoals = savingsGoals.count {
            it.targetAmountToman > 0L && it.savedAmountToman >= it.targetAmountToman
        }
        val activeGoals = (savingsGoals.size - achievedGoals).coerceAtLeast(0)

        val insight = buildHeadlineInsight(
            evaluatedCount = evaluatedCells.size,
            goalsMetCount = goalsMetCount,
            lowerActivityCount = lowerActivityCount,
            longestStreak = longestStreak,
            strongestMonth = strongestMonth,
            lowestActivityMonth = lowestActivityMonth
        )

        return SavingsGoalHeatmapReport(
            selectedYear = selectedYear,
            availableYears = availableYears,
            monthCells = monthCells,
            seasonRows = seasonRows,
            multiYearRows = multiYearRows,
            effectiveMonthlyTargetToman = annualReport.effectiveMonthlySavingsTargetToman,
            goalsMetMonthsCount = goalsMetCount,
            exceededMonthsCount = exceededCount,
            moderateActivityMonthsCount = moderateCount,
            lowActivityMonthsCount = lowCount,
            lowerActivityMonthsCount = lowerActivityCount,
            inactiveOrUpcomingCount = inactiveOrUpcomingCount,
            evaluatedMonthsCount = evaluatedCells.size,
            consistencyRatePercent = consistencyRate,
            currentMetStreakMonths = currentStreak,
            longestMetStreakMonths = longestStreak,
            totalYearSavedToman = totalSaved,
            totalYearTargetEvaluatedToman = totalTargetEval,
            strongestMonth = strongestMonth,
            lowestActivityMonth = lowestActivityMonth,
            activeSavingsGoalsCount = activeGoals,
            achievedSavingsGoalsCount = achievedGoals,
            headlineInsightFa = insight,
            hasAnyRecordedData = evaluatedCells.isNotEmpty()
        )
    }

    private fun mapPointToHeatmapCell(point: AnnualMonthFinancialPoint): SavingsHeatmapMonthCell {
        val seasonIdx = ((point.month - 1) / 3) + 1
        val seasonTitle = SEASON_TITLES_FA[(seasonIdx - 1).coerceIn(0, 3)]

        if (!point.hasRecordedActivity || point.isFutureProjected) {
            val note = if (point.isFutureProjected) {
                "ماه آتی تقویم — هنوز داده‌ای ثبت نشده است."
            } else {
                "در این ماه فعالیت پس‌انداز یا مخارج ثبت نشده است."
            }
            return SavingsHeatmapMonthCell(
                year = point.year,
                month = point.month,
                yearMonthKey = point.yearMonthKey,
                monthNameFa = point.monthNameFa,
                shortMonthFa = point.shortMonthFa,
                seasonIndex = seasonIdx,
                seasonTitleFa = seasonTitle,
                savingsToman = 0L,
                savingsTargetToman = point.savingsTargetToman,
                totalSpendingToman = 0L,
                gapToTargetToman = -point.savingsTargetToman,
                goalAttainmentPercent = 0,
                intensityLevel = SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING,
                heatScore = 0f,
                isCurrentMonth = point.isCurrentMonth,
                isFutureMonth = point.isFutureProjected,
                hasRecordedActivity = false,
                statusNoteFa = note
            )
        }

        val target = point.savingsTargetToman.coerceAtLeast(0L)
        val saved = point.savingsToman.coerceAtLeast(0L)
        val attainmentPct = when {
            target > 0L -> ((saved.toDouble() / target.toDouble()) * 100.0).roundToInt().coerceIn(0, 300)
            saved > 0L -> 100
            else -> 0
        }

        val level = when {
            target > 0L && attainmentPct >= 115 -> SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED
            target > 0L && attainmentPct >= 100 -> SavingsHeatmapIntensityLevel.GOAL_MET
            target == 0L && saved > 0L -> SavingsHeatmapIntensityLevel.GOAL_MET
            attainmentPct >= 50 -> SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY
            else -> SavingsHeatmapIntensityLevel.LOW_ACTIVITY
        }

        val heatScore = when (level) {
            SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING -> 0f
            SavingsHeatmapIntensityLevel.LOW_ACTIVITY -> 0.22f
            SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY -> 0.52f
            SavingsHeatmapIntensityLevel.GOAL_MET -> 0.80f
            SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED -> 1.0f
        }

        val statusNote = when (level) {
            SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED ->
                "عملکرد ممتاز! پس‌انداز این ماه فراتر از هدف ماهانه محقق شده است."
            SavingsHeatmapIntensityLevel.GOAL_MET ->
                "ثبات عالی؛ هدف پس‌انداز ماهانه به‌طور کامل محقق شده است."
            SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY ->
                "بخشی از هدف پس‌انداز تأمین شده اما با هدف ماهانه فاصله دارد."
            SavingsHeatmapIntensityLevel.LOW_ACTIVITY ->
                if (point.netCashflowToman < 0L) {
                    "فشار مخارج در این ماه باعث افت شدید فعالیت پس‌انداز شده است."
                } else {
                    "فعالیت پس‌انداز در این ماه کمتر از نصف هدف ماهانه بوده است."
                }
            SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING ->
                "بدون داده ثبت‌شده در این ماه."
        }

        return SavingsHeatmapMonthCell(
            year = point.year,
            month = point.month,
            yearMonthKey = point.yearMonthKey,
            monthNameFa = point.monthNameFa,
            shortMonthFa = point.shortMonthFa,
            seasonIndex = seasonIdx,
            seasonTitleFa = seasonTitle,
            savingsToman = saved,
            savingsTargetToman = target,
            totalSpendingToman = point.totalSpendingToman,
            gapToTargetToman = saved - target,
            goalAttainmentPercent = attainmentPct,
            intensityLevel = level,
            heatScore = heatScore,
            isCurrentMonth = point.isCurrentMonth,
            isFutureMonth = false,
            hasRecordedActivity = true,
            statusNoteFa = statusNote
        )
    }

    private fun buildYearRow(
        year: Int,
        cells: List<SavingsHeatmapMonthCell>
    ): SavingsHeatmapYearRow {
        val evaluated = cells.filter { it.hasRecordedActivity && !it.isFutureMonth }
        val met = evaluated.count { it.metGoal }
        val lower = evaluated.count { it.isLowerActivity }
        val rate = if (evaluated.isNotEmpty()) {
            ((met.toDouble() / evaluated.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        return SavingsHeatmapYearRow(
            year = year,
            cells = cells,
            goalsMetCount = met,
            lowerActivityCount = lower,
            evaluatedCount = evaluated.size,
            consistencyRatePercent = rate
        )
    }

    private fun selectMultiYearWindow(
        selectedYear: Int,
        availableYears: List<Int>
    ): List<Int> {
        if (availableYears.size <= 3) return availableYears.sortedDescending()
        val idx = availableYears.indexOf(selectedYear).coerceAtLeast(0)
        val start = (idx - 1).coerceIn(0, availableYears.size - 3)
        return availableYears.subList(start, start + 3).sortedDescending()
    }

    private fun computeMetStreaks(cells: List<SavingsHeatmapMonthCell>): Pair<Int, Int> {
        var longest = 0
        var running = 0
        val evaluated = cells.filter { it.hasRecordedActivity && !it.isFutureMonth }
        evaluated.forEach { cell ->
            if (cell.metGoal) {
                running++
                if (running > longest) longest = running
            } else {
                running = 0
            }
        }
        var current = 0
        for (i in evaluated.lastIndex downTo 0) {
            if (evaluated[i].metGoal) current++ else break
        }
        return current to longest
    }

    private fun buildHeadlineInsight(
        evaluatedCount: Int,
        goalsMetCount: Int,
        lowerActivityCount: Int,
        longestStreak: Int,
        strongestMonth: SavingsHeatmapMonthCell?,
        lowestActivityMonth: SavingsHeatmapMonthCell?
    ): String {
        if (evaluatedCount == 0) {
            return "هنوز داده‌ای برای نمایش نقشه حرارتی این سال ثبت نشده است. با ثبت بودجه ماهانه یا اهداف پس‌انداز، الگوهای ثبات شما شکل می‌گیرد."
        }
        if (lowerActivityCount == 0 && goalsMetCount > 0) {
            return "انضباط مالی بی‌نقص! در تمام $goalsMetCount ماه فعال این سال هدف پس‌انداز شما به‌طور پیوسته محقق شده است."
        }
        val strongPart = strongestMonth?.let { "قوی‌ترین ماه: ${it.monthNameFa}" } ?: ""
        val dipPart = lowestActivityMonth?.let { "کم‌فعالیت‌ترین ماه: ${it.monthNameFa}" } ?: ""
        val streakPart = if (longestStreak >= 2) " (بیشترین زنجیره پیوسته: $longestStreak ماه)" else ""
        return listOf(strongPart, dipPart)
            .filter { it.isNotBlank() }
            .joinToString(" • ") + streakPart
    }
}
