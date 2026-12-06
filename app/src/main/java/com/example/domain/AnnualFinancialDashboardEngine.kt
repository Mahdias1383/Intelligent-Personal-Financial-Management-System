package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Chart perspective switch for the Annual Financial Dashboard trend line.
 */
enum class AnnualTrendChartViewMode(val labelFa: String) {
    MONTHLY_SPENDING_VS_SAVINGS("مخارج و پس‌انداز ماهانه"),
    CUMULATIVE_GROWTH("رشد تجمعی سالانه")
}

/**
 * Per-month saving consistency classification for the 12-month Jalali consistency matrix.
 */
enum class MonthSavingConsistencyStatus(
    val labelFa: String,
    val shortBadgeFa: String
) {
    EXCEEDED_TARGET("فراتر از هدف", "عالی"),
    ON_TARGET("مطابق هدف", "منظم"),
    PARTIAL_SAVING("پس‌انداز جزئی", "متوسط"),
    OVERSPENT("کسری / بدون پس‌انداز", "کسری"),
    UPCOMING_PROJECTED("پیش‌بینی ماه آتی", "آتی"),
    NO_DATA("بدون داده", "خالی")
}

/**
 * Overall annual financial growth trajectory verdict.
 */
enum class AnnualGrowthVerdict(val labelFa: String) {
    STRONG_GROWTH("رشد قدرتمند و منظم سالانه"),
    STEADY_GROWTH("رشد پایدار مالی"),
    NEEDS_DISCIPLINE("نیاز به تقویت ثبات پس‌انداز"),
    DEFICIT_WARNING("هشدار فشار مخارج سالانه"),
    NO_DATA("در انتظار ثبت داده‌های سال")
}

/**
 * Aggregated monthly financial record for a single Persian (Jalali) month (1..12) within a year.
 */
data class AnnualMonthFinancialPoint(
    val year: Int,
    val month: Int,
    val yearMonthKey: String,
    val monthNameFa: String,
    val shortMonthFa: String,
    val isCurrentMonth: Boolean,
    val isPastMonth: Boolean,
    val isFutureProjected: Boolean,
    val hasRecordedActivity: Boolean,
    val budgetSpendingToman: Long,
    val debtAndInstallmentSpendingToman: Long,
    val recurringBillsSpendingToman: Long,
    val unlinkedEventsSpendingToman: Long,
    val totalSpendingToman: Long,
    val estimatedIncomeToman: Long,
    val savingsToman: Long,
    val netCashflowToman: Long,
    val savingsTargetToman: Long,
    val debtPrincipalPaidToman: Long,
    val cumulativeSpendingToman: Long,
    val cumulativeSavingsToman: Long,
    val cumulativeWealthGrowthToman: Long,
    val savingRatePercent: Int,
    val consistencyStatus: MonthSavingConsistencyStatus,
    val monthOverMonthSavingsDeltaPercent: Int?
) {
    val metSavingsTarget: Boolean
        get() = consistencyStatus == MonthSavingConsistencyStatus.EXCEEDED_TARGET ||
            consistencyStatus == MonthSavingConsistencyStatus.ON_TARGET
}

/**
 * Seasonal Jalali quarter aggregation (بهار، تابستان، پاییز، زمستان).
 */
data class AnnualQuarterSummary(
    val quarterIndex: Int, // 1..4
    val titleFa: String,
    val monthsRangeFa: String,
    val totalSpendingToman: Long,
    val totalSavingsToman: Long,
    val netCashflowToman: Long,
    val savingRatePercent: Int,
    val consistentMonthsCount: Int,
    val activeMonthsCount: Int
)

/**
 * Complete annual dashboard analytics report aggregating 12 Jalali months of spending,
 * savings, cumulative long-term growth, quarterly performance, and saving consistency metrics.
 */
data class AnnualFinancialDashboardReport(
    val selectedYear: Int,
    val availableYears: List<Int>,
    val monthlyPoints: List<AnnualMonthFinancialPoint>,
    val quarterlySummaries: List<AnnualQuarterSummary>,
    val includeProjectedMonths: Boolean,
    val totalAnnualSpendingToman: Long,
    val totalAnnualSavingsToman: Long,
    val totalAnnualDebtPaidToman: Long,
    val totalAnnualWealthGrowthToman: Long,
    val totalAnnualNetCashflowToman: Long,
    val totalCustomSavingsGoalsBalanceToman: Long,
    val averageMonthlySpendingToman: Long,
    val averageMonthlySavingsToman: Long,
    val effectiveMonthlySavingsTargetToman: Long,
    val averageSavingRatePercent: Int,
    val savingConsistencyScorePercent: Int,
    val consistentMonthsCount: Int,
    val evaluatedMonthsCount: Int,
    val currentSavingStreakMonths: Int,
    val bestSavingStreakMonths: Int,
    val halfYearSavingsGrowthPercent: Int,
    val bestSavingMonth: AnnualMonthFinancialPoint?,
    val highestSpendingMonth: AnnualMonthFinancialPoint?,
    val maxMonthlySeriesValueToman: Long,
    val maxCumulativeValueToman: Long,
    val verdict: AnnualGrowthVerdict,
    val insightSummaryFa: String,
    val hasAnyRecordedData: Boolean
)

/**
 * Pure domain aggregation engine that synthesizes monthly spending and savings across all
 * 12 Persian (Jalali) months of a selected year from Room entities (budget categories,
 * obligations/installments, recurring bills, calendar events, savings goals, and monthly
 * income/savings preferences).
 */
object AnnualFinancialDashboardEngine {

    private val MIRRORED_BUDGET_COUNTERPARTY_NAMES = setOf(
        "هزینه‌های صوتی (میکروفون AI)",
        "هزینه‌های روزمره (ویجت سریع)"
    )

    private val SHORT_PERSIAN_MONTHS = arrayOf(
        "فرو", "ارد", "خرد", "تیر", "مرد", "شهر",
        "مهر", "آبا", "آذر", "دی", "بهم", "اسف"
    )

    fun discoverAvailableYears(
        budgetCategories: List<BudgetCategoryEntity>,
        installments: List<InstallmentEntity>,
        events: List<EventEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): List<Int> {
        val todayYear = JalaliCalendarEngine.parseJalali(todayJalali).year
        val years = mutableSetOf(todayYear - 1, todayYear, todayYear + 1)

        budgetCategories.forEach { cat ->
            parseYearFromPrefix(cat.yearMonthJalali)?.let { years.add(it) }
        }
        installments.forEach { inst ->
            parseYearFromDate(inst.dueDateJalali)?.let { years.add(it) }
            if (inst.paidDateJalali.isNotBlank()) {
                parseYearFromDate(inst.paidDateJalali)?.let { years.add(it) }
            }
        }
        events.forEach { ev ->
            parseYearFromDate(ev.dateJalali)?.let { years.add(it) }
        }
        return years.filter { it in 1395..1450 }.sorted()
    }

    fun buildAnnualReport(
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
        includeProjectedMonths: Boolean = true,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): AnnualFinancialDashboardReport {
        val today = JalaliCalendarEngine.parseJalali(todayJalali)
        val todayMonthKey = JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
        val availableYears = discoverAvailableYears(
            budgetCategories = budgetCategories,
            installments = installments,
            events = events,
            todayJalali = todayJalali
        )

        val safeIncome = monthlyIncomeToman.coerceAtLeast(0L)
        val goalsMonthlyTargetSum = savingsGoals.sumOf { it.monthlyContributionTargetToman.coerceAtLeast(0L) }
        val totalGoalsSavedBalance = savingsGoals.sumOf { it.savedAmountToman.coerceAtLeast(0L) }
        val effectiveTarget = when {
            monthlySavingsTargetToman > 0L -> monthlySavingsTargetToman
            goalsMonthlyTargetSum > 0L -> goalsMonthlyTargetSum
            safeIncome > 0L -> (safeIncome * 20L) / 100L
            else -> 0L
        }

        val obligationsById = obligations.associateBy { it.id }
        val mirroredCounterpartyIds = counterparties
            .filter { it.name in MIRRORED_BUDGET_COUNTERPARTY_NAMES }
            .map { it.id }
            .toSet()

        val activeRecurringBills = recurringBills.filter { it.isActive }
        val activeRecurringMonthlyTotal = activeRecurringBills.sumOf { it.monthlyEquivalentToman }

        // Group budget categories by normalized YYYY/MM for selectedYear
        val budgetsByMonth = budgetCategories
            .groupBy { normalizeMonthPrefix(it.yearMonthJalali) }

        // Group non-receivable installments by month key (paidDateJalali if paid, else dueDateJalali)
        val installmentsByMonth = mutableMapOf<String, MutableList<InstallmentEntity>>()
        installments.forEach { inst ->
            val ob = obligationsById[inst.obligationId]
            if (ob != null && ob.categoryEnum.isReceivable) return@forEach
            val effectiveDate = if (inst.statusEnum == InstallmentStatus.PAID && inst.paidDateJalali.isNotBlank()) {
                inst.paidDateJalali
            } else {
                inst.dueDateJalali
            }
            val ym = extractMonthPrefix(effectiveDate) ?: return@forEach
            if (parseYearFromPrefix(ym) == selectedYear) {
                installmentsByMonth.getOrPut(ym) { mutableListOf() }.add(inst)
            }
        }

        // Group unlinked calendar expense events by month key
        val unlinkedEventsByMonth = mutableMapOf<String, MutableList<EventEntity>>()
        events.forEach { ev ->
            if (ev.obligationId != null || ev.amountToman <= 0L) return@forEach
            val ym = extractMonthPrefix(ev.dateJalali) ?: return@forEach
            if (parseYearFromPrefix(ym) == selectedYear) {
                unlinkedEventsByMonth.getOrPut(ym) { mutableListOf() }.add(ev)
            }
        }

        val monthlyPoints = mutableListOf<AnnualMonthFinancialPoint>()
        var runningSpending = 0L
        var runningSavings = 0L
        var runningWealthGrowth = 0L
        var previousSavings: Long? = null
        var anyRecordedActivity = false

        for (month in 1..12) {
            val monthKey = JalaliCalendarEngine.formatMonthPrefix(selectedYear, month)
            val isCurrent = monthKey == todayMonthKey
            val isFuture = (selectedYear > today.year) || (selectedYear == today.year && month > today.month)
            val isPast = !isCurrent && !isFuture

            val monthBudgets = budgetsByMonth[monthKey].orEmpty()
            val budgetSpent = monthBudgets.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
            val hasBudgetDataForMonth = monthBudgets.isNotEmpty()

            val monthInstallments = installmentsByMonth[monthKey].orEmpty()
            var debtInstallmentSpend = 0L
            var debtPrincipalPaid = 0L
            monthInstallments.forEach { inst ->
                val ob = obligationsById[inst.obligationId]
                val isMirroredBudgetExpense = ob != null && ob.counterpartyId in mirroredCounterpartyIds
                // Prevent double-counting voice/quick-add expenses when budget categories already track that month
                if (isMirroredBudgetExpense && hasBudgetDataForMonth) {
                    return@forEach
                }
                val paidAmt = when (inst.statusEnum) {
                    InstallmentStatus.PAID -> inst.amountToman.coerceAtLeast(inst.paidAmountToman)
                    InstallmentStatus.PARTIAL -> inst.paidAmountToman.coerceAtLeast(0L)
                    else -> 0L
                }
                val spendAmt = if (isFuture) {
                    inst.amountToman.coerceAtLeast(0L)
                } else {
                    if (paidAmt > 0L) paidAmt else inst.amountToman.coerceAtLeast(0L)
                }
                debtInstallmentSpend += spendAmt
                if (!isMirroredBudgetExpense) {
                    debtPrincipalPaid += paidAmt
                }
            }

            // Recurring bills paid in this month (or projected for future months)
            val paidRecurringThisMonth = activeRecurringBills
                .filter { normalizeMonthPrefix(it.lastPaidYearMonthJalali) == monthKey }
                .sumOf { it.monthlyEquivalentToman }

            val recurringSpend = when {
                hasBudgetDataForMonth -> {
                    // Only count bills not auto-deducted into budget categories
                    activeRecurringBills
                        .filter { !it.autoDeductFromBudget && normalizeMonthPrefix(it.lastPaidYearMonthJalali) == monthKey }
                        .sumOf { it.monthlyEquivalentToman }
                }
                paidRecurringThisMonth > 0L -> paidRecurringThisMonth
                isFuture && includeProjectedMonths && activeRecurringMonthlyTotal > 0L -> activeRecurringMonthlyTotal
                else -> 0L
            }

            val eventSpend = unlinkedEventsByMonth[monthKey].orEmpty()
                .sumOf { it.amountToman.coerceAtLeast(0L) }

            val hasRecordedInMonth = budgetSpent > 0L ||
                monthInstallments.isNotEmpty() ||
                paidRecurringThisMonth > 0L ||
                eventSpend > 0L ||
                (isCurrent && currentMonthRecordedSavingsToman > 0L)

            if (hasRecordedInMonth) {
                anyRecordedActivity = true
            }

            val totalSpending = if (isFuture && !includeProjectedMonths) {
                0L
            } else {
                (budgetSpent + debtInstallmentSpend + recurringSpend + eventSpend).coerceAtLeast(0L)
            }

            // Compute monthly savings & net cashflow
            val monthIncomeForCalc = when {
                isFuture && !includeProjectedMonths -> 0L
                hasRecordedInMonth || (isFuture && includeProjectedMonths && totalSpending > 0L) -> safeIncome
                isCurrent && safeIncome > 0L -> safeIncome
                else -> 0L
            }

            val rawSurplus = if (monthIncomeForCalc > 0L) {
                monthIncomeForCalc - totalSpending
            } else {
                0L
            }

            val monthSavings = when {
                isFuture && !includeProjectedMonths -> 0L
                isCurrent -> {
                    when {
                        currentMonthRecordedSavingsToman > 0L -> currentMonthRecordedSavingsToman
                        rawSurplus > 0L -> rawSurplus
                        else -> 0L
                    }
                }
                hasRecordedInMonth -> rawSurplus.coerceAtLeast(0L)
                isFuture && includeProjectedMonths && totalSpending > 0L -> {
                    when {
                        rawSurplus > 0L -> rawSurplus
                        else -> 0L
                    }
                }
                else -> 0L
            }

            val netCashflow = when {
                isFuture && !includeProjectedMonths -> 0L
                monthIncomeForCalc > 0L -> monthIncomeForCalc - totalSpending
                isCurrent && currentMonthRecordedSavingsToman > 0L -> currentMonthRecordedSavingsToman
                hasRecordedInMonth -> -totalSpending
                else -> 0L
            }

            val savingRatePct = when {
                monthIncomeForCalc > 0L -> ((monthSavings.toDouble() / monthIncomeForCalc.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
                monthSavings > 0L && (monthSavings + totalSpending) > 0L -> {
                    ((monthSavings.toDouble() / (monthSavings + totalSpending).toDouble()) * 100.0)
                        .roundToInt()
                        .coerceIn(0, 100)
                }
                else -> 0
            }

            val consistencyStatus = when {
                isFuture -> {
                    if (includeProjectedMonths && (totalSpending > 0L || monthSavings > 0L)) {
                        MonthSavingConsistencyStatus.UPCOMING_PROJECTED
                    } else {
                        MonthSavingConsistencyStatus.NO_DATA
                    }
                }
                !hasRecordedInMonth && monthSavings <= 0L -> MonthSavingConsistencyStatus.NO_DATA
                effectiveTarget > 0L && monthSavings >= (effectiveTarget * 110L) / 100L ->
                    MonthSavingConsistencyStatus.EXCEEDED_TARGET
                effectiveTarget > 0L && monthSavings >= effectiveTarget ->
                    MonthSavingConsistencyStatus.ON_TARGET
                effectiveTarget == 0L && savingRatePct >= 20 ->
                    MonthSavingConsistencyStatus.EXCEEDED_TARGET
                effectiveTarget == 0L && savingRatePct >= 10 ->
                    MonthSavingConsistencyStatus.ON_TARGET
                monthSavings > 0L -> MonthSavingConsistencyStatus.PARTIAL_SAVING
                else -> MonthSavingConsistencyStatus.OVERSPENT
            }

            val shouldAccumulate = !isFuture || includeProjectedMonths
            if (shouldAccumulate) {
                runningSpending += totalSpending
                runningSavings += monthSavings
                runningWealthGrowth += (monthSavings + debtPrincipalPaid)
            }

            val momSavingsDelta: Int? = if (!shouldAccumulate || (!hasRecordedInMonth && !isFuture)) {
                null
            } else {
                previousSavings?.let { prev ->
                    when {
                        prev > 0L -> (((monthSavings - prev).toDouble() / prev.toDouble()) * 100.0)
                            .roundToInt()
                            .coerceIn(-999, 999)
                        monthSavings > 0L -> 100
                        else -> 0
                    }
                }
            }
            if (hasRecordedInMonth || (isFuture && includeProjectedMonths && monthSavings > 0L)) {
                previousSavings = monthSavings
            }

            monthlyPoints.add(
                AnnualMonthFinancialPoint(
                    year = selectedYear,
                    month = month,
                    yearMonthKey = monthKey,
                    monthNameFa = JalaliCalendarEngine.getMonthName(month),
                    shortMonthFa = SHORT_PERSIAN_MONTHS[month - 1],
                    isCurrentMonth = isCurrent,
                    isPastMonth = isPast,
                    isFutureProjected = isFuture,
                    hasRecordedActivity = hasRecordedInMonth,
                    budgetSpendingToman = budgetSpent,
                    debtAndInstallmentSpendingToman = debtInstallmentSpend,
                    recurringBillsSpendingToman = recurringSpend,
                    unlinkedEventsSpendingToman = eventSpend,
                    totalSpendingToman = totalSpending,
                    estimatedIncomeToman = monthIncomeForCalc,
                    savingsToman = monthSavings,
                    netCashflowToman = netCashflow,
                    savingsTargetToman = effectiveTarget,
                    debtPrincipalPaidToman = debtPrincipalPaid,
                    cumulativeSpendingToman = runningSpending,
                    cumulativeSavingsToman = runningSavings,
                    cumulativeWealthGrowthToman = runningWealthGrowth,
                    savingRatePercent = savingRatePct,
                    consistencyStatus = consistencyStatus,
                    monthOverMonthSavingsDeltaPercent = momSavingsDelta
                )
            )
        }

        // Compute saving consistency metrics strictly on actual/elapsed months with data
        val evaluatedActualMonths = monthlyPoints.filter {
            !it.isFutureProjected && it.consistencyStatus != MonthSavingConsistencyStatus.NO_DATA
        }
        val consistentMonthsCount = evaluatedActualMonths.count { it.metSavingsTarget }

        // Streaks across elapsed months
        var bestStreak = 0
        var runningStreak = 0
        monthlyPoints.filter { !it.isFutureProjected }.forEach { pt ->
            if (pt.metSavingsTarget) {
                runningStreak++
                if (runningStreak > bestStreak) bestStreak = runningStreak
            } else if (pt.consistencyStatus != MonthSavingConsistencyStatus.NO_DATA) {
                runningStreak = 0
            }
        }
        // Current streak looking backwards from the latest evaluated month
        var currentStreak = 0
        for (pt in evaluatedActualMonths.asReversed()) {
            if (pt.metSavingsTarget) {
                currentStreak++
            } else {
                break
            }
        }

        // Consistency score combines Target Hit Rate (70%) + Saving Stability (30%)
        val consistencyScore = if (evaluatedActualMonths.isEmpty()) {
            0
        } else {
            val hitRatio = consistentMonthsCount.toDouble() / evaluatedActualMonths.size.toDouble()
            val savingsValues = evaluatedActualMonths.map { it.savingsToman.toDouble() }
            val mean = savingsValues.average()
            val stabilityFactor = if (mean > 0.0 && savingsValues.size >= 2) {
                val variance = savingsValues.sumOf { (it - mean) * (it - mean) } / savingsValues.size
                val cv = sqrt(variance) / mean
                (1.0 - cv.coerceIn(0.0, 1.0))
            } else if (mean > 0.0) {
                1.0
            } else {
                0.0
            }
            val partialCredit = evaluatedActualMonths.count {
                it.consistencyStatus == MonthSavingConsistencyStatus.PARTIAL_SAVING
            }.toDouble() / evaluatedActualMonths.size.toDouble() * 0.25
            (((hitRatio * 0.70) + (stabilityFactor * 0.30) + partialCredit) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }

        val activeScopePoints = if (includeProjectedMonths) {
            monthlyPoints.filter { it.hasRecordedActivity || (it.isFutureProjected && (it.totalSpendingToman > 0L || it.savingsToman > 0L)) }
        } else {
            monthlyPoints.filter { !it.isFutureProjected && it.hasRecordedActivity }
        }

        val totalSpending = activeScopePoints.sumOf { it.totalSpendingToman }
        val totalSavings = activeScopePoints.sumOf { it.savingsToman }
        val totalDebtPaid = activeScopePoints.sumOf { it.debtPrincipalPaidToman }
        val totalWealthGrowth = totalSavings + totalDebtPaid
        val totalNetCashflow = activeScopePoints.sumOf { it.netCashflowToman }

        val activeCount = activeScopePoints.size.coerceAtLeast(1)
        val avgSpending = if (activeScopePoints.isNotEmpty()) totalSpending / activeCount else 0L
        val avgSavings = if (activeScopePoints.isNotEmpty()) totalSavings / activeCount else 0L

        val totalIncomeInScope = activeScopePoints.sumOf { it.estimatedIncomeToman }
        val avgSavingRate = when {
            totalIncomeInScope > 0L -> ((totalSavings.toDouble() / totalIncomeInScope.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            (totalSavings + totalSpending) > 0L -> ((totalSavings.toDouble() / (totalSavings + totalSpending).toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            else -> 0
        }

        // H2 vs H1 savings trend
        val h1Savings = monthlyPoints.take(6).sumOf { it.savingsToman }
        val h2Savings = monthlyPoints.drop(6).sumOf { it.savingsToman }
        val halfYearGrowthPct = when {
            h1Savings > 0L -> (((h2Savings - h1Savings).toDouble() / h1Savings.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(-999, 999)
            h2Savings > 0L -> 100
            else -> 0
        }

        val bestSavingMonth = activeScopePoints.filter { it.savingsToman > 0L }.maxByOrNull { it.savingsToman }
        val highestSpendingMonth = activeScopePoints.filter { it.totalSpendingToman > 0L }.maxByOrNull { it.totalSpendingToman }

        val maxMonthlySeriesVal = monthlyPoints.maxOfOrNull {
            maxOf(it.totalSpendingToman, it.savingsToman, if (anyRecordedActivity) effectiveTarget else 0L)
        } ?: 0L
        val maxCumulativeVal = monthlyPoints.maxOfOrNull {
            maxOf(it.cumulativeWealthGrowthToman, it.cumulativeSavingsToman, it.cumulativeSpendingToman)
        } ?: 0L

        // Build 4 Persian seasonal quarters
        val quarters = listOf(
            Triple(1, "بهار", "فروردین تا خرداد"),
            Triple(2, "تابستان", "تیر تا شهریور"),
            Triple(3, "پاییز", "مهر تا آذر"),
            Triple(4, "زمستان", "دی تا اسفند")
        ).map { (qIdx, title, range) ->
            val qMonths = monthlyPoints.subList((qIdx - 1) * 3, qIdx * 3)
            val qActive = qMonths.filter {
                it.hasRecordedActivity || (includeProjectedMonths && it.isFutureProjected && (it.totalSpendingToman > 0L || it.savingsToman > 0L))
            }
            val qSpend = qActive.sumOf { it.totalSpendingToman }
            val qSave = qActive.sumOf { it.savingsToman }
            val qInc = qActive.sumOf { it.estimatedIncomeToman }
            val qNet = qActive.sumOf { it.netCashflowToman }
            val qRate = when {
                qInc > 0L -> ((qSave.toDouble() / qInc.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                (qSave + qSpend) > 0L -> ((qSave.toDouble() / (qSave + qSpend).toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                else -> 0
            }
            AnnualQuarterSummary(
                quarterIndex = qIdx,
                titleFa = title,
                monthsRangeFa = range,
                totalSpendingToman = qSpend,
                totalSavingsToman = qSave,
                netCashflowToman = qNet,
                savingRatePercent = qRate,
                consistentMonthsCount = qMonths.count { it.metSavingsTarget },
                activeMonthsCount = qActive.size
            )
        }

        val verdict = when {
            !anyRecordedActivity && activeScopePoints.isEmpty() -> AnnualGrowthVerdict.NO_DATA
            consistencyScore >= 75 && totalSavings > 0L -> AnnualGrowthVerdict.STRONG_GROWTH
            totalSavings > 0L && avgSavingRate >= 12 -> AnnualGrowthVerdict.STEADY_GROWTH
            totalNetCashflow < 0L -> AnnualGrowthVerdict.DEFICIT_WARNING
            else -> AnnualGrowthVerdict.NEEDS_DISCIPLINE
        }

        val insightSummaryFa = when (verdict) {
            AnnualGrowthVerdict.NO_DATA ->
                "هنوز تراکنش یا بودجه‌ای برای سال $selectedYear ثبت نشده است؛ با ثبت هزینه‌ها و اهداف پس‌انداز، خط روند سالانه به‌صورت خودکار ترسیم می‌شود."
            AnnualGrowthVerdict.STRONG_GROWTH ->
                "عملکرد سال $selectedYear درخشان است: نرخ پس‌انداز میانگین $avgSavingRate٪ و امتیاز ثبات $consistencyScore از ۱۰۰ نشان‌دهنده رشد پایدار دارایی شماست."
            AnnualGrowthVerdict.STEADY_GROWTH ->
                "مسیر رشد مالی سال $selectedYear مثبت است و در $consistentMonthsCount ماه از ${evaluatedActualMonths.size.coerceAtLeast(1)} ماه ارزیابی‌شده به هدف پس‌انداز رسیده‌اید."
            AnnualGrowthVerdict.NEEDS_DISCIPLINE ->
                "نوسان هزینه‌ها در برخی ماه‌های سال $selectedYear باعث افت ثبات پس‌انداز شده است؛ تعیین سقف ثابت در دسته‌های پرمصرف، شیب رشد را صعودی می‌کند."
            AnnualGrowthVerdict.DEFICIT_WARNING ->
                "مجموع هزینه‌ها و اقساط در سال $selectedYear از درآمد برآوردی پیشی گرفته است؛ اولویت‌بندی بدهی‌ها و کنترل مخارج متغیر توصیه می‌شود."
        }

        return AnnualFinancialDashboardReport(
            selectedYear = selectedYear,
            availableYears = availableYears,
            monthlyPoints = monthlyPoints,
            quarterlySummaries = quarters,
            includeProjectedMonths = includeProjectedMonths,
            totalAnnualSpendingToman = totalSpending,
            totalAnnualSavingsToman = totalSavings,
            totalAnnualDebtPaidToman = totalDebtPaid,
            totalAnnualWealthGrowthToman = totalWealthGrowth,
            totalAnnualNetCashflowToman = totalNetCashflow,
            totalCustomSavingsGoalsBalanceToman = totalGoalsSavedBalance,
            averageMonthlySpendingToman = avgSpending,
            averageMonthlySavingsToman = avgSavings,
            effectiveMonthlySavingsTargetToman = effectiveTarget,
            averageSavingRatePercent = avgSavingRate,
            savingConsistencyScorePercent = consistencyScore,
            consistentMonthsCount = consistentMonthsCount,
            evaluatedMonthsCount = evaluatedActualMonths.size,
            currentSavingStreakMonths = currentStreak,
            bestSavingStreakMonths = bestStreak,
            halfYearSavingsGrowthPercent = halfYearGrowthPct,
            bestSavingMonth = bestSavingMonth,
            highestSpendingMonth = highestSpendingMonth,
            maxMonthlySeriesValueToman = maxMonthlySeriesVal,
            maxCumulativeValueToman = maxCumulativeVal,
            verdict = verdict,
            insightSummaryFa = insightSummaryFa,
            hasAnyRecordedData = anyRecordedActivity || activeScopePoints.isNotEmpty()
        )
    }

    private fun normalizeMonthPrefix(raw: String): String {
        val cleaned = raw.trim().replace("-", "/")
        val parts = cleaned.split("/")
        if (parts.size < 2) return cleaned
        val y = parts[0].toIntOrNull() ?: return cleaned
        val m = parts[1].toIntOrNull() ?: return cleaned
        if (m !in 1..12) return cleaned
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

    private fun parseYearFromPrefix(prefix: String): Int? {
        return prefix.trim().replace("-", "/").split("/").firstOrNull()?.toIntOrNull()
    }

    private fun parseYearFromDate(dateJalali: String): Int? {
        return dateJalali.trim().replace("-", "/").split("/").firstOrNull()?.toIntOrNull()
    }
}
