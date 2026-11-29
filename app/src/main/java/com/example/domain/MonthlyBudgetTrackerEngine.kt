package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import kotlin.math.roundToInt

/**
 * Utilization status tier for a monthly budget category or overall monthly budget.
 */
enum class BudgetCategoryStatus(val labelFa: String) {
    HEALTHY("در محدوده امن"),
    WARNING("نزدیک به سقف"),
    OVER_BUDGET("عبور از سقف")
}

/**
 * Filter chips supported on the Monthly Budget Categories screen.
 */
enum class BudgetCategoryFilter(val labelFa: String) {
    ALL("همه دسته‌ها"),
    OVER_BUDGET("عبور از سقف"),
    WARNING("نزدیک سقف"),
    HEALTHY("امن")
}

/**
 * Computed budget status for a single user-defined monthly budget category.
 */
data class BudgetCategoryProgressItem(
    val entity: BudgetCategoryEntity,
    val limitToman: Long,
    val spentToman: Long,
    val remainingToman: Long,
    val overspentToman: Long,
    val utilizationPercent: Int,
    val progressBarFraction: Float,
    val status: BudgetCategoryStatus
)

/**
 * Aggregated monthly budget overview for a selected Persian (Jalali) year & month.
 */
data class MonthlyBudgetSummaryReport(
    val year: Int,
    val month: Int,
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val allItems: List<BudgetCategoryProgressItem>,
    val filteredItems: List<BudgetCategoryProgressItem>,
    val totalLimitToman: Long,
    val totalSpentToman: Long,
    val totalRemainingToman: Long,
    val totalOverspentToman: Long,
    val overallUtilizationPercent: Int,
    val overallProgressFraction: Float,
    val overallStatus: BudgetCategoryStatus,
    val overBudgetCount: Int,
    val warningCount: Int,
    val healthyCount: Int
)

/**
 * Validation result for creating/editing a monthly budget category.
 */
data class BudgetCategoryValidationResult(
    val isValid: Boolean,
    val errorMessageFa: String? = null
)

/**
 * Pure domain calculation engine powering the Monthly Budget Categories & Spending Tracker screen.
 */
object MonthlyBudgetTrackerEngine {

    const val WARNING_THRESHOLD_PERCENT = 80
    const val MAX_BUDGET_LIMIT_TOMAN = 50_000_000_000L

    fun evaluateCategory(entity: BudgetCategoryEntity): BudgetCategoryProgressItem {
        val limit = entity.monthlyLimitToman.coerceAtLeast(1L)
        val spent = entity.actualSpentToman.coerceAtLeast(0L)
        val remaining = (limit - spent).coerceAtLeast(0L)
        val overspent = (spent - limit).coerceAtLeast(0L)
        val utilizationPct = ((spent.toDouble() / limit.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 999)
        val progressFraction = (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
        val status = when {
            spent > limit -> BudgetCategoryStatus.OVER_BUDGET
            utilizationPct >= WARNING_THRESHOLD_PERCENT -> BudgetCategoryStatus.WARNING
            else -> BudgetCategoryStatus.HEALTHY
        }

        return BudgetCategoryProgressItem(
            entity = entity,
            limitToman = limit,
            spentToman = spent,
            remainingToman = remaining,
            overspentToman = overspent,
            utilizationPercent = utilizationPct,
            progressBarFraction = progressFraction,
            status = status
        )
    }

    fun buildMonthlyReport(
        year: Int,
        month: Int,
        categories: List<BudgetCategoryEntity>,
        filter: BudgetCategoryFilter = BudgetCategoryFilter.ALL
    ): MonthlyBudgetSummaryReport {
        val (normY, normM) = JalaliCalendarEngine.shiftJalaliYearMonth(year, month, 0)
        val monthKey = JalaliCalendarEngine.formatMonthPrefix(normY, normM)

        val monthItems = categories
            .filter { normalizeMonthKey(it.yearMonthJalali) == monthKey }
            .map { evaluateCategory(it) }
            .sortedWith(
                compareByDescending<BudgetCategoryProgressItem> { it.status == BudgetCategoryStatus.OVER_BUDGET }
                    .thenByDescending { it.utilizationPercent }
                    .thenBy { it.entity.id }
            )

        val filtered = when (filter) {
            BudgetCategoryFilter.ALL -> monthItems
            BudgetCategoryFilter.OVER_BUDGET -> monthItems.filter { it.status == BudgetCategoryStatus.OVER_BUDGET }
            BudgetCategoryFilter.WARNING -> monthItems.filter { it.status == BudgetCategoryStatus.WARNING }
            BudgetCategoryFilter.HEALTHY -> monthItems.filter { it.status == BudgetCategoryStatus.HEALTHY }
        }

        val totalLimit = monthItems.sumOf { it.limitToman }
        val totalSpent = monthItems.sumOf { it.spentToman }
        val totalRemaining = (totalLimit - totalSpent).coerceAtLeast(0L)
        val totalOverspent = (totalSpent - totalLimit).coerceAtLeast(0L)

        val overallPct = if (totalLimit > 0L) {
            ((totalSpent.toDouble() / totalLimit.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 999)
        } else {
            0
        }
        val overallFrac = if (totalLimit > 0L) {
            (totalSpent.toFloat() / totalLimit.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val overallStatus = when {
            totalLimit > 0L && totalSpent > totalLimit -> BudgetCategoryStatus.OVER_BUDGET
            overallPct >= WARNING_THRESHOLD_PERCENT -> BudgetCategoryStatus.WARNING
            else -> BudgetCategoryStatus.HEALTHY
        }

        return MonthlyBudgetSummaryReport(
            year = normY,
            month = normM,
            yearMonthJalali = monthKey,
            monthTitleFa = JalaliCalendarEngine.formatJalaliMonthYear(normY, normM),
            allItems = monthItems,
            filteredItems = filtered,
            totalLimitToman = totalLimit,
            totalSpentToman = totalSpent,
            totalRemainingToman = totalRemaining,
            totalOverspentToman = totalOverspent,
            overallUtilizationPercent = overallPct,
            overallProgressFraction = overallFrac,
            overallStatus = overallStatus,
            overBudgetCount = monthItems.count { it.status == BudgetCategoryStatus.OVER_BUDGET },
            warningCount = monthItems.count { it.status == BudgetCategoryStatus.WARNING },
            healthyCount = monthItems.count { it.status == BudgetCategoryStatus.HEALTHY }
        )
    }

    fun validateCategoryInput(
        name: String,
        monthlyLimitToman: Long,
        actualSpentToman: Long
    ): BudgetCategoryValidationResult {
        if (name.trim().isEmpty()) {
            return BudgetCategoryValidationResult(false, "لطفاً نام دسته‌بندی بودجه را وارد کنید.")
        }
        if (monthlyLimitToman <= 0L) {
            return BudgetCategoryValidationResult(false, "سقف بودجه ماهانه باید بیشتر از صفر باشد.")
        }
        if (monthlyLimitToman > MAX_BUDGET_LIMIT_TOMAN) {
            return BudgetCategoryValidationResult(false, "مبلغ سقف بودجه بیش از حد مجاز است.")
        }
        if (actualSpentToman < 0L) {
            return BudgetCategoryValidationResult(false, "مبلغ هزینه‌شده نمی‌تواند منفی باشد.")
        }
        return BudgetCategoryValidationResult(true)
    }

    fun buildStarterTemplatesForMonth(
        yearMonthJalali: String,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): List<BudgetCategoryEntity> {
        return listOf(
            BudgetCategoryEntity(
                name = "مسکن و اجاره",
                iconKey = BudgetCategoryIconKey.HOUSING.name,
                colorHex = BudgetCategoryIconKey.HOUSING.colorHex,
                yearMonthJalali = yearMonthJalali,
                monthlyLimitToman = 15_000_000L,
                actualSpentToman = 0L,
                notes = "اجاره، شارژ و هزینه‌های منزل",
                createdAtJalali = todayJalali
            ),
            BudgetCategoryEntity(
                name = "خوراک و سوپرمارکت",
                iconKey = BudgetCategoryIconKey.FOOD.name,
                colorHex = BudgetCategoryIconKey.FOOD.colorHex,
                yearMonthJalali = yearMonthJalali,
                monthlyLimitToman = 8_000_000L,
                actualSpentToman = 0L,
                notes = "خواربار و خرید روزانه",
                createdAtJalali = todayJalali
            ),
            BudgetCategoryEntity(
                name = "حمل‌ونقل و سوخت",
                iconKey = BudgetCategoryIconKey.TRANSPORT.name,
                colorHex = BudgetCategoryIconKey.TRANSPORT.colorHex,
                yearMonthJalali = yearMonthJalali,
                monthlyLimitToman = 3_000_000L,
                actualSpentToman = 0L,
                notes = "رفت‌وآمد، تاکسی و بنزین",
                createdAtJalali = todayJalali
            ),
            BudgetCategoryEntity(
                name = "قبوض و اینترنت",
                iconKey = BudgetCategoryIconKey.UTILITIES.name,
                colorHex = BudgetCategoryIconKey.UTILITIES.colorHex,
                yearMonthJalali = yearMonthJalali,
                monthlyLimitToman = 2_000_000L,
                actualSpentToman = 0L,
                notes = "آب، برق، گاز و اینترنت",
                createdAtJalali = todayJalali
            )
        )
    }

    private fun normalizeMonthKey(raw: String): String {
        val cleaned = raw.trim().replace("-", "/")
        val parts = cleaned.split("/")
        if (parts.size < 2) return cleaned
        val y = parts[0].toIntOrNull() ?: return cleaned
        val m = parts[1].toIntOrNull() ?: return cleaned
        if (m !in 1..12) return cleaned
        return JalaliCalendarEngine.formatMonthPrefix(y, m)
    }
}
