package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Financial metric displayed across the category-wise debt & installment distribution pie chart.
 */
enum class DebtPieMetricMode(
    val id: String,
    val labelFa: String,
    val centerSubtitleFa: String
) {
    REMAINING_DEBT("remaining_debt", "مانده بدهی", "کل بدهی مانده"),
    CURRENT_MONTH_INSTALLMENTS("current_month", "اقساط این ماه", "مجموع اقساط ماه جاری"),
    TOTAL_PAYABLE("total_payable", "کل تعهد", "کل مبلغ قراردادها"),
    PAID_SO_FAR("paid_so_far", "پرداخت‌شده", "کل پرداختی تاکنون")
}

/**
 * Grouping dimension for categorizing debt & installments in the pie chart.
 */
enum class DebtPieGroupingMode(
    val id: String,
    val labelFa: String
) {
    CUSTOM_LOAN_CATEGORY("loan_category", "بر اساس دسته وام و قسط"),
    COUNTERPARTY_TYPE("counterparty_type", "بر اساس نوع مرجع / طرف‌حساب")
}

/**
 * Visual geometry style for the Recharts-inspired interactive pie chart.
 */
enum class DebtPieVisualStyle(
    val id: String,
    val labelFa: String
) {
    DONUT("donut", "حلقه (Donut)"),
    FULL_PIE("pie", "دایره‌ای کامل (Pie)")
}

/**
 * Lightweight obligation detail nested inside a category slice for drill-down inspection.
 */
data class DebtPieObligationPreview(
    val obligationId: Long,
    val title: String,
    val counterpartyName: String,
    val metricAmountToman: Long,
    val remainingToman: Long,
    val unpaidInstallmentsCount: Int,
    val overdueCount: Int
)

/**
 * A single category slice in the dynamic debt & installment distribution pie chart.
 */
data class DebtCategoryPieSlice(
    val key: String,
    val labelFa: String,
    val colorHex: Long,
    val metricAmountToman: Long,
    val sharePercent: Double,
    val startAngleDeg: Float,
    val sweepAngleDeg: Float,
    val midAngleDeg: Float,
    val obligationsCount: Int,
    val totalInstallmentsCount: Int,
    val unpaidInstallmentsCount: Int,
    val overdueInstallmentsCount: Int,
    val overdueAmountToman: Long,
    val totalPayableToman: Long,
    val totalPaidToman: Long,
    val remainingDebtToman: Long,
    val currentMonthDueToman: Long,
    val settlementProgressPercent: Int,
    val topObligations: List<DebtPieObligationPreview>,
    val isVisibleInChart: Boolean = true
)

/**
 * Complete computed report for the dynamic category-wise debt & installment distribution pie chart.
 */
data class DebtCategoryPieChartReport(
    val evaluatedDateJalali: String,
    val currentMonthLabelFa: String,
    val metricMode: DebtPieMetricMode,
    val groupingMode: DebtPieGroupingMode,
    val totalVisibleAmountToman: Long,
    val totalAllCategoriesAmountToman: Long,
    val totalObligationsCount: Int,
    val totalUnpaidInstallmentsCount: Int,
    val totalOverdueInstallmentsCount: Int,
    val activeSlices: List<DebtCategoryPieSlice>,
    val allLegendSlices: List<DebtCategoryPieSlice>,
    val dominantSlice: DebtCategoryPieSlice?,
    val concentrationHeadlineFa: String
)

/**
 * Pure JVM domain & polar geometry engine for the Dynamic Category-Wise Debt & Installment
 * Distribution Pie Chart.
 *
 * Excludes receivables (`ObligationCategory.PERSONAL_RECEIVABLE`) so only genuine liabilities
 * and debt installments are distributed across categories.
 */
object DebtCategoryPieChartEngine {

    private const val START_ANGLE_TOP_DEG = -90f

    private data class BucketAccumulator(
        val key: String,
        val labelFa: String,
        val colorHex: Long,
        var metricAmountToman: Long = 0L,
        var obligationsCount: Int = 0,
        var totalInstallmentsCount: Int = 0,
        var unpaidInstallmentsCount: Int = 0,
        var overdueInstallmentsCount: Int = 0,
        var overdueAmountToman: Long = 0L,
        var totalPayableToman: Long = 0L,
        var totalPaidToman: Long = 0L,
        var remainingDebtToman: Long = 0L,
        var currentMonthDueToman: Long = 0L,
        val obligationPreviews: MutableList<DebtPieObligationPreview> = mutableListOf()
    )

    fun buildReport(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        loanCategories: List<LoanCategoryEntity>,
        metricMode: DebtPieMetricMode = DebtPieMetricMode.REMAINING_DEBT,
        groupingMode: DebtPieGroupingMode = DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY,
        hiddenCategoryKeys: Set<String> = emptySet(),
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): DebtCategoryPieChartReport {
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)
        val parsedToday = JalaliCalendarEngine.parseJalali(normalizedToday)
        val currentYearMonth = normalizedToday.take(7)
        val currentMonthLabelFa = JalaliCalendarEngine.formatJalaliMonthYear(parsedToday.year, parsedToday.month)

        val effectiveCategories = LoanCustomCategoryEngine.resolveEffectiveCategories(loanCategories)
        val counterpartyById = counterparties.associateBy { it.id }
        val installmentsByObligation = installments.groupBy { it.obligationId }

        // Only debt / liability obligations (exclude personal receivables)
        val debtObligations = obligations.filter { !it.categoryEnum.isReceivable }
        val buckets = LinkedHashMap<String, BucketAccumulator>()

        for (ob in debtObligations) {
            val cp = counterpartyById[ob.counterpartyId]
            val obInstallments = installmentsByObligation[ob.id].orEmpty()

            val totalPayable = obInstallments.sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }
                .takeIf { it > 0L } ?: ob.netPayableToman
            val totalPaid = obInstallments.sumOf { it.paidAmountToman.coerceAtLeast(0L) }
            val remaining = obInstallments.sumOf { it.remainingToman.coerceAtLeast(0L) }
            val currentMonthDue = obInstallments
                .filter { it.dueDateJalali.startsWith(currentYearMonth) }
                .sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }

            val unpaidCount = obInstallments.count {
                it.status != InstallmentStatus.PAID.name && it.remainingToman > 0L
            }
            val overdueInsts = obInstallments.filter {
                it.status != InstallmentStatus.PAID.name &&
                    it.remainingToman > 0L &&
                    JalaliCalendarEngine.diffJalaliDays(normalizedToday, it.dueDateJalali) < 0
            }
            val overdueCount = overdueInsts.size
            val overdueAmount = overdueInsts.sumOf { it.remainingToman.coerceAtLeast(0L) }

            val metricAmount = when (metricMode) {
                DebtPieMetricMode.REMAINING_DEBT -> remaining
                DebtPieMetricMode.CURRENT_MONTH_INSTALLMENTS -> currentMonthDue
                DebtPieMetricMode.TOTAL_PAYABLE -> totalPayable
                DebtPieMetricMode.PAID_SO_FAR -> totalPaid
            }

            val (bucketKey, bucketLabel, bucketColor) = when (groupingMode) {
                DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY -> {
                    val cat = LoanCustomCategoryEngine.resolveCategoryForObligation(ob, effectiveCategories)
                    Triple("loan_cat_${cat.id}", cat.name, cat.colorHex)
                }

                DebtPieGroupingMode.COUNTERPARTY_TYPE -> {
                    val entityCat = cp?.categoryEnum ?: fallbackEntityCategory(ob)
                    Triple(
                        "cp_cat_${entityCat.name}",
                        entityCat.labelFa,
                        entityCategoryAccentHex(entityCat)
                    )
                }
            }

            val acc = buckets.getOrPut(bucketKey) {
                BucketAccumulator(
                    key = bucketKey,
                    labelFa = bucketLabel,
                    colorHex = bucketColor
                )
            }
            acc.metricAmountToman += metricAmount
            acc.obligationsCount += 1
            acc.totalInstallmentsCount += obInstallments.size
            acc.unpaidInstallmentsCount += unpaidCount
            acc.overdueInstallmentsCount += overdueCount
            acc.overdueAmountToman += overdueAmount
            acc.totalPayableToman += totalPayable
            acc.totalPaidToman += totalPaid
            acc.remainingDebtToman += remaining
            acc.currentMonthDueToman += currentMonthDue
            acc.obligationPreviews.add(
                DebtPieObligationPreview(
                    obligationId = ob.id,
                    title = ob.title,
                    counterpartyName = cp?.name ?: ob.categoryEnum.labelFa,
                    metricAmountToman = metricAmount,
                    remainingToman = remaining,
                    unpaidInstallmentsCount = unpaidCount,
                    overdueCount = overdueCount
                )
            )
        }

        val nonZeroBuckets = buckets.values
            .filter { it.metricAmountToman > 0L }
            .sortedByDescending { it.metricAmountToman }

        val totalAllAmount = nonZeroBuckets.sumOf { it.metricAmountToman }
        val visibleBuckets = nonZeroBuckets.filter { it.key !in hiddenCategoryKeys }
        val totalVisibleAmount = visibleBuckets.sumOf { it.metricAmountToman }

        // Compute exact polar sweep angles for visible slices (summing to 360 degrees)
        val angleMap = HashMap<String, Triple<Float, Float, Float>>()
        var runningAngle = START_ANGLE_TOP_DEG
        if (totalVisibleAmount > 0L) {
            visibleBuckets.forEachIndexed { idx, bucket ->
                val rawSweep = if (idx == visibleBuckets.lastIndex) {
                    (START_ANGLE_TOP_DEG + 360f) - runningAngle
                } else {
                    ((bucket.metricAmountToman.toDouble() / totalVisibleAmount.toDouble()) * 360.0).toFloat()
                }.coerceAtLeast(0f)
                val mid = runningAngle + (rawSweep / 2f)
                angleMap[bucket.key] = Triple(runningAngle, rawSweep, mid)
                runningAngle += rawSweep
            }
        }

        val allLegendSlices = nonZeroBuckets.map { b ->
            val isVisible = b.key !in hiddenCategoryKeys
            val sharePct = if (isVisible && totalVisibleAmount > 0L) {
                (((b.metricAmountToman.toDouble() / totalVisibleAmount.toDouble()) * 1000.0).roundToInt() / 10.0)
            } else if (!isVisible && totalAllAmount > 0L) {
                (((b.metricAmountToman.toDouble() / totalAllAmount.toDouble()) * 1000.0).roundToInt() / 10.0)
            } else {
                0.0
            }
            val (startDeg, sweepDeg, midDeg) = angleMap[b.key] ?: Triple(0f, 0f, 0f)
            val settlementPct = if (b.totalPayableToman > 0L) {
                ((b.totalPaidToman.toDouble() / b.totalPayableToman.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                100
            }
            DebtCategoryPieSlice(
                key = b.key,
                labelFa = b.labelFa,
                colorHex = b.colorHex,
                metricAmountToman = b.metricAmountToman,
                sharePercent = sharePct,
                startAngleDeg = startDeg,
                sweepAngleDeg = sweepDeg,
                midAngleDeg = midDeg,
                obligationsCount = b.obligationsCount,
                totalInstallmentsCount = b.totalInstallmentsCount,
                unpaidInstallmentsCount = b.unpaidInstallmentsCount,
                overdueInstallmentsCount = b.overdueInstallmentsCount,
                overdueAmountToman = b.overdueAmountToman,
                totalPayableToman = b.totalPayableToman,
                totalPaidToman = b.totalPaidToman,
                remainingDebtToman = b.remainingDebtToman,
                currentMonthDueToman = b.currentMonthDueToman,
                settlementProgressPercent = settlementPct,
                topObligations = b.obligationPreviews.sortedByDescending { it.metricAmountToman }.take(5),
                isVisibleInChart = isVisible
            )
        }

        val activeSlices = allLegendSlices.filter { it.isVisibleInChart }
        val dominantSlice = activeSlices.firstOrNull()

        val headline = when {
            activeSlices.isEmpty() -> when (metricMode) {
                DebtPieMetricMode.CURRENT_MONTH_INSTALLMENTS -> "در $currentMonthLabelFa قسطی در دسته‌های فعال ثبت نشده است."
                DebtPieMetricMode.PAID_SO_FAR -> "هنوز پرداخت ثبت‌شده‌ای در دسته‌های فعال وجود ندارد."
                else -> "بدهی فعالی در دسته‌های انتخاب‌شده وجود ندارد."
            }
            activeSlices.size == 1 -> "۱۰۰٪ ${metricMode.labelFa} در دسته «${dominantSlice!!.labelFa}» متمرکز است."
            dominantSlice!!.sharePercent >= 55.0 -> "تمرکز بالا: «${dominantSlice.labelFa}» به تنهایی ${dominantSlice.sharePercent}٪ از کل ${metricMode.labelFa} را تشکیل می‌دهد."
            else -> "توزیع متعادل در ${activeSlices.size} دسته؛ بیشترین سهم متعلق به «${dominantSlice.labelFa}» (${dominantSlice.sharePercent}٪) است."
        }

        return DebtCategoryPieChartReport(
            evaluatedDateJalali = normalizedToday,
            currentMonthLabelFa = currentMonthLabelFa,
            metricMode = metricMode,
            groupingMode = groupingMode,
            totalVisibleAmountToman = totalVisibleAmount,
            totalAllCategoriesAmountToman = totalAllAmount,
            totalObligationsCount = activeSlices.sumOf { it.obligationsCount },
            totalUnpaidInstallmentsCount = activeSlices.sumOf { it.unpaidInstallmentsCount },
            totalOverdueInstallmentsCount = activeSlices.sumOf { it.overdueInstallmentsCount },
            activeSlices = activeSlices,
            allLegendSlices = allLegendSlices,
            dominantSlice = dominantSlice,
            concentrationHeadlineFa = headline
        )
    }

    /**
     * Maps a touch coordinate `(tapX, tapY)` on the pie/donut canvas to the matching
     * [DebtCategoryPieSlice], returning `null` if the user tapped outside the outer ring
     * or inside the donut center hole (to clear selection).
     */
    fun hitTestSlice(
        slices: List<DebtCategoryPieSlice>,
        tapX: Float,
        tapY: Float,
        centerX: Float,
        centerY: Float,
        innerRadiusPx: Float,
        outerRadiusPx: Float
    ): DebtCategoryPieSlice? {
        if (slices.isEmpty() || outerRadiusPx <= 0f) return null
        val dx = tapX - centerX
        val dy = tapY - centerY
        val dist = hypot(dx, dy)
        if (dist < innerRadiusPx || dist > outerRadiusPx) return null

        // Convert atan2 (-180..180, 0 at +X right) into clockwise angle starting from -90 deg (12 o'clock)
        var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
        if (angleDeg < START_ANGLE_TOP_DEG) {
            angleDeg += 360f
        }
        return slices.firstOrNull { slice ->
            angleDeg >= slice.startAngleDeg && angleDeg <= slice.startAngleDeg + slice.sweepAngleDeg
        } ?: slices.lastOrNull()
    }

    private fun fallbackEntityCategory(ob: ObligationEntity): EntityCategory = when (ob.categoryEnum) {
        com.example.data.ObligationCategory.INSTALLMENT_LOAN -> EntityCategory.BANK
        com.example.data.ObligationCategory.BNPL_PURCHASE -> EntityCategory.BNPL_PLATFORM
        com.example.data.ObligationCategory.PERSONAL_DEBT -> EntityCategory.PERSON
        com.example.data.ObligationCategory.CHECK_OR_BILL -> EntityCategory.INSTITUTION
        com.example.data.ObligationCategory.PERSONAL_RECEIVABLE -> EntityCategory.PERSON
    }

    private fun entityCategoryAccentHex(category: EntityCategory): Long = when (category) {
        EntityCategory.BANK -> 0xFF2563EB
        EntityCategory.BNPL_PLATFORM -> 0xFF0D9488
        EntityCategory.INSTITUTION -> 0xFFD97706
        EntityCategory.PERSON -> 0xFF7C3AED
    }
}
