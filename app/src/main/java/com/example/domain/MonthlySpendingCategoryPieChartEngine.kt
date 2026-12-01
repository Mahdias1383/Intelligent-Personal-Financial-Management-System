package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.RecurringBillEntity
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Scope filter for the Monthly Spending Category Pie Chart.
 */
enum class SpendingPieScopeMode(val labelFa: String) {
    COMBINED_TOTAL("کل مخارج ماه"),
    VARIABLE_CATEGORIES_ONLY("مخارج دسته‌های بودجه"),
    RECURRING_BILLS_ONLY("قبوض و تعهدات ثابت")
}

/**
 * Classification of how strongly a category drives overall monthly spending.
 */
enum class ExpenseDriverSeverity(
    val badgeFa: String,
    val colorHex: Long
) {
    DOMINANT_DRIVER("محرک اصلی هزینه (۳۵٪+)", 0xFFD96B6B),
    MAJOR_DRIVER("محرک بزرگ (۲۰٪ تا ۳۵٪)", 0xFFDAB978),
    MODERATE_DRIVER("سهم متوسط (۱۰٪ تا ۲۰٪)", 0xFF4DA3B8),
    MINOR_DRIVER("سهم کم (زیر ۱۰٪)", 0xFF35B8AB)
}

/**
 * A single category slice in the dynamic monthly spending pie chart.
 */
data class SpendingCategoryPieSlice(
    val iconKey: BudgetCategoryIconKey,
    val categoryNameFa: String,
    val variableSpentToman: Long,
    val recurringBillSpentToman: Long,
    val totalSpentToman: Long,
    val budgetLimitToman: Long,
    val shareOfTotalSpendingFraction: Float,
    val shareOfTotalSpendingPercent: Int,
    val sharePercentExact: Double,
    val startAngleDegrees: Float,
    val sweepAngleDegrees: Float,
    val rank: Int,
    val isTopExpenseDriver: Boolean,
    val driverSeverity: ExpenseDriverSeverity,
    val colorHex: Long
)

/**
 * Complete analytical report for the Dynamic Monthly Spending by Category Pie Chart.
 */
data class MonthlySpendingCategoryPieChartReport(
    val year: Int,
    val month: Int,
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val scopeMode: SpendingPieScopeMode,
    val totalMonthlySpendingToman: Long,
    val totalVariableSpendingToman: Long,
    val totalRecurringBillsToman: Long,
    val slices: List<SpendingCategoryPieSlice>,
    val topExpenseDriver: SpendingCategoryPieSlice?,
    val secondExpenseDriver: SpendingCategoryPieSlice?,
    val topThreeDriversSharePercent: Int,
    val biggestDriversInsightFa: String
) {
    val hasSpendingData: Boolean
        get() = totalMonthlySpendingToman > 0L && slices.isNotEmpty()
}

/**
 * Pure domain engine that aggregates monthly spending by category (e.g., housing, food,
 * entertainment, transport, utilities, health, shopping) and computes exact 360-degree
 * pie chart angles, rankings, and biggest expense driver insights.
 */
object MonthlySpendingCategoryPieChartEngine {

    private data class CategoryAccumulator(
        val iconKey: BudgetCategoryIconKey,
        var customLabels: MutableList<String> = mutableListOf(),
        var variableSpentToman: Long = 0L,
        var recurringBillSpentToman: Long = 0L,
        var budgetLimitToman: Long = 0L,
        var customColorHex: Long? = null
    )

    fun buildPieChartReport(
        year: Int,
        month: Int,
        budgetCategories: List<BudgetCategoryEntity>,
        recurringBills: List<RecurringBillEntity> = emptyList(),
        scopeMode: SpendingPieScopeMode = SpendingPieScopeMode.COMBINED_TOTAL
    ): MonthlySpendingCategoryPieChartReport {
        val (normYear, normMonth) = JalaliCalendarEngine.shiftJalaliYearMonth(year, month, 0)
        val yearMonthKey = JalaliCalendarEngine.formatMonthPrefix(normYear, normMonth)
        val monthTitleFa = JalaliCalendarEngine.formatJalaliMonthYear(normYear, normMonth)

        val accumulators = LinkedHashMap<BudgetCategoryIconKey, CategoryAccumulator>()

        fun getOrCreate(key: BudgetCategoryIconKey): CategoryAccumulator {
            return accumulators.getOrPut(key) { CategoryAccumulator(iconKey = key) }
        }

        // 1. Aggregate variable spending & budget limits from BudgetCategoryEntity rows for this month
        val monthCategories = budgetCategories.filter { it.yearMonthJalali.trim() == yearMonthKey }
        for (cat in monthCategories) {
            val key = cat.iconKeyEnum
            val acc = getOrCreate(key)
            val cleanName = cat.name.trim()
            if (cleanName.isNotEmpty() && cleanName !in acc.customLabels) {
                acc.customLabels.add(cleanName)
            }
            acc.variableSpentToman += cat.actualSpentToman.coerceAtLeast(0L)
            acc.budgetLimitToman += cat.monthlyLimitToman.coerceAtLeast(0L)
            if (acc.customColorHex == null && cat.colorHex != 0L) {
                acc.customColorHex = cat.colorHex
            }
        }

        // 2. Aggregate active recurring monthly bills mapped to their corresponding expense category
        val activeBills = recurringBills.filter { it.isActive }
        for (bill in activeBills) {
            val key = bill.categoryEnum.defaultBudgetIconKey
            val acc = getOrCreate(key)
            acc.recurringBillSpentToman += bill.monthlyEquivalentToman.coerceAtLeast(0L)
        }

        val totalVariable = accumulators.values.sumOf { it.variableSpentToman }
        val totalRecurring = accumulators.values.sumOf { it.recurringBillSpentToman }

        // 3. Compute effective spending per category according to selected scopeMode
        val activeEntries = accumulators.values.mapNotNull { acc ->
            val effectiveSpent = when (scopeMode) {
                SpendingPieScopeMode.COMBINED_TOTAL ->
                    acc.variableSpentToman + acc.recurringBillSpentToman
                SpendingPieScopeMode.VARIABLE_CATEGORIES_ONLY ->
                    acc.variableSpentToman
                SpendingPieScopeMode.RECURRING_BILLS_ONLY ->
                    acc.recurringBillSpentToman
            }
            if (effectiveSpent <= 0L) return@mapNotNull null
            acc to effectiveSpent
        }.sortedByDescending { it.second }

        val grandTotalSpending = activeEntries.sumOf { it.second }

        if (grandTotalSpending <= 0L || activeEntries.isEmpty()) {
            return MonthlySpendingCategoryPieChartReport(
                year = normYear,
                month = normMonth,
                yearMonthJalali = yearMonthKey,
                monthTitleFa = monthTitleFa,
                scopeMode = scopeMode,
                totalMonthlySpendingToman = 0L,
                totalVariableSpendingToman = totalVariable,
                totalRecurringBillsToman = totalRecurring,
                slices = emptyList(),
                topExpenseDriver = null,
                secondExpenseDriver = null,
                topThreeDriversSharePercent = 0,
                biggestDriversInsightFa = "هنوز هزینه‌ای در دسته‌های این ماه ثبت نشده است. با ثبت هزینه در دسته‌های مسکن، خوراک یا تفریح، نمودار دایره‌ای محرک‌های هزینه رسم می‌شود."
            )
        }

        var runningAngle = -90f // Start at 12 o'clock
        val slices = ArrayList<SpendingCategoryPieSlice>(activeEntries.size)

        activeEntries.forEachIndexed { index, (acc, spent) ->
            val exactFraction = (spent.toDouble() / grandTotalSpending.toDouble()).toFloat().coerceIn(0f, 1f)
            val exactPercent = (spent.toDouble() / grandTotalSpending.toDouble()) * 100.0
            val roundedPercent = exactPercent.roundToInt().coerceIn(0, 100)
            val sweep = if (index == activeEntries.lastIndex) {
                (270f - runningAngle).coerceAtLeast(0f)
            } else {
                (exactFraction * 360f).coerceIn(0f, 360f)
            }

            val severity = when {
                exactPercent >= 35.0 -> ExpenseDriverSeverity.DOMINANT_DRIVER
                exactPercent >= 20.0 -> ExpenseDriverSeverity.MAJOR_DRIVER
                exactPercent >= 10.0 -> ExpenseDriverSeverity.MODERATE_DRIVER
                else -> ExpenseDriverSeverity.MINOR_DRIVER
            }

            val displayLabel = when {
                acc.customLabels.size == 1 -> acc.customLabels.first()
                else -> acc.iconKey.defaultNameFa
            }

            slices.add(
                SpendingCategoryPieSlice(
                    iconKey = acc.iconKey,
                    categoryNameFa = displayLabel,
                    variableSpentToman = acc.variableSpentToman,
                    recurringBillSpentToman = acc.recurringBillSpentToman,
                    totalSpentToman = spent,
                    budgetLimitToman = acc.budgetLimitToman,
                    shareOfTotalSpendingFraction = exactFraction,
                    shareOfTotalSpendingPercent = roundedPercent,
                    sharePercentExact = exactPercent,
                    startAngleDegrees = runningAngle,
                    sweepAngleDegrees = sweep,
                    rank = index + 1,
                    isTopExpenseDriver = index == 0,
                    driverSeverity = severity,
                    colorHex = acc.customColorHex ?: acc.iconKey.colorHex
                )
            )
            runningAngle += sweep
        }

        val topDriver = slices.firstOrNull()
        val secondDriver = slices.getOrNull(1)
        val topThreeSpent = slices.take(3).sumOf { it.totalSpentToman }
        val topThreePct = ((topThreeSpent.toDouble() / grandTotalSpending.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val insightFa = buildInsightText(
            topDriver = topDriver,
            secondDriver = secondDriver,
            topThreePct = topThreePct,
            totalSlices = slices.size
        )

        return MonthlySpendingCategoryPieChartReport(
            year = normYear,
            month = normMonth,
            yearMonthJalali = yearMonthKey,
            monthTitleFa = monthTitleFa,
            scopeMode = scopeMode,
            totalMonthlySpendingToman = grandTotalSpending,
            totalVariableSpendingToman = totalVariable,
            totalRecurringBillsToman = totalRecurring,
            slices = slices,
            topExpenseDriver = topDriver,
            secondExpenseDriver = secondDriver,
            topThreeDriversSharePercent = topThreePct,
            biggestDriversInsightFa = insightFa
        )
    }

    private fun buildInsightText(
        topDriver: SpendingCategoryPieSlice?,
        secondDriver: SpendingCategoryPieSlice?,
        topThreePct: Int,
        totalSlices: Int
    ): String {
        if (topDriver == null) return ""
        val topPctFa = PersianCurrencyEngine.toPersianDigits(
            String.format(Locale.US, "%.1f", topDriver.sharePercentExact)
        )
        return if (secondDriver != null) {
            val secondPctFa = PersianCurrencyEngine.toPersianDigits(
                String.format(Locale.US, "%.1f", secondDriver.sharePercentExact)
            )
            val top3Fa = PersianCurrencyEngine.toPersianDigits(topThreePct.toString())
            if (totalSlices >= 3) {
                "بزرگ‌ترین محرک هزینه شما «${topDriver.categoryNameFa}» با سهم $topPctFa٪ و پس از آن «${secondDriver.categoryNameFa}» با $secondPctFa٪ است (۳ دسته اول مجموعاً $top3Fa٪ کل مخارج ماه را تشکیل می‌دهند)."
            } else {
                "بزرگ‌ترین محرک هزینه شما «${topDriver.categoryNameFa}» با سهم $topPctFa٪ و پس از آن «${secondDriver.categoryNameFa}» با $secondPctFa٪ از کل مخارج ماه است."
            }
        } else {
            "«${topDriver.categoryNameFa}» تنها دسته فعال هزینه در این ماه است و ۱۰۰٪ مخارج ثبت‌شده را به خود اختصاص داده است."
        }
    }
}
