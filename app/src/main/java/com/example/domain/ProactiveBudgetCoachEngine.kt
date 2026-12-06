package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import com.example.data.SubRecordType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Coaching strictness modes that dynamically recalculate daily spending caps
 * relative to the user's monthly savings target.
 */
enum class BudgetCoachMode(
    val labelFa: String,
    val shortDescriptionFa: String,
    val savingsMultiplier: Double
) {
    GENTLE(
        labelFa = "ملایم",
        shortDescriptionFa = "۹۰٪ هدف پس‌انداز با انعطاف بیشتر",
        savingsMultiplier = 0.90
    ),
    BALANCED(
        labelFa = "متعادل",
        shortDescriptionFa = "دقیقاً مطابق هدف پس‌انداز ماهانه",
        savingsMultiplier = 1.00
    ),
    ACCELERATED(
        labelFa = "تندرو",
        shortDescriptionFa = "۱۵٪ پس‌انداز سریع‌تر از هدف",
        savingsMultiplier = 1.15
    )
}

/**
 * Overall coaching status derived from 30-day spending velocity vs. remaining safe daily budget.
 */
enum class BudgetCoachStatus(
    val badgeFa: String,
    val isUrgent: Boolean
) {
    GOAL_ALREADY_ACHIEVED("هدف پس‌انداز محقق شده", false),
    ON_TRACK_COMFORTABLE("هم‌مسیر با هدف پس‌انداز", false),
    MILD_ADJUSTMENT_NEEDED("نیاز به تعدیل ملایم روزانه", false),
    STRICT_PACE_REQUIRED("نیاز به کنترل دقیق روزانه", true),
    RECOVERY_PLAN_ACTIVE("وضعیت جبرانی پس‌انداز", true)
}

/**
 * Short-term directional spending momentum across the rolling 30-day window.
 */
enum class SpendingVelocityTrend(val labelFa: String) {
    ACCELERATING("شتاب افزایشی مخارج"),
    STEADY("روند مخارج پایدار"),
    COOLING_DOWN("کاهش مثبت مخارج")
}

/**
 * Per-category daily spending cap derived from 30-day spending habits and remaining savings-safe pool.
 */
data class CategoryDailyLimitSuggestion(
    val categoryId: Long,
    val categoryNameFa: String,
    val iconKey: BudgetCategoryIconKey,
    val isDiscretionary: Boolean,
    val last30DayDailyAvgToman: Long,
    val currentMonthSpentToman: Long,
    val currentMonthLimitToman: Long,
    val recommendedDailyLimitToman: Long,
    val suggestedDailyTrimToman: Long,
    val suggestedMonthlyLimitToman: Long,
    val remainingCategoryHeadroomToman: Long
)

/**
 * Actionable, quantified Persian coaching recommendation produced by the Budget Coach.
 */
data class BudgetCoachTip(
    val id: String,
    val priority: Int,
    val titleFa: String,
    val bodyFa: String,
    val impactBadgeFa: String,
    val isPositive: Boolean
)

/**
 * Live "What-If" simulation result when the user drags the daily spending limit slider.
 */
data class WhatIfDailyLimitSimulation(
    val chosenDailyLimitToman: Long,
    val projectedRemainingVariableSpendToman: Long,
    val projectedMonthEndTotalSpendToman: Long,
    val projectedMonthEndSavingsToman: Long,
    val effectiveSavingsTargetToman: Long,
    val deltaVsSavingsGoalToman: Long,
    val hitsSavingsGoal: Boolean,
    val goalAttainmentPercent: Int
)

/**
 * Complete Proactive Budget Coach analysis built strictly from the user's rolling 30-day
 * spending records, fixed monthly obligations, and monthly savings target.
 */
data class ProactiveBudgetCoachReport(
    val todayJalali: String,
    val windowStartJalali: String,
    val currentYearMonthJalali: String,
    val shamsiMonthNameFa: String,
    val daysElapsedInMonth: Int,
    val daysRemainingInMonth: Int,
    val effectiveRemainingDaysForLimit: Int,
    val monthLengthDays: Int,
    val mode: BudgetCoachMode,
    val status: BudgetCoachStatus,
    val monthlyIncomeBaseToman: Long,
    val incomeIsEstimated: Boolean,
    val baseMonthlySavingsTargetToman: Long,
    val effectiveMonthlySavingsTargetToman: Long,
    val alreadySavedThisMonthToman: Long,
    val remainingSavingsNeededToman: Long,
    // Rolling 30-day behavior metrics
    val last30DayTotalSpendToman: Long,
    val last30DayVariableSpendToman: Long,
    val last30DayFixedSpendToman: Long,
    val last30DayDailyTotalAvgToman: Long,
    val last30DayDailyVariableAvgToman: Long,
    val recent15DayDailyAvgToman: Long,
    val earlier15DayDailyAvgToman: Long,
    val velocityChangePercent: Int,
    val velocityTrend: SpendingVelocityTrend,
    val activeAnalysisDaysCount: Int,
    val last30DayDatedRecordsCount: Int,
    // Current-month safe daily allowance
    val currentMonthVariableSpentToman: Long,
    val currentMonthFixedObligationsToman: Long,
    val remainingSafeVariablePoolToman: Long,
    val recommendedDailyVariableLimitToman: Long,
    val dailyTrimNeededToman: Long,
    val dailyTrimPercent: Int,
    val noSpendDaysToCloseGap: Int,
    // Projections
    val projectedMonthEndSavingsAtCurrentPaceToman: Long,
    val projectedMonthEndSavingsWithCoachToman: Long,
    val savingsGainFromCoachToman: Long,
    val currentPaceGoalAttainmentPercent: Int,
    val coachPlanGoalAttainmentPercent: Int,
    // Granular breakdown & coaching playbook
    val categoryDailyLimits: List<CategoryDailyLimitSuggestion>,
    val actionableTips: List<BudgetCoachTip>,
    val coachHeadlineFa: String,
    val coachSubtitleFa: String,
    val sliderMaxDailyLimitToman: Long
)

/**
 * Pure-JVM Proactive Budget Coach Engine.
 *
 * Analyzes spending behavior across the rolling last 30 Jalali days (combining current & prior
 * Jalali month budget category spend, dated non-receivable installments, unlinked expense events,
 * recurring bills, and payment ledger records) and computes exact, data-driven daily spending
 * limits for the remaining days of the current Persian month to hit the user's savings goal.
 */
object ProactiveBudgetCoachEngine {

    private val MIRRORED_BUDGET_COUNTERPARTY_NAMES = setOf(
        "هزینه‌های صوتی (میکروفون AI)",
        "هزینه‌های روزمره (ویجت سریع)"
    )

    private val DISCRETIONARY_KEYS = setOf(
        BudgetCategoryIconKey.ENTERTAINMENT,
        BudgetCategoryIconKey.SHOPPING,
        BudgetCategoryIconKey.FOOD,
        BudgetCategoryIconKey.OTHER
    )

    private const val ROLLING_WINDOW_DAYS = 30
    private const val DEFAULT_SAVINGS_RATE_PERCENT = 0.20

    fun analyze(
        budgetCategories: List<BudgetCategoryEntity>,
        obligations: List<ObligationEntity> = emptyList(),
        installments: List<InstallmentEntity> = emptyList(),
        counterparties: List<CounterpartyEntity> = emptyList(),
        recurringBills: List<RecurringBillEntity> = emptyList(),
        events: List<EventEntity> = emptyList(),
        subRecords: List<LedgerSubRecordEntity> = emptyList(),
        savingsGoals: List<SavingsGoalEntity> = emptyList(),
        monthlyIncomeToman: Long = 0L,
        monthlySavingsTargetToman: Long = 0L,
        monthlySavingsSavedToman: Long = 0L,
        fallbackCurrentMonthDebtDueToman: Long = 0L,
        mode: BudgetCoachMode = BudgetCoachMode.BALANCED,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): ProactiveBudgetCoachReport {
        val today = JalaliCalendarEngine.parseJalali(todayJalali)
        val monthLengthDays = JalaliCalendarEngine.getJalaliMonthLength(today.year, today.month).coerceIn(29, 31)
        val daysElapsed = today.day.coerceIn(1, monthLengthDays)
        val daysRemaining = (monthLengthDays - daysElapsed).coerceAtLeast(0)
        // Always allow at least 1 active day (today) so the user sees a concrete daily limit even on the last day of the month.
        val effectiveRemainingDays = daysRemaining.coerceAtLeast(1)

        val currentYm = JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
        val (prevYear, prevMonth) = JalaliCalendarEngine.shiftJalaliYearMonth(today.year, today.month, -1)
        val prevYm = JalaliCalendarEngine.formatMonthPrefix(prevYear, prevMonth)
        val prevMonthLength = JalaliCalendarEngine.getJalaliMonthLength(prevYear, prevMonth).coerceIn(29, 31)
        val shamsiMonthName = JalaliCalendarEngine.getMonthName(today.month)
        val windowStartJalali = JalaliCalendarEngine.addJalaliDays(todayJalali, -(ROLLING_WINDOW_DAYS - 1))

        val obligationsById = obligations.associateBy { it.id }
        val mirroredCpIds = counterparties
            .filter { it.name in MIRRORED_BUDGET_COUNTERPARTY_NAMES }
            .map { it.id }
            .toSet()

        val activeRecurringMonthlyTotal = recurringBills
            .filter { it.isActive }
            .sumOf { it.monthlyEquivalentToman.coerceAtLeast(0L) }

        val currentMonthBudgets = budgetCategories.filter { normalizeMonthPrefix(it.yearMonthJalali) == currentYm }
        val prevMonthBudgets = budgetCategories.filter { normalizeMonthPrefix(it.yearMonthJalali) == prevYm }

        // 1. Rolling 30-day dated events (unlinked positive expenses)
        var last30DayEventSpend = 0L
        var currentMonthEventSpend = 0L
        var recent15EventSpend = 0L
        var earlier15EventSpend = 0L
        var datedRecordsCount = 0

        events.forEach { ev ->
            if (ev.obligationId != null || ev.amountToman <= 0L) return@forEach
            val evYm = extractMonthPrefix(ev.dateJalali)
            if (evYm == currentYm) {
                currentMonthEventSpend += ev.amountToman
            }
            if (JalaliCalendarEngine.isBetweenJalaliInclusive(ev.dateJalali, windowStartJalali, todayJalali)) {
                last30DayEventSpend += ev.amountToman
                datedRecordsCount++
                val ageDays = JalaliCalendarEngine.diffJalaliDays(ev.dateJalali, todayJalali).coerceIn(0, ROLLING_WINDOW_DAYS - 1)
                if (ageDays < 15) {
                    recent15EventSpend += ev.amountToman
                } else {
                    earlier15EventSpend += ev.amountToman
                }
            }
        }

        // 2. Dated payment sub-records on non-receivable, non-mirrored obligations (outside installment schedule)
        var last30DayPaymentSubRecordSpend = 0L
        subRecords.forEach { sub ->
            if (sub.recordTypeEnum != SubRecordType.PAYMENT || sub.amountToman <= 0L) return@forEach
            val ob = obligationsById[sub.obligationId]
            if (ob != null && ob.categoryEnum.isReceivable) return@forEach
            if (ob != null && ob.counterpartyId in mirroredCpIds) return@forEach
            if (JalaliCalendarEngine.isBetweenJalaliInclusive(sub.dateJalali, windowStartJalali, todayJalali)) {
                last30DayPaymentSubRecordSpend += sub.amountToman
                datedRecordsCount++
            }
        }

        // 3. Non-receivable, non-mirrored debt installments (current month & rolling 30-day window)
        var last30DayInstallmentSpend = 0L
        var currentMonthDebtInstallments = 0L
        installments.forEach { inst ->
            val ob = obligationsById[inst.obligationId]
            if (ob != null && ob.categoryEnum.isReceivable) return@forEach
            if (ob != null && ob.counterpartyId in mirroredCpIds) return@forEach
            val effectiveDate = if (inst.statusEnum == InstallmentStatus.PAID && inst.paidDateJalali.isNotBlank()) {
                inst.paidDateJalali
            } else {
                inst.dueDateJalali
            }
            val effectiveAmount = if (inst.statusEnum == InstallmentStatus.PAID) {
                inst.paidAmountToman.takeIf { it > 0L } ?: inst.amountToman
            } else {
                inst.amountToman.coerceAtLeast(0L)
            }
            if (extractMonthPrefix(effectiveDate) == currentYm) {
                currentMonthDebtInstallments += effectiveAmount
            }
            if (JalaliCalendarEngine.isBetweenJalaliInclusive(effectiveDate, windowStartJalali, todayJalali)) {
                last30DayInstallmentSpend += effectiveAmount
                datedRecordsCount++
            }
        }

        val currentMonthDebtObligations = if (currentMonthDebtInstallments > 0L) {
            currentMonthDebtInstallments
        } else {
            fallbackCurrentMonthDebtDueToman.coerceAtLeast(0L)
        }
        val currentMonthFixedObligations = currentMonthDebtObligations + activeRecurringMonthlyTotal

        // 4. Rolling 30-day variable spending across current & previous Shamsi month budget categories
        val currentMonthBudgetSpend = currentMonthBudgets.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
        val prevMonthBudgetSpend = prevMonthBudgets.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
        val hasPrevMonthBudgetHistory = prevMonthBudgetSpend > 0L

        val daysInCurrentMonthWindow = daysElapsed.coerceAtMost(ROLLING_WINDOW_DAYS)
        val daysFromPrevMonthWindow = (ROLLING_WINDOW_DAYS - daysInCurrentMonthWindow).coerceAtLeast(0)

        val currentMonthWindowShare = if (daysElapsed > ROLLING_WINDOW_DAYS) {
            (currentMonthBudgetSpend.toDouble() * ROLLING_WINDOW_DAYS.toDouble() / daysElapsed.toDouble()).roundToLong()
        } else {
            currentMonthBudgetSpend
        }
        val prevMonthWindowShare = if (hasPrevMonthBudgetHistory && daysFromPrevMonthWindow > 0) {
            (prevMonthBudgetSpend.toDouble() * daysFromPrevMonthWindow.toDouble() / prevMonthLength.toDouble()).roundToLong()
        } else {
            0L
        }

        val activeAnalysisDays = if (hasPrevMonthBudgetHistory) {
            ROLLING_WINDOW_DAYS
        } else {
            daysInCurrentMonthWindow.coerceIn(1, ROLLING_WINDOW_DAYS)
        }

        val last30DayVariableSpend = currentMonthWindowShare + prevMonthWindowShare + last30DayEventSpend
        val last30DayFixedSpend = maxOf(last30DayInstallmentSpend, last30DayPaymentSubRecordSpend) + activeRecurringMonthlyTotal
        val last30DayTotalSpend = last30DayVariableSpend + last30DayFixedSpend

        val last30DayDailyVariableAvg = if (last30DayVariableSpend > 0L) {
            (last30DayVariableSpend.toDouble() / activeAnalysisDays.toDouble()).roundToLong()
        } else {
            0L
        }
        val last30DayDailyTotalAvg = if (last30DayTotalSpend > 0L) {
            (last30DayTotalSpend.toDouble() / activeAnalysisDays.toDouble()).roundToLong()
        } else {
            0L
        }

        // 5. Recent vs. Earlier 15-day velocity trend
        val currentMonthDailyVarPace = if (daysElapsed > 0) {
            ((currentMonthBudgetSpend + currentMonthEventSpend).toDouble() / daysElapsed.toDouble()).roundToLong()
        } else {
            0L
        }
        val prevMonthDailyVarPace = if (hasPrevMonthBudgetHistory && prevMonthLength > 0) {
            (prevMonthBudgetSpend.toDouble() / prevMonthLength.toDouble()).roundToLong()
        } else {
            0L
        }

        val recent15DailyAvg = if (currentMonthDailyVarPace > 0L) {
            currentMonthDailyVarPace
        } else if (recent15EventSpend > 0L) {
            (recent15EventSpend / 15.0).roundToLong()
        } else {
            last30DayDailyVariableAvg
        }
        val earlier15DailyAvg = if (prevMonthDailyVarPace > 0L) {
            prevMonthDailyVarPace
        } else if (earlier15EventSpend > 0L) {
            (earlier15EventSpend / 15.0).roundToLong()
        } else {
            recent15DailyAvg
        }

        val velocityChangePct = if (earlier15DailyAvg > 0L) {
            (((recent15DailyAvg - earlier15DailyAvg).toDouble() / earlier15DailyAvg.toDouble()) * 100.0).roundToInt()
        } else {
            0
        }
        val velocityTrend = when {
            velocityChangePct >= 10 -> SpendingVelocityTrend.ACCELERATING
            velocityChangePct <= -10 -> SpendingVelocityTrend.COOLING_DOWN
            else -> SpendingVelocityTrend.STEADY
        }

        // 6. Income & Savings Goal target resolution
        val currentMonthBudgetLimitSum = currentMonthBudgets.sumOf { it.monthlyLimitToman.coerceAtLeast(0L) }
        val goalsMonthlyTargetSum = savingsGoals.sumOf { it.monthlyContributionTargetToman.coerceAtLeast(0L) }
        val alreadySaved = monthlySavingsSavedToman.coerceAtLeast(0L)

        val preliminarySavingsTarget = when {
            monthlySavingsTargetToman > 0L -> monthlySavingsTargetToman
            goalsMonthlyTargetSum > 0L -> goalsMonthlyTargetSum
            monthlyIncomeToman > 0L -> (monthlyIncomeToman * DEFAULT_SAVINGS_RATE_PERCENT).roundToLong()
            else -> 0L
        }

        val incomeIsEstimated = monthlyIncomeToman <= 0L
        val incomeBase = if (monthlyIncomeToman > 0L) {
            monthlyIncomeToman
        } else {
            val inferred = maxOf(
                currentMonthBudgetLimitSum + currentMonthFixedObligations + preliminarySavingsTarget,
                last30DayTotalSpend + preliminarySavingsTarget
            )
            inferred.coerceAtLeast(0L)
        }

        val baseSavingsTarget = when {
            preliminarySavingsTarget > 0L -> preliminarySavingsTarget
            incomeBase > 0L -> (incomeBase * DEFAULT_SAVINGS_RATE_PERCENT).roundToLong()
            else -> 0L
        }

        val effectiveSavingsTarget = if (baseSavingsTarget > 0L) {
            val scaled = (baseSavingsTarget.toDouble() * mode.savingsMultiplier).roundToLong()
            if (incomeBase > 0L) {
                val maxAchievable = (incomeBase - currentMonthFixedObligations).coerceAtLeast(baseSavingsTarget)
                scaled.coerceAtMost(maxAchievable)
            } else {
                scaled
            }
        } else {
            0L
        }

        val remainingSavingsNeeded = (effectiveSavingsTarget - alreadySaved).coerceAtLeast(0L)
        val reservedSavingsForPool = maxOf(effectiveSavingsTarget, alreadySaved)

        // 7. Remaining Safe Variable Spend Pool & Recommended Daily Spending Limit
        val currentMonthVariableSpent = currentMonthBudgetSpend + currentMonthEventSpend
        val remainingSafeVariablePool = (
            incomeBase - reservedSavingsForPool - currentMonthFixedObligations - currentMonthVariableSpent
        ).coerceAtLeast(0L)

        // Integer floor guarantees: recommendedDailyVariableLimit * effectiveRemainingDays <= remainingSafeVariablePool
        val recommendedDailyLimit = if (effectiveRemainingDays > 0) {
            remainingSafeVariablePool / effectiveRemainingDays.toLong()
        } else {
            0L
        }

        val dailyTrimNeeded = (last30DayDailyVariableAvg - recommendedDailyLimit).coerceAtLeast(0L)
        val dailyTrimPct = if (last30DayDailyVariableAvg > 0L && dailyTrimNeeded > 0L) {
            ((dailyTrimNeeded.toDouble() / last30DayDailyVariableAvg.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        // 8. Projections: Current 30-Day Pace vs. Coach Daily Limit
        val projectedRemainingAtCurrentPace = last30DayDailyVariableAvg * effectiveRemainingDays.toLong()
        val projectedMonthEndSavingsAtCurrentPace = (
            incomeBase - currentMonthFixedObligations - currentMonthVariableSpent - projectedRemainingAtCurrentPace
        ).coerceAtLeast(0L)

        val projectedRemainingWithCoach = recommendedDailyLimit * effectiveRemainingDays.toLong()
        val projectedMonthEndSavingsWithCoach = (
            incomeBase - currentMonthFixedObligations - currentMonthVariableSpent - projectedRemainingWithCoach
        ).coerceAtLeast(0L)

        val savingsGainFromCoach = (projectedMonthEndSavingsWithCoach - projectedMonthEndSavingsAtCurrentPace).coerceAtLeast(0L)

        val currentPaceAttainmentPct = if (effectiveSavingsTarget > 0L) {
            ((projectedMonthEndSavingsAtCurrentPace.toDouble() / effectiveSavingsTarget.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 150)
        } else {
            100
        }
        val coachPlanAttainmentPct = if (effectiveSavingsTarget > 0L) {
            ((projectedMonthEndSavingsWithCoach.toDouble() / effectiveSavingsTarget.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 150)
        } else {
            100
        }

        val paceShortfallVsGoal = (effectiveSavingsTarget - projectedMonthEndSavingsAtCurrentPace).coerceAtLeast(0L)
        val noSpendDaysToCloseGap = if (paceShortfallVsGoal > 0L && last30DayDailyVariableAvg > 0L) {
            ceil(paceShortfallVsGoal.toDouble() / last30DayDailyVariableAvg.toDouble())
                .toInt()
                .coerceAtMost(effectiveRemainingDays)
        } else {
            0
        }

        // 9. Coach Status determination
        val status = when {
            effectiveSavingsTarget > 0L && alreadySaved >= effectiveSavingsTarget -> BudgetCoachStatus.GOAL_ALREADY_ACHIEVED
            remainingSafeVariablePool <= 0L && effectiveSavingsTarget > 0L -> BudgetCoachStatus.RECOVERY_PLAN_ACTIVE
            dailyTrimNeeded == 0L -> BudgetCoachStatus.ON_TRACK_COMFORTABLE
            dailyTrimPct <= 20 -> BudgetCoachStatus.MILD_ADJUSTMENT_NEEDED
            else -> BudgetCoachStatus.STRICT_PACE_REQUIRED
        }

        // 10. Category-level Daily Spending Limits
        val categorySuggestions = buildCategoryDailyLimits(
            currentMonthBudgets = currentMonthBudgets,
            prevMonthBudgets = prevMonthBudgets,
            daysElapsed = daysElapsed,
            prevMonthLength = prevMonthLength,
            daysFromPrevMonthWindow = daysFromPrevMonthWindow,
            effectiveRemainingDays = effectiveRemainingDays,
            overallRecommendedDailyLimit = recommendedDailyLimit
        )

        // 11. Actionable Persian Coaching Playbook
        val tips = buildActionableTips(
            status = status,
            recommendedDailyLimit = recommendedDailyLimit,
            last30DayDailyVariableAvg = last30DayDailyVariableAvg,
            dailyTrimNeeded = dailyTrimNeeded,
            dailyTrimPct = dailyTrimPct,
            noSpendDaysToCloseGap = noSpendDaysToCloseGap,
            savingsGainFromCoach = savingsGainFromCoach,
            effectiveSavingsTarget = effectiveSavingsTarget,
            velocityTrend = velocityTrend,
            velocityChangePct = velocityChangePct,
            effectiveRemainingDays = effectiveRemainingDays,
            categorySuggestions = categorySuggestions,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )

        val fmtLimit = PersianCurrencyEngine.formatAmount(recommendedDailyLimit, currencyUnit, privacyMasked)
        val fmtTrim = PersianCurrencyEngine.formatAmount(dailyTrimNeeded, currencyUnit, privacyMasked)
        val fmtTarget = PersianCurrencyEngine.formatAmount(effectiveSavingsTarget, currencyUnit, privacyMasked)

        val (headlineFa, subtitleFa) = when (status) {
            BudgetCoachStatus.GOAL_ALREADY_ACHIEVED ->
                "آفرین! هدف پس‌انداز $shamsiMonthName محقق شد" to
                    "با رعایت سقف روزانه $fmtLimit تا پایان ماه، پس‌انداز شما کاملاً ایمن می‌ماند."
            BudgetCoachStatus.ON_TRACK_COMFORTABLE ->
                "الگوی ۳۰ روزه شما هم‌مسیر هدف پس‌انداز است" to
                    "سقف روزانه مجاز شما $fmtLimit برای $effectiveRemainingDays روز باقیمانده است و به هدف $fmtTarget می‌رسید."
            BudgetCoachStatus.MILD_ADJUSTMENT_NEEDED ->
                "با کاهش روزانه $fmtTrim به هدف پس‌انداز می‌رسید" to
                    "سقف پیشنهادی $fmtLimit در روز (کاهش ${PersianCurrencyEngine.toPersianDigits(dailyTrimPct.toString())}٪ نسبت به میانگین ۳۰ روزه) هدف شما را تضمین می‌کند."
            BudgetCoachStatus.STRICT_PACE_REQUIRED ->
                "هشدار سرعت خرج: سقف روزانه $fmtLimit را فعال کنید" to
                    "روند ۳۰ روز گذشته سریع‌تر از ظرفیت پس‌انداز است؛ با تعدیل روزانه $fmtTrim مسیر پس‌انداز را حفظ کنید."
            BudgetCoachStatus.RECOVERY_PLAN_ACTIVE ->
                "ظرفیت مخارج متغیر این ماه تکمیل شده است" to
                    "برای حفظ هدف پس‌انداز $fmtTarget، تا پایان $shamsiMonthName تنها مخارج ضروری را انجام دهید."
        }

        val sliderMax = maxOf(
            recommendedDailyLimit * 2L,
            (last30DayDailyVariableAvg * 1.5).roundToLong(),
            500_000L
        )

        return ProactiveBudgetCoachReport(
            todayJalali = todayJalali,
            windowStartJalali = windowStartJalali,
            currentYearMonthJalali = currentYm,
            shamsiMonthNameFa = shamsiMonthName,
            daysElapsedInMonth = daysElapsed,
            daysRemainingInMonth = daysRemaining,
            effectiveRemainingDaysForLimit = effectiveRemainingDays,
            monthLengthDays = monthLengthDays,
            mode = mode,
            status = status,
            monthlyIncomeBaseToman = incomeBase,
            incomeIsEstimated = incomeIsEstimated,
            baseMonthlySavingsTargetToman = baseSavingsTarget,
            effectiveMonthlySavingsTargetToman = effectiveSavingsTarget,
            alreadySavedThisMonthToman = alreadySaved,
            remainingSavingsNeededToman = remainingSavingsNeeded,
            last30DayTotalSpendToman = last30DayTotalSpend,
            last30DayVariableSpendToman = last30DayVariableSpend,
            last30DayFixedSpendToman = last30DayFixedSpend,
            last30DayDailyTotalAvgToman = last30DayDailyTotalAvg,
            last30DayDailyVariableAvgToman = last30DayDailyVariableAvg,
            recent15DayDailyAvgToman = recent15DailyAvg,
            earlier15DayDailyAvgToman = earlier15DailyAvg,
            velocityChangePercent = velocityChangePct,
            velocityTrend = velocityTrend,
            activeAnalysisDaysCount = activeAnalysisDays,
            last30DayDatedRecordsCount = datedRecordsCount,
            currentMonthVariableSpentToman = currentMonthVariableSpent,
            currentMonthFixedObligationsToman = currentMonthFixedObligations,
            remainingSafeVariablePoolToman = remainingSafeVariablePool,
            recommendedDailyVariableLimitToman = recommendedDailyLimit,
            dailyTrimNeededToman = dailyTrimNeeded,
            dailyTrimPercent = dailyTrimPct,
            noSpendDaysToCloseGap = noSpendDaysToCloseGap,
            projectedMonthEndSavingsAtCurrentPaceToman = projectedMonthEndSavingsAtCurrentPace,
            projectedMonthEndSavingsWithCoachToman = projectedMonthEndSavingsWithCoach,
            savingsGainFromCoachToman = savingsGainFromCoach,
            currentPaceGoalAttainmentPercent = currentPaceAttainmentPct,
            coachPlanGoalAttainmentPercent = coachPlanAttainmentPct,
            categoryDailyLimits = categorySuggestions,
            actionableTips = tips,
            coachHeadlineFa = headlineFa,
            coachSubtitleFa = subtitleFa,
            sliderMaxDailyLimitToman = sliderMax
        )
    }

    /**
     * Evaluates an interactive "What-If" daily spending cap chosen by the user via the slider.
     */
    fun evaluateWhatIfDailyLimit(
        report: ProactiveBudgetCoachReport,
        chosenDailyLimitToman: Long
    ): WhatIfDailyLimitSimulation {
        val safeDaily = chosenDailyLimitToman.coerceAtLeast(0L)
        val projectedRemainingVar = safeDaily * report.effectiveRemainingDaysForLimit.toLong()
        val projectedMonthTotal = report.currentMonthFixedObligationsToman +
            report.currentMonthVariableSpentToman +
            projectedRemainingVar
        val projectedSavings = (report.monthlyIncomeBaseToman - projectedMonthTotal).coerceAtLeast(0L)
        val target = report.effectiveMonthlySavingsTargetToman
        val delta = projectedSavings - target
        val hits = target <= 0L || projectedSavings >= target
        val attainment = if (target > 0L) {
            ((projectedSavings.toDouble() / target.toDouble()) * 100.0).roundToInt().coerceIn(0, 150)
        } else {
            100
        }
        return WhatIfDailyLimitSimulation(
            chosenDailyLimitToman = safeDaily,
            projectedRemainingVariableSpendToman = projectedRemainingVar,
            projectedMonthEndTotalSpendToman = projectedMonthTotal,
            projectedMonthEndSavingsToman = projectedSavings,
            effectiveSavingsTargetToman = target,
            deltaVsSavingsGoalToman = delta,
            hitsSavingsGoal = hits,
            goalAttainmentPercent = attainment
        )
    }

    private fun buildCategoryDailyLimits(
        currentMonthBudgets: List<BudgetCategoryEntity>,
        prevMonthBudgets: List<BudgetCategoryEntity>,
        daysElapsed: Int,
        prevMonthLength: Int,
        daysFromPrevMonthWindow: Int,
        effectiveRemainingDays: Int,
        overallRecommendedDailyLimit: Long
    ): List<CategoryDailyLimitSuggestion> {
        if (currentMonthBudgets.isEmpty()) return emptyList()

        val prevByIcon = prevMonthBudgets.groupBy { it.iconKeyEnum }
        val prevByName = prevMonthBudgets.associateBy { it.name.trim().lowercase() }

        // Compute each category's 30-day rolling daily baseline & allocation weight
        data class RawCat(
            val entity: BudgetCategoryEntity,
            val isDiscretionary: Boolean,
            val dailyAvg30d: Long,
            val weight: Double,
            val remainingHeadroom: Long
        )

        val raws = currentMonthBudgets.map { cat ->
            val prevMatch = prevByName[cat.name.trim().lowercase()]
                ?: prevByIcon[cat.iconKeyEnum]?.firstOrNull()
            val curSpent = cat.actualSpentToman.coerceAtLeast(0L)
            val prevSpent = prevMatch?.actualSpentToman?.coerceAtLeast(0L) ?: 0L

            val daysInCur = daysElapsed.coerceAtMost(ROLLING_WINDOW_DAYS)
            val activeDays = if (prevSpent > 0L) ROLLING_WINDOW_DAYS else daysInCur.coerceIn(1, ROLLING_WINDOW_DAYS)
            val prevShare = if (prevSpent > 0L && daysFromPrevMonthWindow > 0) {
                (prevSpent.toDouble() * daysFromPrevMonthWindow.toDouble() / prevMonthLength.toDouble()).roundToLong()
            } else {
                0L
            }
            val curShare = if (daysElapsed > ROLLING_WINDOW_DAYS) {
                (curSpent.toDouble() * ROLLING_WINDOW_DAYS.toDouble() / daysElapsed.toDouble()).roundToLong()
            } else {
                curSpent
            }
            val dailyAvg30d = ((curShare + prevShare).toDouble() / activeDays.toDouble()).roundToLong()
            val isDisc = cat.iconKeyEnum in DISCRETIONARY_KEYS
            val headroom = (cat.monthlyLimitToman - curSpent).coerceAtLeast(0L)

            // Allocation weight favors essential categories slightly when tightening budgets,
            // and respects existing remaining headroom + historical daily usage.
            val historicalBasis = maxOf(dailyAvg30d, (cat.monthlyLimitToman.coerceAtLeast(0L) / 30L))
            val essentialBoost = if (isDisc) 0.85 else 1.25
            val headroomFactor = if (cat.monthlyLimitToman > 0L && curSpent >= cat.monthlyLimitToman) 0.45 else 1.0
            val weight = (historicalBasis.coerceAtLeast(1_000L).toDouble()) * essentialBoost * headroomFactor

            RawCat(
                entity = cat,
                isDiscretionary = isDisc,
                dailyAvg30d = dailyAvg30d,
                weight = weight,
                remainingHeadroom = headroom
            )
        }

        val totalWeight = raws.sumOf { it.weight }.coerceAtLeast(1.0)
        var allocatedSoFar = 0L

        val suggestions = raws.mapIndexed { index, raw ->
            val rawShare = if (overallRecommendedDailyLimit <= 0L) {
                0L
            } else if (index == raws.lastIndex) {
                (overallRecommendedDailyLimit - allocatedSoFar).coerceAtLeast(0L)
            } else {
                val proportional = (overallRecommendedDailyLimit.toDouble() * (raw.weight / totalWeight)).toLong()
                proportional.coerceAtMost((overallRecommendedDailyLimit - allocatedSoFar).coerceAtLeast(0L))
            }
            allocatedSoFar += rawShare

            val suggestedDailyTrim = (raw.dailyAvg30d - rawShare).coerceAtLeast(0L)
            val suggestedMonthlyLimit = raw.entity.actualSpentToman.coerceAtLeast(0L) +
                (rawShare * effectiveRemainingDays.toLong())

            CategoryDailyLimitSuggestion(
                categoryId = raw.entity.id,
                categoryNameFa = raw.entity.name,
                iconKey = raw.entity.iconKeyEnum,
                isDiscretionary = raw.isDiscretionary,
                last30DayDailyAvgToman = raw.dailyAvg30d,
                currentMonthSpentToman = raw.entity.actualSpentToman.coerceAtLeast(0L),
                currentMonthLimitToman = raw.entity.monthlyLimitToman.coerceAtLeast(0L),
                recommendedDailyLimitToman = rawShare,
                suggestedDailyTrimToman = suggestedDailyTrim,
                suggestedMonthlyLimitToman = suggestedMonthlyLimit,
                remainingCategoryHeadroomToman = raw.remainingHeadroom
            )
        }

        // Order highest trim priority first so the user immediately sees where to save most per day
        return suggestions.sortedWith(
            compareByDescending<CategoryDailyLimitSuggestion> { it.suggestedDailyTrimToman }
                .thenByDescending { it.last30DayDailyAvgToman }
        )
    }

    private fun buildActionableTips(
        status: BudgetCoachStatus,
        recommendedDailyLimit: Long,
        last30DayDailyVariableAvg: Long,
        dailyTrimNeeded: Long,
        dailyTrimPct: Int,
        noSpendDaysToCloseGap: Int,
        savingsGainFromCoach: Long,
        effectiveSavingsTarget: Long,
        velocityTrend: SpendingVelocityTrend,
        velocityChangePct: Int,
        effectiveRemainingDays: Int,
        categorySuggestions: List<CategoryDailyLimitSuggestion>,
        currencyUnit: CurrencyUnit,
        privacyMasked: Boolean
    ): List<BudgetCoachTip> {
        val tips = mutableListOf<BudgetCoachTip>()
        val fmtDaily = PersianCurrencyEngine.formatAmount(recommendedDailyLimit, currencyUnit, privacyMasked)
        val fmtTrim = PersianCurrencyEngine.formatAmount(dailyTrimNeeded, currencyUnit, privacyMasked)
        val fmtGain = PersianCurrencyEngine.formatAmount(savingsGainFromCoach, currencyUnit, privacyMasked)

        // Tip 1: Core daily budget guardrail
        if (dailyTrimNeeded > 0L) {
            tips += BudgetCoachTip(
                id = "coach_daily_cap",
                priority = 1,
                titleFa = "قانون سقف خرج روزانه",
                bodyFa = "میانگین ۳۰ روز گذشته شما ${PersianCurrencyEngine.formatAmount(last30DayDailyVariableAvg, currencyUnit, privacyMasked)} در روز بوده است. با نگه داشتن خرج روزانه زیر $fmtDaily برای ${PersianCurrencyEngine.toPersianDigits(effectiveRemainingDays.toString())} روز باقیمانده، $fmtGain پس‌انداز بیشتری ذخیره می‌کنید.",
                impactBadgeFa = "کاهش ${PersianCurrencyEngine.toPersianDigits(dailyTrimPct.toString())}٪ روزانه",
                isPositive = false
            )
        } else {
            tips += BudgetCoachTip(
                id = "coach_on_track",
                priority = 1,
                titleFa = "انضباط مالی در مسیر سبز",
                bodyFa = "میانگین خرج روزانه ۳۰ روزه شما زیر سقف مجاز $fmtDaily است. با ادامه همین روند، به هدف پس‌انداز ${PersianCurrencyEngine.formatAmount(effectiveSavingsTarget, currencyUnit, privacyMasked)} می‌رسید.",
                impactBadgeFa = "هم‌مسیر با هدف",
                isPositive = true
            )
        }

        // Tip 2: Top category to trim (discretionary first)
        val topTrimCategory = categorySuggestions
            .filter { it.suggestedDailyTrimToman > 0L }
            .sortedWith(compareByDescending<CategoryDailyLimitSuggestion> { it.isDiscretionary }.thenByDescending { it.suggestedDailyTrimToman })
            .firstOrNull()
        if (topTrimCategory != null) {
            val fmtCatTrim = PersianCurrencyEngine.formatAmount(topTrimCategory.suggestedDailyTrimToman, currencyUnit, privacyMasked)
            val fmtCatCap = PersianCurrencyEngine.formatAmount(topTrimCategory.recommendedDailyLimitToman, currencyUnit, privacyMasked)
            tips += BudgetCoachTip(
                id = "coach_top_category_trim",
                priority = 2,
                titleFa = "بیشترین اهرم صرفه‌جویی: ${topTrimCategory.categoryNameFa}",
                bodyFa = "کاهش روزانه $fmtCatTrim در دسته «${topTrimCategory.categoryNameFa}» و محدود کردن آن به $fmtCatCap در روز، سریع‌ترین راه برای جبران فاصله تا هدف پس‌انداز است.",
                impactBadgeFa = "صرفه‌جویی $fmtCatTrim/روز",
                isPositive = false
            )
        }

        // Tip 3: No-spend day strategy if there is a gap
        if (noSpendDaysToCloseGap > 0) {
            val daysFa = PersianCurrencyEngine.toPersianDigits(noSpendDaysToCloseGap.toString())
            tips += BudgetCoachTip(
                id = "coach_no_spend_days",
                priority = 3,
                titleFa = "استراتژی $daysFa روز بدون خرج غیراضطراری",
                bodyFa = "اگر کاهش تدریجی روزانه دشوار است، اجرای تنها $daysFa «روز بدون خرید غیراضطراری» تا پایان ماه می‌تواند کل کسری هدف پس‌انداز شما را جبران کند.",
                impactBadgeFa = "$daysFa روز صفر-خرج",
                isPositive = false
            )
        }

        // Tip 4: Momentum velocity alert or praise
        if (velocityTrend == SpendingVelocityTrend.ACCELERATING && abs(velocityChangePct) >= 10) {
            val pctFa = PersianCurrencyEngine.toPersianDigits(abs(velocityChangePct).toString())
            tips += BudgetCoachTip(
                id = "coach_velocity_accelerating",
                priority = 4,
                titleFa = "هشدار شتاب گرفتن مخارج اخیر",
                bodyFa = "سرعت خرج شما در روزهای اخیر حدود $pctFa٪ سریع‌تر از نیمه اول بازه ۳۰ روزه شده است. خریدهای اختیاری را ۲۴ ساعت به تعویق بیندازید.",
                impactBadgeFa = "+$pctFa٪ شتاب خرج",
                isPositive = false
            )
        } else if (velocityTrend == SpendingVelocityTrend.COOLING_DOWN && abs(velocityChangePct) >= 10) {
            val pctFa = PersianCurrencyEngine.toPersianDigits(abs(velocityChangePct).toString())
            tips += BudgetCoachTip(
                id = "coach_velocity_cooling",
                priority = 4,
                titleFa = "بهبود ملموس رفتار خرج در نیمه دوم ماه",
                bodyFa = "سرعت مخارج متغیر شما $pctFa٪ کمتر از الگوی قبلی شده است؛ مازاد ایجادشده را می‌توانید مستقیم به هدف پس‌انداز منتقل کنید.",
                impactBadgeFa = "-$pctFa٪ کاهش خرج",
                isPositive = true
            )
        } else if (status == BudgetCoachStatus.RECOVERY_PLAN_ACTIVE) {
            tips += BudgetCoachTip(
                id = "coach_recovery_freeze",
                priority = 2,
                titleFa = "فریز مخارج اختیاری تا پایان ماه",
                bodyFa = "با توجه به تعهدات ثابت و هزینه‌های انجام‌شده، تا ابتدای ماه بعد تنها هزینه‌های ضروری را انجام دهید تا به پس‌انداز اصلی آسیب نرسد.",
                impactBadgeFa = "حالت محافظت پس‌انداز",
                isPositive = false
            )
        }

        return tips.sortedBy { it.priority }.take(4)
    }

    private fun normalizeMonthPrefix(raw: String): String {
        val cleaned = raw.trim().replace("-", "/")
        val parts = cleaned.split("/")
        if (parts.size < 2) return cleaned
        val y = parts[0].toIntOrNull() ?: return cleaned
        val m = parts[1].toIntOrNull() ?: return cleaned
        return JalaliCalendarEngine.formatMonthPrefix(y, m)
    }

    private fun extractMonthPrefix(dateJalali: String): String? {
        val cleaned = dateJalali.trim().replace("-", "/")
        val parts = cleaned.split("/")
        if (parts.size < 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        return JalaliCalendarEngine.formatMonthPrefix(y, m)
    }
}
