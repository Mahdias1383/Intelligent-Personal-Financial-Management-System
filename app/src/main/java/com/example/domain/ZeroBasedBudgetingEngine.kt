package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import kotlin.math.roundToInt

/**
 * The three core pillars of the Automated Zero-Based Budgeting Calculator.
 */
enum class ZeroBasedBucketType(
    val id: String,
    val labelFa: String,
    val subtitleFa: String,
    val colorHex: Long
) {
    NEEDS(
        id = "needs",
        labelFa = "نیازهای ضروری",
        subtitleFa = "مسکن، خوراک، قبوض، حمل‌ونقل و درمان",
        colorHex = 0xFF35B8AB
    ),
    WANTS(
        id = "wants",
        labelFa = "خواسته‌ها و رفاه",
        subtitleFa = "تفریح، رستوران، خرید شخصی و انعطاف ماهانه",
        colorHex = 0xFFA794E8
    ),
    DEBT_REPAYMENT(
        id = "debt_repayment",
        labelFa = "بازپرداخت بدهی و اقساط",
        subtitleFa = "اقساط الزامی ماه جاری، تسویه معوقه و پرداخت اضافه",
        colorHex = 0xFFE89A4B
    )
}

/**
 * Automated strategy presets for distributing 100% of monthly income into Needs, Wants, and Debt Repayment.
 */
enum class ZeroBasedBudgetPreset(
    val id: String,
    val labelFa: String,
    val badgeFa: String,
    val defaultNeedsPct: Int,
    val defaultWantsPct: Int,
    val defaultDebtPct: Int
) {
    AUTO_SMART(
        id = "auto_smart",
        labelFa = "هوشمند خودکار",
        badgeFa = "تنظیم‌شده با اقساط واقعی شما",
        defaultNeedsPct = 50,
        defaultWantsPct = 20,
        defaultDebtPct = 30
    ),
    CLASSIC_50_30_20(
        id = "classic_50_30_20",
        labelFa = "کلاسیک ۵۰/۳۰/۲۰",
        badgeFa = "متعادل استاندارد",
        defaultNeedsPct = 50,
        defaultWantsPct = 30,
        defaultDebtPct = 20
    ),
    DEBT_CRUSHER_50_15_35(
        id = "debt_crusher",
        labelFa = "تسویه سریع ۵۰/۱۵/۳۵",
        badgeFa = "اولویت خروج سریع از بدهی",
        defaultNeedsPct = 50,
        defaultWantsPct = 15,
        defaultDebtPct = 35
    ),
    ESSENTIAL_60_10_30(
        id = "essential_60_10_30",
        labelFa = "اقتصادی ۶۰/۱۰/۳۰",
        badgeFa = "کنترل مخارج در ماه‌های پرفشار",
        defaultNeedsPct = 60,
        defaultWantsPct = 10,
        defaultDebtPct = 30
    )
}

/**
 * Concrete sub-category allocation line item nested inside Needs, Wants, or Debt Repayment.
 */
data class ZeroBasedLineItem(
    val id: String,
    val bucket: ZeroBasedBucketType,
    val titleFa: String,
    val allocatedToman: Long,
    val shareOfIncomePercent: Double,
    val shareOfBucketPercent: Int,
    val iconKey: BudgetCategoryIconKey,
    val noteFa: String,
    val isMandatoryAnchor: Boolean = false
)

/**
 * Aggregated allocation bucket with exact Toman total, percentage, and nested line items.
 */
data class ZeroBasedBucketAllocation(
    val type: ZeroBasedBucketType,
    val targetPercent: Int,
    val allocatedToman: Long,
    val mandatoryFloorToman: Long,
    val flexibleSurplusToman: Long,
    val shortfallToman: Long,
    val lineItems: List<ZeroBasedLineItem>
)

/**
 * Complete zero-based monthly budget plan guaranteeing:
 * `monthlyIncomeToman == needsBucket.allocatedToman + wantsBucket.allocatedToman + debtBucket.allocatedToman`
 * (`unassignedToman == 0L`).
 */
data class ZeroBasedBudgetPlan(
    val yearMonthJalali: String,
    val monthLabelFa: String,
    val preset: ZeroBasedBudgetPreset,
    val monthlyIncomeToman: Long,
    val needsBucket: ZeroBasedBucketAllocation,
    val wantsBucket: ZeroBasedBucketAllocation,
    val debtBucket: ZeroBasedBucketAllocation,
    val totalAllocatedToman: Long,
    val unassignedToman: Long,
    val mandatoryMonthlyDebtDueToman: Long,
    val overdueDebtTotalToman: Long,
    val recurringBillsMonthlyToman: Long,
    val extraDebtPayoffSurplusToman: Long,
    val mandatoryDebtCoveragePercent: Int,
    val isFullyBalancedZeroBased: Boolean,
    val statusHeadlineFa: String
) {
    val buckets: List<ZeroBasedBucketAllocation>
        get() = listOf(needsBucket, wantsBucket, debtBucket)
}

/**
 * Pure JVM engine for Automated Zero-Based Budgeting.
 *
 * Assigns every single Toman of monthly income a clear job across Needs, Wants, and Debt Repayment
 * (`Income - Allocated == 0`), grounded in the user's real Room installments and recurring bills.
 */
object ZeroBasedBudgetingEngine {

    private const val MIN_NEEDS_PCT = 25
    private const val MIN_WANTS_PCT = 0
    private const val MIN_DEBT_PCT = 5

    /**
     * Computes optimal (Needs%, Wants%, Debt%) percentages for [preset] given actual monthly debt
     * obligations and recurring bills. For [ZeroBasedBudgetPreset.AUTO_SMART], automatically adapts
     * the Debt Repayment bucket to cover mandatory installments + an accelerated payoff cushion.
     */
    fun resolvePresetPercentages(
        preset: ZeroBasedBudgetPreset,
        monthlyIncomeToman: Long,
        mandatoryMonthlyDebtDueToman: Long,
        recurringBillsMonthlyToman: Long
    ): Triple<Int, Int, Int> {
        if (preset != ZeroBasedBudgetPreset.AUTO_SMART) {
            return Triple(preset.defaultNeedsPct, preset.defaultWantsPct, preset.defaultDebtPct)
        }
        if (monthlyIncomeToman <= 0L) {
            return Triple(50, 20, 30)
        }

        val mandatoryDebtPct = ((mandatoryMonthlyDebtDueToman.toDouble() / monthlyIncomeToman.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 75)
        val recurringPct = ((recurringBillsMonthlyToman.toDouble() / monthlyIncomeToman.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 65)

        // Add a 5% extra-payoff buffer on top of mandatory debt when affordable (minimum 20%)
        val smartDebtPct = maxOf(20, (mandatoryDebtPct + 5).coerceAtMost(65))
        val minNeedsFloor = maxOf(35, (recurringPct + 15).coerceAtMost(60))
        val availableAfterDebt = (100 - smartDebtPct).coerceAtLeast(MIN_NEEDS_PCT)
        val smartNeedsPct = minOf(minNeedsFloor, availableAfterDebt).coerceIn(MIN_NEEDS_PCT, 75)
        val smartWantsPct = (100 - smartDebtPct - smartNeedsPct).coerceAtLeast(0)
        val adjustedDebtPct = (100 - smartNeedsPct - smartWantsPct).coerceAtLeast(MIN_DEBT_PCT)

        return Triple(smartNeedsPct, smartWantsPct, adjustedDebtPct)
    }

    /**
     * Rebalances all three bucket percentages when the user changes one bucket slider so that
     * `needsPct + wantsPct + debtPct == 100` always holds.
     */
    fun rebalancePercentages(
        editedBucket: ZeroBasedBucketType,
        newPercent: Int,
        currentNeedsPct: Int,
        currentWantsPct: Int,
        currentDebtPct: Int
    ): Triple<Int, Int, Int> {
        return when (editedBucket) {
            ZeroBasedBucketType.NEEDS -> {
                val n = newPercent.coerceIn(MIN_NEEDS_PCT, 100 - MIN_DEBT_PCT)
                val remaining = 100 - n
                val otherSum = (currentWantsPct + currentDebtPct).coerceAtLeast(1)
                val d = ((remaining.toDouble() * currentDebtPct / otherSum).roundToInt())
                    .coerceIn(MIN_DEBT_PCT, remaining)
                val w = (remaining - d).coerceAtLeast(MIN_WANTS_PCT)
                Triple(n, w, 100 - n - w)
            }

            ZeroBasedBucketType.WANTS -> {
                val maxWants = 100 - MIN_NEEDS_PCT - MIN_DEBT_PCT
                val w = newPercent.coerceIn(MIN_WANTS_PCT, maxWants)
                val remaining = 100 - w
                val otherSum = (currentNeedsPct + currentDebtPct).coerceAtLeast(1)
                val n = ((remaining.toDouble() * currentNeedsPct / otherSum).roundToInt())
                    .coerceIn(MIN_NEEDS_PCT, remaining - MIN_DEBT_PCT)
                val d = (remaining - n).coerceAtLeast(MIN_DEBT_PCT)
                Triple(n, w, d)
            }

            ZeroBasedBucketType.DEBT_REPAYMENT -> {
                val d = newPercent.coerceIn(MIN_DEBT_PCT, 100 - MIN_NEEDS_PCT)
                val remaining = 100 - d
                val otherSum = (currentNeedsPct + currentWantsPct).coerceAtLeast(1)
                val n = ((remaining.toDouble() * currentNeedsPct / otherSum).roundToInt())
                    .coerceIn(MIN_NEEDS_PCT, remaining)
                val w = (remaining - n).coerceAtLeast(MIN_WANTS_PCT)
                Triple(n, w, 100 - n - w)
            }
        }
    }

    /**
     * Builds the complete Automated Zero-Based Budget Plan grounded in the user's real obligations,
     * installments, and recurring bills.
     */
    fun calculatePlan(
        monthlyIncomeToman: Long,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        recurringBills: List<RecurringBillEntity>,
        preset: ZeroBasedBudgetPreset = ZeroBasedBudgetPreset.AUTO_SMART,
        customPercentages: Triple<Int, Int, Int>? = null,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): ZeroBasedBudgetPlan {
        val safeIncome = monthlyIncomeToman.coerceAtLeast(0L)
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)
        val parsedToday = JalaliCalendarEngine.parseJalali(normalizedToday)
        val yearMonthJalali = normalizedToday.take(7)
        val monthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsedToday.year, parsedToday.month)

        // Exclude receivables so only real debts count toward mandatory debt service
        val debtObIds = obligations.filter { !it.categoryEnum.isReceivable }.map { it.id }.toHashSet()
        val debtInstallments = installments.filter { it.obligationId in debtObIds }

        val currentMonthDebtDue = debtInstallments
            .filter { it.dueDateJalali.startsWith(yearMonthJalali) }
            .sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }

        val unpaidMonthlyAvgFallback = debtInstallments
            .filter { it.status != InstallmentStatus.PAID.name && it.remainingToman > 0L }
            .groupBy { it.dueDateJalali.take(7) }
            .values
            .takeIf { it.isNotEmpty() }
            ?.map { list -> list.sumOf { it.remainingToman } }
            ?.average()
            ?.roundToInt()
            ?.toLong()
            ?: 0L

        val mandatoryMonthlyDebt = if (currentMonthDebtDue > 0L) currentMonthDebtDue else unpaidMonthlyAvgFallback

        val overdueTotal = debtInstallments
            .filter {
                it.status != InstallmentStatus.PAID.name &&
                    it.remainingToman > 0L &&
                    JalaliCalendarEngine.diffJalaliDays(normalizedToday, it.dueDateJalali) < 0
            }
            .sumOf { it.remainingToman.coerceAtLeast(0L) }

        val recurringBillsMonthly = recurringBills
            .filter { it.isActive }
            .sumOf { it.monthlyEquivalentToman.coerceAtLeast(0L) }

        val (rawNeedsPct, rawWantsPct, rawDebtPct) = customPercentages ?: resolvePresetPercentages(
            preset = preset,
            monthlyIncomeToman = safeIncome,
            mandatoryMonthlyDebtDueToman = mandatoryMonthlyDebt,
            recurringBillsMonthlyToman = recurringBillsMonthly
        )

        // Normalize percentages strictly to sum = 100%
        val pctSum = (rawNeedsPct + rawWantsPct + rawDebtPct).coerceAtLeast(1)
        val needsPct = ((rawNeedsPct * 100.0) / pctSum).roundToInt().coerceIn(0, 100)
        val wantsPct = ((rawWantsPct * 100.0) / pctSum).roundToInt().coerceIn(0, 100 - needsPct)
        val debtPct = (100 - needsPct - wantsPct).coerceAtLeast(0)

        // Exact Toman distribution with zero-based remainder absorption (guaranteed unassigned == 0L)
        val needsToman = (safeIncome * needsPct) / 100L
        val wantsToman = (safeIncome * wantsPct) / 100L
        val debtToman = (safeIncome - needsToman - wantsToman).coerceAtLeast(0L)
        val totalAllocated = needsToman + wantsToman + debtToman
        val unassigned = safeIncome - totalAllocated

        // Build Needs Sub-Items (anchored to real recurring bills)
        val needsLineItems = buildNeedsLineItems(
            needsToman = needsToman,
            recurringBillsMonthly = recurringBillsMonthly,
            safeIncome = safeIncome
        )
        val needsShortfall = (recurringBillsMonthly - needsToman).coerceAtLeast(0L)
        val needsBucket = ZeroBasedBucketAllocation(
            type = ZeroBasedBucketType.NEEDS,
            targetPercent = needsPct,
            allocatedToman = needsToman,
            mandatoryFloorToman = recurringBillsMonthly,
            flexibleSurplusToman = (needsToman - recurringBillsMonthly).coerceAtLeast(0L),
            shortfallToman = needsShortfall,
            lineItems = needsLineItems
        )

        // Build Wants Sub-Items
        val wantsLineItems = buildWantsLineItems(
            wantsToman = wantsToman,
            safeIncome = safeIncome
        )
        val wantsBucket = ZeroBasedBucketAllocation(
            type = ZeroBasedBucketType.WANTS,
            targetPercent = wantsPct,
            allocatedToman = wantsToman,
            mandatoryFloorToman = 0L,
            flexibleSurplusToman = wantsToman,
            shortfallToman = 0L,
            lineItems = wantsLineItems
        )

        // Build Debt Repayment Sub-Items (anchored to real monthly installments + overdue arrears)
        val debtLineItems = buildDebtLineItems(
            debtToman = debtToman,
            mandatoryMonthlyDebt = mandatoryMonthlyDebt,
            overdueTotal = overdueTotal,
            safeIncome = safeIncome
        )
        val debtShortfall = (mandatoryMonthlyDebt - debtToman).coerceAtLeast(0L)
        val extraDebtSurplus = (debtToman - mandatoryMonthlyDebt).coerceAtLeast(0L)
        val debtBucket = ZeroBasedBucketAllocation(
            type = ZeroBasedBucketType.DEBT_REPAYMENT,
            targetPercent = debtPct,
            allocatedToman = debtToman,
            mandatoryFloorToman = mandatoryMonthlyDebt,
            flexibleSurplusToman = extraDebtSurplus,
            shortfallToman = debtShortfall,
            lineItems = debtLineItems
        )

        val mandatoryCoveragePct = if (mandatoryMonthlyDebt <= 0L) {
            100
        } else {
            ((debtToman.toDouble() / mandatoryMonthlyDebt.toDouble()) * 100.0).roundToInt().coerceIn(0, 200)
        }

        val headline = when {
            safeIncome <= 0L -> "برای محاسبه بودجه صفرمبنا، درآمد ماهانه خود را وارد کنید."
            debtShortfall > 0L -> "سهم فعلی بدهی (${debtPct}٪) کمتر از اقساط الزامی این ماه است؛ توصیه می‌شود سهم خواسته‌ها را کاهش دهید."
            extraDebtSurplus > 0L && mandatoryMonthlyDebt > 0L -> "عالی! تمام اقساط الزامی پوشش داده شد و مازاد بودجه بدهی آماده تسویه زودهنگام است."
            else -> "تمامی ۱۰۰٪ درآمد ماهانه شما در ۳ سبد هدفمند توزیع شد (مانده تخصیص‌نیافته: ۰)."
        }

        return ZeroBasedBudgetPlan(
            yearMonthJalali = yearMonthJalali,
            monthLabelFa = monthLabelFa,
            preset = preset,
            monthlyIncomeToman = safeIncome,
            needsBucket = needsBucket,
            wantsBucket = wantsBucket,
            debtBucket = debtBucket,
            totalAllocatedToman = totalAllocated,
            unassignedToman = unassigned,
            mandatoryMonthlyDebtDueToman = mandatoryMonthlyDebt,
            overdueDebtTotalToman = overdueTotal,
            recurringBillsMonthlyToman = recurringBillsMonthly,
            extraDebtPayoffSurplusToman = extraDebtSurplus,
            mandatoryDebtCoveragePercent = mandatoryCoveragePct,
            isFullyBalancedZeroBased = safeIncome > 0L && unassigned == 0L,
            statusHeadlineFa = headline
        )
    }

    /**
     * Converts Needs & Wants line items from [plan] into Room [BudgetCategoryEntity] records for
     * [plan.yearMonthJalali], preserving any `actualSpentToman` already logged on existing categories.
     */
    fun buildRoomBudgetCategoryEntities(
        plan: ZeroBasedBudgetPlan,
        existingMonthCategories: List<BudgetCategoryEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): List<BudgetCategoryEntity> {
        val existingByNormalizedName = existingMonthCategories
            .filter { it.yearMonthJalali == plan.yearMonthJalali }
            .associateBy { it.name.trim().lowercase() }

        val targetItems = (plan.needsBucket.lineItems + plan.wantsBucket.lineItems)
            .filter { it.allocatedToman > 0L }

        return targetItems.map { item ->
            val existing = existingByNormalizedName[item.titleFa.trim().lowercase()]
            BudgetCategoryEntity(
                id = existing?.id ?: 0L,
                name = item.titleFa,
                iconKey = item.iconKey.name,
                colorHex = item.iconKey.colorHex,
                yearMonthJalali = plan.yearMonthJalali,
                monthlyLimitToman = item.allocatedToman,
                actualSpentToman = existing?.actualSpentToman ?: 0L,
                notes = "تنظیم خودکار بودجه صفرمبنا (${item.bucket.labelFa})",
                createdAtJalali = existing?.createdAtJalali?.ifBlank { todayJalali } ?: todayJalali
            )
        }
    }

    private fun buildNeedsLineItems(
        needsToman: Long,
        recurringBillsMonthly: Long,
        safeIncome: Long
    ): List<ZeroBasedLineItem> {
        if (needsToman <= 0L) return emptyList()
        val housingAndBills = if (recurringBillsMonthly > 0L) {
            recurringBillsMonthly.coerceAtMost((needsToman * 65L) / 100L)
        } else {
            (needsToman * 42L) / 100L
        }
        val remaining = (needsToman - housingAndBills).coerceAtLeast(0L)
        val food = (remaining * 52L) / 100L
        val transport = (remaining * 28L) / 100L
        val healthAndUtilities = (remaining - food - transport).coerceAtLeast(0L)

        return listOf(
            makeLineItem(
                id = "needs_housing",
                bucket = ZeroBasedBucketType.NEEDS,
                titleFa = "مسکن، اجاره و قبوض ثابت",
                amount = housingAndBills,
                bucketTotal = needsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.HOUSING,
                noteFa = if (recurringBillsMonthly > 0L) "منطبق با قبوض و هزینه‌های دوره‌ای فعال" else "اجاره، شارژ ساختمان و قبوض ماهانه",
                isMandatory = true
            ),
            makeLineItem(
                id = "needs_food",
                bucket = ZeroBasedBucketType.NEEDS,
                titleFa = "خوراک و مایحتاج روزمره",
                amount = food,
                bucketTotal = needsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.FOOD,
                noteFa = "سوپرمارکت و مواد غذایی اساسی"
            ),
            makeLineItem(
                id = "needs_transport",
                bucket = ZeroBasedBucketType.NEEDS,
                titleFa = "حمل‌ونقل و رفت‌وآمد",
                amount = transport,
                bucketTotal = needsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.TRANSPORT,
                noteFa = "سوخت، تاکسی، مترو و نگهداری خودرو"
            ),
            makeLineItem(
                id = "needs_health",
                bucket = ZeroBasedBucketType.NEEDS,
                titleFa = "سلامت، درمان و اینترنت",
                amount = healthAndUtilities,
                bucketTotal = needsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.HEALTH,
                noteFa = "بیمه، دارو، اینترنت و نیازهای ضروری"
            )
        ).filter { it.allocatedToman > 0L }
    }

    private fun buildWantsLineItems(
        wantsToman: Long,
        safeIncome: Long
    ): List<ZeroBasedLineItem> {
        if (wantsToman <= 0L) return emptyList()
        val entertainment = (wantsToman * 40L) / 100L
        val shopping = (wantsToman * 35L) / 100L
        val personalBuffer = (wantsToman - entertainment - shopping).coerceAtLeast(0L)

        return listOf(
            makeLineItem(
                id = "wants_entertainment",
                bucket = ZeroBasedBucketType.WANTS,
                titleFa = "تفریح، کافه و رستوران",
                amount = entertainment,
                bucketTotal = wantsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.ENTERTAINMENT,
                noteFa = "گردش، رستوران و سرگرمی ماهانه"
            ),
            makeLineItem(
                id = "wants_shopping",
                bucket = ZeroBasedBucketType.WANTS,
                titleFa = "پوشاک و خریدهای شخصی",
                amount = shopping,
                bucketTotal = wantsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.SHOPPING,
                noteFa = "خریدهای غیراضطراری و ارتقای سبک زندگی"
            ),
            makeLineItem(
                id = "wants_flexible",
                bucket = ZeroBasedBucketType.WANTS,
                titleFa = "بودجه انعطاف‌پذیر و آموزش",
                amount = personalBuffer,
                bucketTotal = wantsToman,
                income = safeIncome,
                iconKey = BudgetCategoryIconKey.EDUCATION,
                noteFa = "کتاب، دوره، هدیه و هزینه‌های پیش‌بینی‌نشده"
            )
        ).filter { it.allocatedToman > 0L }
    }

    private fun buildDebtLineItems(
        debtToman: Long,
        mandatoryMonthlyDebt: Long,
        overdueTotal: Long,
        safeIncome: Long
    ): List<ZeroBasedLineItem> {
        if (debtToman <= 0L) return emptyList()
        val mandatoryCovered = mandatoryMonthlyDebt.coerceAtMost(debtToman)
        var leftover = (debtToman - mandatoryCovered).coerceAtLeast(0L)
        val overdueCatchup = if (overdueTotal > 0L && leftover > 0L) {
            minOf(overdueTotal, (leftover * 65L) / 100L)
        } else {
            0L
        }
        leftover = (leftover - overdueCatchup).coerceAtLeast(0L)

        val extraPayoff = if (mandatoryMonthlyDebt > 0L) {
            (leftover * 70L) / 100L
        } else {
            0L
        }
        val emergencyReserve = (leftover - extraPayoff).coerceAtLeast(0L)

        return buildList {
            if (mandatoryCovered > 0L) {
                add(
                    makeLineItem(
                        id = "debt_mandatory",
                        bucket = ZeroBasedBucketType.DEBT_REPAYMENT,
                        titleFa = "اقساط الزامی ماه جاری",
                        amount = mandatoryCovered,
                        bucketTotal = debtToman,
                        income = safeIncome,
                        iconKey = BudgetCategoryIconKey.UTILITIES,
                        noteFa = "پوشش سررسیدهای وام و خرید اقساطی این ماه",
                        isMandatory = true
                    )
                )
            }
            if (overdueCatchup > 0L) {
                add(
                    makeLineItem(
                        id = "debt_overdue",
                        bucket = ZeroBasedBucketType.DEBT_REPAYMENT,
                        titleFa = "جبران اقساط معوقه",
                        amount = overdueCatchup,
                        bucketTotal = debtToman,
                        income = safeIncome,
                        iconKey = BudgetCategoryIconKey.OTHER,
                        noteFa = "حذف جریمه تأخیر و پاکسازی معوقات",
                        isMandatory = true
                    )
                )
            }
            if (extraPayoff > 0L) {
                add(
                    makeLineItem(
                        id = "debt_extra_payoff",
                        bucket = ZeroBasedBucketType.DEBT_REPAYMENT,
                        titleFa = "پرداخت اضافه (تسویه زودهنگام)",
                        amount = extraPayoff,
                        bucketTotal = debtToman,
                        income = safeIncome,
                        iconKey = BudgetCategoryIconKey.OTHER,
                        noteFa = "کاهش سریع‌تر اصل بدهی و صرفه‌جویی در سود"
                    )
                )
            }
            if (emergencyReserve > 0L) {
                add(
                    makeLineItem(
                        id = "debt_reserve",
                        bucket = ZeroBasedBucketType.DEBT_REPAYMENT,
                        titleFa = "ذخیره صندوق اضطراری و پس‌انداز",
                        amount = emergencyReserve,
                        bucketTotal = debtToman,
                        income = safeIncome,
                        iconKey = BudgetCategoryIconKey.OTHER,
                        noteFa = "سپر نقدینگی برای جلوگیری از بدهی جدید"
                    )
                )
            }
        }
    }

    private fun makeLineItem(
        id: String,
        bucket: ZeroBasedBucketType,
        titleFa: String,
        amount: Long,
        bucketTotal: Long,
        income: Long,
        iconKey: BudgetCategoryIconKey,
        noteFa: String,
        isMandatory: Boolean = false
    ): ZeroBasedLineItem {
        val incomePct = if (income > 0L) {
            (((amount.toDouble() / income.toDouble()) * 1000.0).roundToInt() / 10.0)
        } else {
            0.0
        }
        val bucketPct = if (bucketTotal > 0L) {
            ((amount.toDouble() / bucketTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        return ZeroBasedLineItem(
            id = id,
            bucket = bucket,
            titleFa = titleFa,
            allocatedToman = amount,
            shareOfIncomePercent = incomePct,
            shareOfBucketPercent = bucketPct,
            iconKey = iconKey,
            noteFa = noteFa,
            isMandatoryAnchor = isMandatory
        )
    }
}
