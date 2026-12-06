package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * User-configurable anomaly sensitivity threshold for the periodic Financial Health Check.
 */
enum class HealthCheckSensitivity(
    val thresholdPercent: Int,
    val labelFa: String,
    val shortLabelFa: String
) {
    STRICT(15, "حساس (انحراف ۱۵٪+)", "حساس ۱۵٪"),
    BALANCED(25, "متعادل (انحراف ۲۵٪+)", "متعادل ۲۵٪"),
    RELAXED(40, "منعطف (انحراف ۴۰٪+)", "منعطف ۴۰٪")
}

/**
 * Overall verdict produced by a Financial Health Check run.
 */
enum class FinancialHealthCheckStatus(
    val badgeFa: String,
    val shouldNotifyUser: Boolean,
    val isCritical: Boolean
) {
    HEALTHY_ON_NORM("مطابق الگوی تاریخی", false, false),
    MILD_DEVIATION("انحراف خفیف مخارج", false, false),
    SIGNIFICANT_DEVIATION("انحراف قابل‌توجه از الگو", true, false),
    CRITICAL_ANOMALY("هشدار جهش غیرعادی مخارج", true, true),
    INSUFFICIENT_HISTORY("در حال یادگیری الگوی تاریخی", false, false)
}

/**
 * Severity tier of an individual detected spending pattern anomaly.
 */
enum class SpendingDeviationSeverity(val labelFa: String) {
    INFO("نکته پایشی"),
    WARNING("هشدار انحراف"),
    CRITICAL("جهش غیرعادی")
}

/**
 * Domain scope of a detected spending pattern deviation.
 */
enum class SpendingDeviationDomain(val labelFa: String) {
    OVERALL_MONTHLY_SPEND("کل مخارج ماهانه"),
    CATEGORY_SPIKE("جهش دسته‌بندی هزینه"),
    DEBT_OUTFLOW_SURGE("فشار اقساط و بدهی"),
    LARGE_SINGLE_EXPENSE("تراکنش بزرگ غیرمعمول"),
    SAVINGS_RATE_DROP("افت نرخ پس‌انداز")
}

/**
 * A single quantified behavioral spending anomaly paired with a concrete actionable tip.
 */
data class SpendingDeviationFinding(
    val id: String,
    val domain: SpendingDeviationDomain,
    val severity: SpendingDeviationSeverity,
    val titleFa: String,
    val categoryOrMetricFa: String,
    val historicalBaselineToman: Long,
    val currentMeasuredToman: Long,
    val excessToman: Long,
    val deviationPercent: Int,
    val zScore: Double?,
    val detailFa: String,
    val actionableTipFa: String
)

/**
 * Complete Financial Health Check report comparing current-month spending patterns against
 * multi-month historical norms, including score, deviation findings, actionable coaching tips,
 * and ready-to-deliver notification copy.
 */
data class FinancialHealthCheckReport(
    val todayJalali: String,
    val currentYearMonthJalali: String,
    val shamsiMonthNameFa: String,
    val daysElapsedInMonth: Int,
    val daysRemainingInMonth: Int,
    val monthLengthDays: Int,
    val sensitivity: HealthCheckSensitivity,
    val historicalMonthsAnalyzedCount: Int,
    val historicalMonthlyMeanToman: Long,
    val historicalMonthlyStdDevToman: Long,
    val currentMonthActualSpendToman: Long,
    val currentMonthProjectedSpendToman: Long,
    val overallDeviationPercent: Int,
    val overallZScore: Double?,
    val healthScore: Int, // 0..100
    val status: FinancialHealthCheckStatus,
    val findings: List<SpendingDeviationFinding>,
    val actionableTipsFa: List<String>,
    val shouldNotify: Boolean,
    val hasCriticalAnomaly: Boolean,
    val alertSignature: String,
    val notificationTitleFa: String,
    val notificationShortTextFa: String,
    val notificationExpandedLinesFa: List<String>
)

/**
 * Pure-JVM statistical transaction-pattern & spending-behavior anomaly analyzer.
 *
 * Evaluates current Shamsi month spending against up to 6 prior historical months across:
 * 1. Overall monthly spending pace & total vs. historical mean & standard deviation (Z-score).
 * 2. Per-category budget spending spikes vs. each category's historical average.
 * 3. Installment & debt outflow surges vs. historical debt-payment norm.
 * 4. Unusually large individual expense events (>= 2x historical average event size).
 * 5. Savings rate drop compared against historical saving rate norm.
 */
object FinancialHealthCheckEngine {

    private val MIRRORED_BUDGET_COUNTERPARTY_NAMES = setOf(
        "هزینه‌های صوتی (میکروفون AI)",
        "هزینه‌های روزمره (ویجت سریع)"
    )

    private const val HISTORICAL_LOOKBACK_MONTHS = 6
    private const val MIN_DAYS_FOR_FULL_PACE_PROJECTION = 5

    fun analyze(
        budgetCategories: List<BudgetCategoryEntity>,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        recurringBills: List<RecurringBillEntity>,
        events: List<EventEntity>,
        monthlyIncomeToman: Long,
        sensitivity: HealthCheckSensitivity = HealthCheckSensitivity.BALANCED,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): FinancialHealthCheckReport {
        val today = JalaliCalendarEngine.parseJalali(todayJalali)
        val monthLengthDays = JalaliCalendarEngine.getJalaliMonthLength(today.year, today.month).coerceIn(29, 31)
        val daysElapsed = today.day.coerceIn(1, monthLengthDays)
        val daysRemaining = (monthLengthDays - daysElapsed).coerceAtLeast(0)
        val currentYm = JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
        val shamsiMonthName = JalaliCalendarEngine.getMonthName(today.month)

        val historicalMonths = buildPriorMonthKeys(today.year, today.month, HISTORICAL_LOOKBACK_MONTHS)
        val obligationsById = obligations.associateBy { it.id }
        val mirroredCpIds = counterparties
            .filter { it.name in MIRRORED_BUDGET_COUNTERPARTY_NAMES }
            .map { it.id }
            .toSet()

        val activeRecurringMonthlyTotal = recurringBills
            .filter { it.isActive }
            .sumOf { it.monthlyEquivalentToman.coerceAtLeast(0L) }

        val budgetsByYm = budgetCategories.groupBy { normalizeMonthPrefix(it.yearMonthJalali) }

        // Group non-receivable, non-mirrored installments by month key
        val debtInstallmentsByYm = mutableMapOf<String, MutableList<InstallmentEntity>>()
        installments.forEach { inst ->
            val ob = obligationsById[inst.obligationId]
            if (ob != null && ob.categoryEnum.isReceivable) return@forEach
            if (ob != null && ob.counterpartyId in mirroredCpIds) return@forEach
            val date = if (inst.statusEnum == InstallmentStatus.PAID && inst.paidDateJalali.isNotBlank()) {
                inst.paidDateJalali
            } else {
                inst.dueDateJalali
            }
            val ym = extractMonthPrefix(date) ?: return@forEach
            debtInstallmentsByYm.getOrPut(ym) { mutableListOf() }.add(inst)
        }

        // Group unlinked positive expense events by month key
        val expenseEventsByYm = mutableMapOf<String, MutableList<EventEntity>>()
        events.forEach { ev ->
            if (ev.obligationId != null || ev.amountToman <= 0L) return@forEach
            val ym = extractMonthPrefix(ev.dateJalali) ?: return@forEach
            expenseEventsByYm.getOrPut(ym) { mutableListOf() }.add(ev)
        }

        fun computeMonthSpendBreakdown(ym: String): MonthSpendBreakdown {
            val monthBudgets = budgetsByYm[ym].orEmpty()
            val budgetSpend = monthBudgets.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
            val monthInst = debtInstallmentsByYm[ym].orEmpty()
            val debtSpend = monthInst.sumOf { inst ->
                if (inst.statusEnum == InstallmentStatus.PAID) {
                    inst.paidAmountToman.takeIf { it > 0L } ?: inst.amountToman
                } else {
                    inst.paidAmountToman.coerceAtLeast(0L).takeIf { it > 0L } ?: inst.amountToman
                }
            }
            val monthEvents = expenseEventsByYm[ym].orEmpty()
            val eventSpend = monthEvents.sumOf { it.amountToman.coerceAtLeast(0L) }
            val hasActivity = budgetSpend > 0L || debtSpend > 0L || eventSpend > 0L
            val recurringShare = if (hasActivity) activeRecurringMonthlyTotal else 0L
            return MonthSpendBreakdown(
                yearMonth = ym,
                budgetSpendToman = budgetSpend,
                debtSpendToman = debtSpend,
                eventSpendToman = eventSpend,
                recurringSpendToman = recurringShare,
                totalSpendToman = budgetSpend + debtSpend + eventSpend + recurringShare,
                hasActivity = hasActivity
            )
        }

        val currentBreakdown = computeMonthSpendBreakdown(currentYm)
        val historicalBreakdowns = historicalMonths
            .map { computeMonthSpendBreakdown(it) }
            .filter { it.hasActivity && it.totalSpendToman > 0L }

        val historicalCount = historicalBreakdowns.size
        val historicalTotals = historicalBreakdowns.map { it.totalSpendToman }
        val historicalMean = if (historicalTotals.isNotEmpty()) {
            historicalTotals.average().roundToLong()
        } else {
            // Fallback to sum of current month budget limits if user has no prior months yet
            budgetsByYm[currentYm].orEmpty().sumOf { it.monthlyLimitToman.coerceAtLeast(0L) }
        }
        val historicalStdDev = if (historicalTotals.size >= 2) {
            val meanDouble = historicalTotals.average()
            val variance = historicalTotals.sumOf { (it - meanDouble) * (it - meanDouble) } / historicalTotals.size.toDouble()
            sqrt(variance).roundToLong()
        } else {
            0L
        }

        // Pro-rated / projected current month spending:
        // Fixed obligations (debt + recurring) occur once per month, whereas variable budget/event
        // spending scales with elapsed days in the month.
        val elapsedFraction = (daysElapsed.toDouble() / monthLengthDays.toDouble()).coerceIn(0.15, 1.0)
        val variableActual = currentBreakdown.budgetSpendToman + currentBreakdown.eventSpendToman
        val projectedVariable = if (daysElapsed >= MIN_DAYS_FOR_FULL_PACE_PROJECTION && daysRemaining > 0 && variableActual > 0L) {
            (variableActual.toDouble() / elapsedFraction).roundToLong()
        } else {
            variableActual
        }
        val fixedActual = currentBreakdown.debtSpendToman + currentBreakdown.recurringSpendToman
        val projectedTotalSpend = maxOf(currentBreakdown.totalSpendToman, projectedVariable + fixedActual)

        val measuredForDeviation = if (currentBreakdown.totalSpendToman >= historicalMean) {
            maxOf(currentBreakdown.totalSpendToman, projectedTotalSpend)
        } else {
            projectedTotalSpend
        }

        val overallDeviationPct = if (historicalMean > 0L && currentBreakdown.hasActivity) {
            (((measuredForDeviation - historicalMean).toDouble() / historicalMean.toDouble()) * 100.0).roundToInt()
        } else {
            0
        }

        val overallZScore: Double? = if (historicalStdDev > 0L && historicalCount >= 2 && currentBreakdown.hasActivity) {
            (measuredForDeviation - historicalMean).toDouble() / historicalStdDev.toDouble()
        } else {
            null
        }

        val findings = mutableListOf<SpendingDeviationFinding>()
        val thresholdPct = sensitivity.thresholdPercent
        val criticalThresholdPct = (thresholdPct * 2).coerceAtLeast(45)

        // ---------------------------------------------------------------------
        // CHECK 1: OVERALL MONTHLY SPENDING DEVIATION VS. HISTORICAL NORM
        // ---------------------------------------------------------------------
        if (historicalCount >= 1 && historicalMean > 0L && overallDeviationPct >= thresholdPct) {
            val isCrit = overallDeviationPct >= criticalThresholdPct || (overallZScore != null && overallZScore >= 2.0)
            val excess = (measuredForDeviation - historicalMean).coerceAtLeast(0L)
            val dailyCapSuggestion = if (daysRemaining > 0) {
                val remainingSafe = (historicalMean - currentBreakdown.totalSpendToman).coerceAtLeast(0L)
                if (remainingSafe > 0L) {
                    val dailyFmt = fmtAmt(remainingSafe / daysRemaining.toLong(), currencyUnit, privacyMasked)
                    "برای بازگشت به الگوی تاریخی، مخارج متغیر روزانه خود را در ${toFa(daysRemaining)} روز باقی‌مانده زیر $dailyFmt نگه دارید."
                } else {
                    "سقف میانگین تاریخی این ماه عبور کرده است؛ خریدهای غیرضروری را تا شروع ماه بعد به تعویق بیندازید."
                }
            } else {
                "مخارج این ماه را پیش از شروع ماه جدید بازبینی کرده و سقف دسته‌های پرهزینه را اصلاح کنید."
            }

            findings.add(
                SpendingDeviationFinding(
                    id = "overall_monthly_spend",
                    domain = SpendingDeviationDomain.OVERALL_MONTHLY_SPEND,
                    severity = if (isCrit) SpendingDeviationSeverity.CRITICAL else SpendingDeviationSeverity.WARNING,
                    titleFa = if (isCrit) {
                        "جهش قابل‌توجه کل مخارج ماهانه (+${toFa(overallDeviationPct)}٪)"
                    } else {
                        "افزایش مخارج ماهانه نسبت به میانگین تاریخی (+${toFa(overallDeviationPct)}٪)"
                    },
                    categoryOrMetricFa = "کل مخارج $shamsiMonthName",
                    historicalBaselineToman = historicalMean,
                    currentMeasuredToman = measuredForDeviation,
                    excessToman = excess,
                    deviationPercent = overallDeviationPct,
                    zScore = overallZScore,
                    detailFa = "روند مخارج این ماه (${fmtAmt(measuredForDeviation, currencyUnit, privacyMasked)}) حدود ${toFa(overallDeviationPct)}٪ بالاتر از میانگین ${toFa(historicalCount)} ماه گذشته (${fmtAmt(historicalMean, currencyUnit, privacyMasked)}) است.",
                    actionableTipFa = dailyCapSuggestion
                )
            )
        }

        // ---------------------------------------------------------------------
        // CHECK 2: PER-CATEGORY BUDGET SPENDING SPIKES VS. CATEGORY NORM
        // ---------------------------------------------------------------------
        val currentBudgets = budgetsByYm[currentYm].orEmpty()
        val historicalBudgetsByKey = mutableMapOf<String, MutableList<Long>>()
        historicalMonths.forEach { ym ->
            budgetsByYm[ym].orEmpty().forEach { cat ->
                if (cat.actualSpentToman > 0L) {
                    val key = normalizeCategoryKey(cat.name, cat.iconKey)
                    historicalBudgetsByKey.getOrPut(key) { mutableListOf() }.add(cat.actualSpentToman)
                }
            }
        }

        currentBudgets.forEach { cat ->
            val currentSpent = cat.actualSpentToman.coerceAtLeast(0L)
            if (currentSpent <= 0L) return@forEach
            val key = normalizeCategoryKey(cat.name, cat.iconKey)
            val histSamples = historicalBudgetsByKey[key].orEmpty()
            val baseline = when {
                histSamples.isNotEmpty() -> histSamples.average().roundToLong()
                cat.monthlyLimitToman > 0L -> cat.monthlyLimitToman
                else -> 0L
            }
            if (baseline <= 0L) return@forEach

            val devPct = (((currentSpent - baseline).toDouble() / baseline.toDouble()) * 100.0).roundToInt()
            if (devPct >= thresholdPct) {
                val excess = (currentSpent - baseline).coerceAtLeast(0L)
                val isCrit = devPct >= criticalThresholdPct
                val catStd = if (histSamples.size >= 2) {
                    val avg = histSamples.average()
                    sqrt(histSamples.sumOf { (it - avg) * (it - avg) } / histSamples.size.toDouble())
                } else {
                    0.0
                }
                val catZ = if (catStd > 0.0) (currentSpent - baseline).toDouble() / catStd else null
                val trimTarget = ceil(excess.toDouble() / 2.0).toLong()

                findings.add(
                    SpendingDeviationFinding(
                        id = "category_spike_$key",
                        domain = SpendingDeviationDomain.CATEGORY_SPIKE,
                        severity = if (isCrit) SpendingDeviationSeverity.CRITICAL else SpendingDeviationSeverity.WARNING,
                        titleFa = "جهش هزینه در دسته «${cat.name}» (+${toFa(devPct)}٪)",
                        categoryOrMetricFa = cat.name,
                        historicalBaselineToman = baseline,
                        currentMeasuredToman = currentSpent,
                        excessToman = excess,
                        deviationPercent = devPct,
                        zScore = catZ,
                        detailFa = "هزینه «${cat.name}» به ${fmtAmt(currentSpent, currencyUnit, privacyMasked)} رسیده که ${toFa(devPct)}٪ بیشتر از الگوی معمول (${fmtAmt(baseline, currencyUnit, privacyMasked)}) است.",
                        actionableTipFa = "در دسته «${cat.name}» حداقل ${fmtAmt(trimTarget, currencyUnit, privacyMasked)} صرفه‌جویی هدفمند انجام دهید یا سقف هشدار زودهنگام برای آن فعال کنید."
                    )
                )
            }
        }

        // ---------------------------------------------------------------------
        // CHECK 3: DEBT & INSTALLMENT OUTFLOW SURGE
        // ---------------------------------------------------------------------
        val historicalDebtTotals = historicalBreakdowns.map { it.debtSpendToman }.filter { it > 0L }
        if (historicalDebtTotals.isNotEmpty() && currentBreakdown.debtSpendToman > 0L) {
            val debtMean = historicalDebtTotals.average().roundToLong()
            val debtDevPct = (((currentBreakdown.debtSpendToman - debtMean).toDouble() / debtMean.toDouble()) * 100.0).roundToInt()
            if (debtDevPct >= (thresholdPct + 10)) {
                val excess = (currentBreakdown.debtSpendToman - debtMean).coerceAtLeast(0L)
                findings.add(
                    SpendingDeviationFinding(
                        id = "debt_outflow_surge",
                        domain = SpendingDeviationDomain.DEBT_OUTFLOW_SURGE,
                        severity = if (debtDevPct >= 50) SpendingDeviationSeverity.CRITICAL else SpendingDeviationSeverity.WARNING,
                        titleFa = "افزایش فشار اقساط این ماه (+${toFa(debtDevPct)}٪)",
                        categoryOrMetricFa = "اقساط و بدهی ماهانه",
                        historicalBaselineToman = debtMean,
                        currentMeasuredToman = currentBreakdown.debtSpendToman,
                        excessToman = excess,
                        deviationPercent = debtDevPct,
                        zScore = null,
                        detailFa = "پرداخت اقساط $shamsiMonthName (${fmtAmt(currentBreakdown.debtSpendToman, currencyUnit, privacyMasked)}) نسبت به میانگین ماه‌های گذشته (${fmtAmt(debtMean, currencyUnit, privacyMasked)}) افزایش یافته است.",
                        actionableTipFa = "پیش از افزودن تعهد جدید، از شبیه‌ساز تجمیع بدهی یا اولویت‌بندی گلوله برفی برای سبک‌کردن فشار ماهانه استفاده کنید."
                    )
                )
            }
        }

        // ---------------------------------------------------------------------
        // CHECK 4: UNUSUALLY LARGE SINGLE EXPENSE OUTLIER
        // ---------------------------------------------------------------------
        val historicalEventAmounts = historicalMonths
            .flatMap { expenseEventsByYm[it].orEmpty() }
            .map { it.amountToman }
            .filter { it > 0L }
        val currentLargestEvent = expenseEventsByYm[currentYm].orEmpty().maxByOrNull { it.amountToman }
        if (historicalEventAmounts.size >= 2 && currentLargestEvent != null) {
            val avgEvent = historicalEventAmounts.average().roundToLong().coerceAtLeast(1L)
            if (currentLargestEvent.amountToman >= avgEvent * 2L) {
                val devPct = (((currentLargestEvent.amountToman - avgEvent).toDouble() / avgEvent.toDouble()) * 100.0).roundToInt()
                findings.add(
                    SpendingDeviationFinding(
                        id = "large_expense_outlier_${currentLargestEvent.id}",
                        domain = SpendingDeviationDomain.LARGE_SINGLE_EXPENSE,
                        severity = SpendingDeviationSeverity.WARNING,
                        titleFa = "ثبت هزینه تک‌موردی بزرگ: «${currentLargestEvent.title}»",
                        categoryOrMetricFa = currentLargestEvent.title,
                        historicalBaselineToman = avgEvent,
                        currentMeasuredToman = currentLargestEvent.amountToman,
                        excessToman = (currentLargestEvent.amountToman - avgEvent).coerceAtLeast(0L),
                        deviationPercent = devPct,
                        zScore = null,
                        detailFa = "مبلغ ${fmtAmt(currentLargestEvent.amountToman, currencyUnit, privacyMasked)} بیش از ۲ برابر میانگین هزینه‌های تک‌موردی گذشته (${fmtAmt(avgEvent, currencyUnit, privacyMasked)}) است.",
                        actionableTipFa = "این تراکنش را با برچسب «اضطراری» یا «غیرمعمول» دسته‌بندی کنید تا بودجه جاری شما دقیق بماند."
                    )
                )
            }
        }

        // ---------------------------------------------------------------------
        // CHECK 5: SAVINGS RATE DRIFT VS. HISTORICAL NORM
        // ---------------------------------------------------------------------
        if (monthlyIncomeToman > 0L && historicalBreakdowns.isNotEmpty() && currentBreakdown.hasActivity) {
            val histAvgSavingRate = historicalBreakdowns.map { b ->
                (((monthlyIncomeToman - b.totalSpendToman).toDouble() / monthlyIncomeToman.toDouble()) * 100.0)
                    .coerceIn(-100.0, 100.0)
            }.average().roundToInt()
            val currentProjectedSavingRate =
                (((monthlyIncomeToman - projectedTotalSpend).toDouble() / monthlyIncomeToman.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(-100, 100)
            val dropPts = histAvgSavingRate - currentProjectedSavingRate
            if (dropPts >= 15 && histAvgSavingRate > 0) {
                findings.add(
                    SpendingDeviationFinding(
                        id = "savings_rate_drop",
                        domain = SpendingDeviationDomain.SAVINGS_RATE_DROP,
                        severity = if (dropPts >= 30 || currentProjectedSavingRate <= 0) {
                            SpendingDeviationSeverity.CRITICAL
                        } else {
                            SpendingDeviationSeverity.WARNING
                        },
                        titleFa = "افت نرخ پس‌انداز به میزان ${toFa(dropPts)} واحد درصد",
                        categoryOrMetricFa = "نرخ پس‌انداز ماهانه",
                        historicalBaselineToman = ((monthlyIncomeToman * histAvgSavingRate.coerceAtLeast(0)) / 100L),
                        currentMeasuredToman = ((monthlyIncomeToman * currentProjectedSavingRate.coerceAtLeast(0)) / 100L),
                        excessToman = ((monthlyIncomeToman * dropPts) / 100L).coerceAtLeast(0L),
                        deviationPercent = dropPts,
                        zScore = null,
                        detailFa = "نرخ پس‌انداز پیش‌بینی‌شده این ماه (${toFa(currentProjectedSavingRate)}٪) نسبت به میانگین تاریخی شما (${toFa(histAvgSavingRate)}٪) کاهش یافته است.",
                        actionableTipFa = "بلافاصله مبلغ ثابتی را به هدف پس‌انداز خود منتقل کنید و مخارج اختیاری هفته پیش‌رو را ۲۰٪ کاهش دهید."
                    )
                )
            }
        }

        // Sort findings: CRITICAL first, then highest deviation percent
        val sortedFindings = findings.sortedWith(
            compareByDescending<SpendingDeviationFinding> { it.severity == SpendingDeviationSeverity.CRITICAL }
                .thenByDescending { it.deviationPercent }
        )

        val criticalCount = sortedFindings.count { it.severity == SpendingDeviationSeverity.CRITICAL }
        val warningCount = sortedFindings.count { it.severity == SpendingDeviationSeverity.WARNING }

        val healthScore: Int
        val status: FinancialHealthCheckStatus
        if (historicalCount == 0 && !currentBreakdown.hasActivity) {
            healthScore = 100
            status = FinancialHealthCheckStatus.INSUFFICIENT_HISTORY
        } else {
            val penalty = (criticalCount * 28) + (warningCount * 14) +
                (if (overallDeviationPct > 0) (overallDeviationPct / 3).coerceAtMost(25) else 0)
            healthScore = (100 - penalty).coerceIn(10, 100)
            status = when {
                criticalCount > 0 -> FinancialHealthCheckStatus.CRITICAL_ANOMALY
                warningCount > 0 && (overallDeviationPct >= thresholdPct || sortedFindings.any { it.domain == SpendingDeviationDomain.CATEGORY_SPIKE }) ->
                    FinancialHealthCheckStatus.SIGNIFICANT_DEVIATION
                warningCount > 0 || overallDeviationPct >= (thresholdPct / 2).coerceAtLeast(10) ->
                    FinancialHealthCheckStatus.MILD_DEVIATION
                else -> FinancialHealthCheckStatus.HEALTHY_ON_NORM
            }
        }

        val tips = if (sortedFindings.isNotEmpty()) {
            sortedFindings.map { it.actionableTipFa }.distinct().take(4)
        } else if (status == FinancialHealthCheckStatus.INSUFFICIENT_HISTORY) {
            listOf(
                "با ثبت مخارج دسته‌بندی‌شده در ۲ ماه متوالی، الگوی تاریخی اختصاصی شما برای کشف خودکار انحراف‌ها تکمیل می‌شود."
            )
        } else {
            listOf(
                "الگوی مخارج شما در $shamsiMonthName کاملاً هماهنگ با سابقه تاریخی است — مازاد نقدینگی این ماه را به صندوق اضطراری منتقل کنید."
            )
        }

        val shouldNotify = status.shouldNotifyUser && sortedFindings.isNotEmpty()
        val alertSignature = sortedFindings.take(3).joinToString(";") { "${it.id}:${it.severity.name}" }

        val notifTitle: String
        val notifShort: String
        val expandedLines = mutableListOf<String>()

        if (shouldNotify) {
            val top = sortedFindings.first()
            notifTitle = if (status.isCritical) {
                "چکاپ سلامت مالی: ${top.titleFa}"
            } else {
                "هشدار انحراف مخارج $shamsiMonthName (${toFa(sortedFindings.size)} مورد)"
            }
            notifShort = top.actionableTipFa
            sortedFindings.take(3).forEach { f ->
                expandedLines.add("• ${f.titleFa}: ${f.actionableTipFa}")
            }
            expandedLines.add("امتیاز سلامت رفتار مالی این ماه: ${toFa(healthScore)} از ۱۰۰")
        } else {
            notifTitle = "چکاپ سلامت مالی $shamsiMonthName: وضعیت پایدار (${toFa(healthScore)}/۱۰۰)"
            notifShort = tips.first()
            expandedLines.add("• میانگین تاریخی مخارج: ${fmtAmt(historicalMean, currencyUnit, privacyMasked)}")
            expandedLines.add("• برآورد مخارج این ماه: ${fmtAmt(projectedTotalSpend, currencyUnit, privacyMasked)}")
            expandedLines.add("• توصیه: ${tips.first()}")
        }

        return FinancialHealthCheckReport(
            todayJalali = todayJalali,
            currentYearMonthJalali = currentYm,
            shamsiMonthNameFa = shamsiMonthName,
            daysElapsedInMonth = daysElapsed,
            daysRemainingInMonth = daysRemaining,
            monthLengthDays = monthLengthDays,
            sensitivity = sensitivity,
            historicalMonthsAnalyzedCount = historicalCount,
            historicalMonthlyMeanToman = historicalMean,
            historicalMonthlyStdDevToman = historicalStdDev,
            currentMonthActualSpendToman = currentBreakdown.totalSpendToman,
            currentMonthProjectedSpendToman = projectedTotalSpend,
            overallDeviationPercent = overallDeviationPct,
            overallZScore = overallZScore,
            healthScore = healthScore,
            status = status,
            findings = sortedFindings,
            actionableTipsFa = tips,
            shouldNotify = shouldNotify,
            hasCriticalAnomaly = status.isCritical,
            alertSignature = alertSignature,
            notificationTitleFa = notifTitle,
            notificationShortTextFa = notifShort,
            notificationExpandedLinesFa = expandedLines
        )
    }

    private data class MonthSpendBreakdown(
        val yearMonth: String,
        val budgetSpendToman: Long,
        val debtSpendToman: Long,
        val eventSpendToman: Long,
        val recurringSpendToman: Long,
        val totalSpendToman: Long,
        val hasActivity: Boolean
    )

    private fun buildPriorMonthKeys(year: Int, month: Int, count: Int): List<String> {
        val result = mutableListOf<String>()
        var y = year
        var m = month
        repeat(count) {
            m -= 1
            if (m < 1) {
                m = 12
                y -= 1
            }
            result.add(JalaliCalendarEngine.formatMonthPrefix(y, m))
        }
        return result
    }

    private fun normalizeMonthPrefix(raw: String): String {
        val en = PersianCurrencyEngine.toEnglishDigits(raw.trim()).replace("-", "/")
        val parts = en.split("/")
        if (parts.size < 2) return en
        val y = parts[0].toIntOrNull() ?: return en
        val m = parts[1].toIntOrNull()?.coerceIn(1, 12) ?: return en
        return JalaliCalendarEngine.formatMonthPrefix(y, m)
    }

    private fun extractMonthPrefix(dateJalali: String): String? {
        val en = PersianCurrencyEngine.toEnglishDigits(dateJalali.trim()).replace("-", "/")
        val parts = en.split("/")
        if (parts.size < 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (y !in 1390..1460 || m !in 1..12) return null
        return JalaliCalendarEngine.formatMonthPrefix(y, m)
    }

    private fun normalizeCategoryKey(name: String, iconKey: String): String {
        val cleaned = name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { iconKey.trim().lowercase(Locale.ROOT) }
    }

    private fun toFa(value: Int): String = PersianCurrencyEngine.toPersianDigits(abs(value).toString())

    private fun fmtAmt(amountToman: Long, unit: CurrencyUnit, privacyMasked: Boolean): String {
        return PersianCurrencyEngine.formatCompactAmount(
            amountToman = amountToman,
            unit = unit,
            privacyMasked = privacyMasked
        )
    }
}
