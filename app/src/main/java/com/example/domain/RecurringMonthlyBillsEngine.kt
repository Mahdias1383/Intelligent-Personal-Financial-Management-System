package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import kotlin.math.roundToInt

enum class RecurringBillDueStatus(
    val labelFa: String,
    val colorHex: Long
) {
    PAID_THIS_MONTH("پرداخت‌شده این ماه", 0xFF35B8AB),
    DUE_TODAY("سررسید امروز", 0xFFD96B6B),
    OVERDUE_THIS_MONTH("گذشته از روز سررسید", 0xFFD96B6B),
    UPCOMING_SOON("نزدیک به سررسید", 0xFFDAB978),
    SCHEDULED("ثبت در تقویم ماهانه", 0xFF4DA3B8),
    PAUSED("معلق / غیرفعال", 0xFF7B93A4)
}

data class RecurringMonthlyBillProgressItem(
    val entity: RecurringBillEntity,
    val monthlyEquivalentToman: Long,
    val isPaidForTargetMonth: Boolean,
    val dueStatus: RecurringBillDueStatus,
    val daysUntilDueDay: Int,
    val shareOfRecurringBillsPercent: Int,
    val shareOfProjectedBudgetPercent: Int
)

data class RecurringBillCategorySubtotal(
    val category: RecurringBillCategory,
    val billCount: Int,
    val monthlyTotalToman: Long,
    val shareOfBillsPercent: Int
)

/**
 * Waterfall financial planning report showing how active recurring monthly bills
 * (rent, subscriptions, fixed utilities, HOA, insurance) automatically subtract
 * from the projected monthly budget to yield true net spendable budget capacity.
 */
data class RecurringMonthlyBillsBudgetImpactReport(
    val yearMonthJalali: String,
    val grossProjectedMonthlyBudgetToman: Long,
    val activeRecurringBillsTotalToman: Long,
    val autoDeductedRecurringBillsToman: Long,
    val paidThisMonthRecurringBillsToman: Long,
    val unpaidThisMonthRecurringBillsToman: Long,
    val rentAndHousingMonthlyToman: Long,
    val subscriptionsMonthlyToman: Long,
    val utilitiesAndOtherMonthlyToman: Long,
    val netProjectedBudgetAfterBillsToman: Long,
    val actualVariableCategorySpentToman: Long,
    val netRemainingBudgetAfterBillsAndVariableToman: Long,
    val projectedBudgetDeficitToman: Long,
    val billsShareOfProjectedBudgetPercent: Int,
    val variableSpentShareOfNetBudgetPercent: Int,
    val activeBillCount: Int,
    val autoDeductBillCount: Int,
    val paidThisMonthCount: Int,
    val items: List<RecurringMonthlyBillProgressItem>,
    val categorySubtotals: List<RecurringBillCategorySubtotal>
) {
    val isBillsExceedingProjectedBudget: Boolean
        get() = grossProjectedMonthlyBudgetToman > 0L &&
            autoDeductedRecurringBillsToman > grossProjectedMonthlyBudgetToman

    val isCombinedExceedingProjectedBudget: Boolean
        get() = projectedBudgetDeficitToman > 0L
}

object RecurringMonthlyBillsEngine {

    /**
     * Evaluates all recurring monthly bills for [yearMonthJalali] and automatically subtracts
     * active auto-deducted bills from [grossProjectedBudgetToman] (which comes from the user's
     * monthly budget categories total limit or living-expense allocation of monthly income).
     */
    fun buildBudgetImpactReport(
        yearMonthJalali: String,
        bills: List<RecurringBillEntity>,
        grossProjectedBudgetToman: Long,
        actualVariableCategorySpentToman: Long = 0L,
        todayDayOfMonth: Int = 15
    ): RecurringMonthlyBillsBudgetImpactReport {
        val safeGrossBudget = grossProjectedBudgetToman.coerceAtLeast(0L)
        val safeVariableSpent = actualVariableCategorySpentToman.coerceAtLeast(0L)
        val clampedTodayDay = todayDayOfMonth.coerceIn(1, 31)

        val activeBills = bills.filter { it.isActive }
        val activeTotalMonthly = activeBills.sumOf { it.monthlyEquivalentToman }
        val autoDeductedBills = activeBills.filter { it.autoDeductFromBudget }
        val autoDeductedTotalMonthly = autoDeductedBills.sumOf { it.monthlyEquivalentToman }

        val paidThisMonthTotal = activeBills
            .filter { it.lastPaidYearMonthJalali == yearMonthJalali }
            .sumOf { it.monthlyEquivalentToman }
        val unpaidThisMonthTotal = (activeTotalMonthly - paidThisMonthTotal).coerceAtLeast(0L)

        val rentAndHousingTotal = autoDeductedBills
            .filter {
                it.categoryEnum == RecurringBillCategory.RENT_HOUSING ||
                    it.categoryEnum == RecurringBillCategory.BUILDING_HOA
            }
            .sumOf { it.monthlyEquivalentToman }

        val subscriptionsTotal = autoDeductedBills
            .filter { it.categoryEnum == RecurringBillCategory.SUBSCRIPTION }
            .sumOf { it.monthlyEquivalentToman }

        val utilitiesAndOtherTotal = (autoDeductedTotalMonthly - rentAndHousingTotal - subscriptionsTotal)
            .coerceAtLeast(0L)

        // Core calculation: Automatic subtraction of recurring monthly bills from projected budget
        val netProjectedAfterBills = (safeGrossBudget - autoDeductedTotalMonthly).coerceAtLeast(0L)
        val netRemainingAfterVariable = (netProjectedAfterBills - safeVariableSpent).coerceAtLeast(0L)
        val combinedCommittedAndSpent = autoDeductedTotalMonthly + safeVariableSpent
        val deficitToman = if (safeGrossBudget > 0L && combinedCommittedAndSpent > safeGrossBudget) {
            combinedCommittedAndSpent - safeGrossBudget
        } else {
            0L
        }

        val billsShareOfBudgetPercent = if (safeGrossBudget > 0L) {
            ((autoDeductedTotalMonthly.toDouble() / safeGrossBudget.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
        } else {
            0
        }

        val variableShareOfNetBudgetPercent = if (netProjectedAfterBills > 0L) {
            ((safeVariableSpent.toDouble() / netProjectedAfterBills.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
        } else if (safeVariableSpent > 0L) {
            100
        } else {
            0
        }

        val items = bills
            .sortedWith(
                compareByDescending<RecurringBillEntity> { it.isActive }
                    .thenBy { it.dueDayOfMonth }
                    .thenByDescending { it.monthlyEquivalentToman }
            )
            .map { bill ->
                val monthlyEq = bill.monthlyEquivalentToman
                val isPaid = bill.lastPaidYearMonthJalali == yearMonthJalali
                val dueDay = bill.dueDayOfMonth.coerceIn(1, 31)
                val dayDelta = dueDay - clampedTodayDay
                val dueStatus = when {
                    !bill.isActive -> RecurringBillDueStatus.PAUSED
                    isPaid -> RecurringBillDueStatus.PAID_THIS_MONTH
                    dayDelta == 0 -> RecurringBillDueStatus.DUE_TODAY
                    dayDelta < 0 -> RecurringBillDueStatus.OVERDUE_THIS_MONTH
                    dayDelta in 1..5 -> RecurringBillDueStatus.UPCOMING_SOON
                    else -> RecurringBillDueStatus.SCHEDULED
                }
                val shareOfBills = if (activeTotalMonthly > 0L && bill.isActive) {
                    ((monthlyEq.toDouble() / activeTotalMonthly.toDouble()) * 100.0)
                        .roundToInt()
                        .coerceIn(0, 100)
                } else {
                    0
                }
                val shareOfBudget = if (safeGrossBudget > 0L && bill.isActive && bill.autoDeductFromBudget) {
                    ((monthlyEq.toDouble() / safeGrossBudget.toDouble()) * 100.0)
                        .roundToInt()
                        .coerceAtLeast(0)
                } else {
                    0
                }
                RecurringMonthlyBillProgressItem(
                    entity = bill,
                    monthlyEquivalentToman = monthlyEq,
                    isPaidForTargetMonth = isPaid,
                    dueStatus = dueStatus,
                    daysUntilDueDay = dayDelta,
                    shareOfRecurringBillsPercent = shareOfBills,
                    shareOfProjectedBudgetPercent = shareOfBudget
                )
            }

        val categorySubtotals = RecurringBillCategory.entries.mapNotNull { cat ->
            val matching = activeBills.filter { it.categoryEnum == cat }
            if (matching.isEmpty()) return@mapNotNull null
            val sum = matching.sumOf { it.monthlyEquivalentToman }
            val pct = if (activeTotalMonthly > 0L) {
                ((sum.toDouble() / activeTotalMonthly.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }
            RecurringBillCategorySubtotal(
                category = cat,
                billCount = matching.size,
                monthlyTotalToman = sum,
                shareOfBillsPercent = pct
            )
        }.sortedByDescending { it.monthlyTotalToman }

        return RecurringMonthlyBillsBudgetImpactReport(
            yearMonthJalali = yearMonthJalali,
            grossProjectedMonthlyBudgetToman = safeGrossBudget,
            activeRecurringBillsTotalToman = activeTotalMonthly,
            autoDeductedRecurringBillsToman = autoDeductedTotalMonthly,
            paidThisMonthRecurringBillsToman = paidThisMonthTotal,
            unpaidThisMonthRecurringBillsToman = unpaidThisMonthTotal,
            rentAndHousingMonthlyToman = rentAndHousingTotal,
            subscriptionsMonthlyToman = subscriptionsTotal,
            utilitiesAndOtherMonthlyToman = utilitiesAndOtherTotal,
            netProjectedBudgetAfterBillsToman = netProjectedAfterBills,
            actualVariableCategorySpentToman = safeVariableSpent,
            netRemainingBudgetAfterBillsAndVariableToman = netRemainingAfterVariable,
            projectedBudgetDeficitToman = deficitToman,
            billsShareOfProjectedBudgetPercent = billsShareOfBudgetPercent,
            variableSpentShareOfNetBudgetPercent = variableShareOfNetBudgetPercent,
            activeBillCount = activeBills.size,
            autoDeductBillCount = autoDeductedBills.size,
            paidThisMonthCount = activeBills.count { it.lastPaidYearMonthJalali == yearMonthJalali },
            items = items,
            categorySubtotals = categorySubtotals
        )
    }

    /**
     * Validates user inputs before creating or updating a recurring monthly bill.
     */
    fun validateRecurringBillInput(
        title: String,
        amountToman: Long,
        dueDayOfMonth: Int
    ): String? {
        if (title.trim().isEmpty()) {
            return "لطفاً عنوان قبض یا اشتراک ماهانه (مثلاً اجاره خانه یا اینترنت) را وارد کنید."
        }
        if (amountToman <= 0L) {
            return "مبلغ قبض یا اشتراک باید بزرگ‌تر از صفر تومان باشد."
        }
        if (dueDayOfMonth !in 1..31) {
            return "روز سررسید ماهانه باید عددی بین ۱ تا ۳۱ باشد."
        }
        return null
    }

    /**
     * Starter recurring monthly bills (rent, HOA, fiber internet, streaming subscriptions, gym)
     * for 1-tap initialization.
     */
    fun buildStarterRecurringBills(
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currentYearMonthJalali: String = ""
    ): List<RecurringBillEntity> {
        val monthPrefix = currentYearMonthJalali.ifBlank {
            val parsed = JalaliCalendarEngine.parseJalali(todayJalali)
            JalaliCalendarEngine.formatMonthPrefix(parsed.year, parsed.month)
        }
        return listOf(
            RecurringBillEntity(
                title = "اجاره‌بهای ماهانه آپارتمان",
                category = RecurringBillCategory.RENT_HOUSING.name,
                amountToman = 12_000_000L,
                billingCycle = RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 1,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = monthPrefix,
                notes = "واریز اول هر ماه به حساب صاحب‌خانه",
                createdAtJalali = todayJalali
            ),
            RecurringBillEntity(
                title = "شارژ و نگهبانی ساختمان",
                category = RecurringBillCategory.BUILDING_HOA.name,
                amountToman = 950_000L,
                billingCycle = RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 5,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = monthPrefix,
                notes = "شارژ ثابت ماهانه مجتمع مسکونی",
                createdAtJalali = todayJalali
            ),
            RecurringBillEntity(
                title = "اشتراک اینترنت فیبر نوری و موبایل",
                category = RecurringBillCategory.UTILITIES_INTERNET.name,
                amountToman = 680_000L,
                billingCycle = RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 10,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = "",
                notes = "بسته اینترنت خانگی + قبض دائمی همراه",
                createdAtJalali = todayJalali
            ),
            RecurringBillEntity(
                title = "اشتراک پلتفرم‌های فیلم و موسیقی",
                category = RecurringBillCategory.SUBSCRIPTION.name,
                amountToman = 1_350_000L,
                billingCycle = RecurringBillingCycle.QUARTERLY.name,
                dueDayOfMonth = 15,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = "",
                notes = "تمدید ۳ ماهه فیلیمو و سرویس ابری (معادل ۴۵۰ هزار تومان در ماه)",
                createdAtJalali = todayJalali
            ),
            RecurringBillEntity(
                title = "شهریه باشگاه ورزشی",
                category = RecurringBillCategory.INSURANCE_EDUCATION.name,
                amountToman = 1_400_000L,
                billingCycle = RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 3,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = monthPrefix,
                notes = "تمدید ماهانه دوره بدنسازی",
                createdAtJalali = todayJalali
            )
        )
    }
}
