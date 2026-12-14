package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity

/**
 * Primary liability category buckets displayed as instant filter pills above the loan list.
 */
enum class ActiveLiabilityBucket(
    val labelFa: String,
    val descriptionFa: String,
    val accentColorHex: Long
) {
    ALL(
        labelFa = "همه",
        descriptionFa = "همه بدهی‌های فعال",
        accentColorHex = 0xFF0F766E
    ),
    MORTGAGE(
        labelFa = "وام مسکن",
        descriptionFa = "وام‌های مسکن و رهن",
        accentColorHex = 0xFF2563EB
    ),
    PERSONAL(
        labelFa = "وام شخصی",
        descriptionFa = "وام‌های شخصی، بانکی و قرض‌الحسنه",
        accentColorHex = 0xFF10B981
    ),
    CREDIT_CARD(
        labelFa = "کارت اعتباری",
        descriptionFa = "کارت‌های اعتباری و خرید اقساطی",
        accentColorHex = 0xFF7C3AED
    )
}

/**
 * Active filter selection for the loan list category pill row:
 * either one of the 4 instant primary pills (All / Mortgage / Personal / Credit Card)
 * or a specific user-created custom category ID.
 */
sealed class ActiveLiabilityFilterSelection {
    data object All : ActiveLiabilityFilterSelection()
    data object Mortgage : ActiveLiabilityFilterSelection()
    data object Personal : ActiveLiabilityFilterSelection()
    data object CreditCard : ActiveLiabilityFilterSelection()
    data class CustomCategory(val categoryId: Long) : ActiveLiabilityFilterSelection()
}

/**
 * Sort options for active liabilities displayed below the category filter pill row.
 */
enum class ActiveLiabilitySortMode(val labelFa: String) {
    NEXT_DUE_DATE("نزدیک‌ترین سررسید"),
    HIGHEST_REMAINING("بیشترین مانده"),
    HIGHEST_PROGRESS("نزدیک به تسویه")
}

/**
 * Enriched active liability row item combining an [ObligationEntity] with its resolved
 * category label, bucket classification, unpaid balance, and next upcoming installment due date.
 */
data class ActiveLiabilityListItem(
    val obligation: ObligationEntity,
    val installments: List<InstallmentEntity>,
    val resolvedCategory: LoanCategoryEntity,
    val primaryBucket: ActiveLiabilityBucket,
    val totalPayableToman: Long,
    val paidToman: Long,
    val remainingToman: Long,
    val unpaidInstallmentsCount: Int,
    val nextUnpaidDueDateJalali: String?,
    val isActiveLiability: Boolean,
    val progressRatio: Float
)

/**
 * Complete reactive filter & sort snapshot for the Active Liabilities Loan List.
 */
data class ActiveLiabilityFilterResult(
    val allEntries: List<ActiveLiabilityListItem>,
    val filteredEntries: List<ActiveLiabilityListItem>,
    val totalCountAll: Int,
    val mortgageCount: Int,
    val personalCount: Int,
    val creditCardCount: Int,
    val customCategoryCounts: Map<Long, Int>,
    val filteredTotalRemainingToman: Long,
    val filteredUnpaidInstallmentsCount: Int
)

/**
 * Pure JVM domain engine that classifies, filters, and sorts active liabilities
 * into Mortgage, Personal, Credit Card, and custom categories.
 *
 * Strictly excludes receivables ([ObligationCategory.PERSONAL_RECEIVABLE]) from liability counts
 * and defaults to active liabilities (remaining balance > 0 or having unpaid installments).
 */
object ActiveLiabilityCategoryFilterEngine {

    /**
     * Classifies a liability obligation + its resolved category into one of the 3 primary
     * liability buckets: [ActiveLiabilityBucket.MORTGAGE], [ActiveLiabilityBucket.PERSONAL],
     * or [ActiveLiabilityBucket.CREDIT_CARD].
     */
    fun classifyBucket(
        obligation: ObligationEntity,
        resolvedCategory: LoanCategoryEntity
    ): ActiveLiabilityBucket {
        val catId = resolvedCategory.id
        val iconKey = resolvedCategory.iconKeyEnum
        val normalizedCatName = LoanCustomCategoryEngine.normalizeCategoryName(resolvedCategory.name)
        val normalizedTitle = LoanCustomCategoryEngine.normalizeCategoryName(obligation.title)

        // 1. Mortgage check (explicit built-in ID, icon key, or Persian/English mortgage keywords)
        if (
            catId == LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE ||
            iconKey == LoanCategoryIconKey.MORTGAGE ||
            normalizedCatName.contains("مسکن") ||
            normalizedCatName.contains("رهن") ||
            normalizedCatName.contains("mortgage") ||
            normalizedTitle.contains("مسکن") ||
            normalizedTitle.contains("رهن") ||
            normalizedTitle.contains("خانه") ||
            normalizedTitle.contains("mortgage")
        ) {
            return ActiveLiabilityBucket.MORTGAGE
        }

        // 2. Credit Card / BNPL check (explicit built-in IDs, icon keys, or credit-card keywords)
        if (
            catId == LoanCustomCategoryEngine.BUILT_IN_ID_CREDIT_CARD ||
            catId == LoanCustomCategoryEngine.BUILT_IN_ID_BNPL ||
            iconKey == LoanCategoryIconKey.CREDIT_CARD ||
            iconKey == LoanCategoryIconKey.BNPL ||
            normalizedCatName.contains("کارت اعتباری") ||
            normalizedCatName.contains("اعتباری") ||
            normalizedCatName.contains("credit") ||
            normalizedTitle.contains("کارت اعتباری") ||
            normalizedTitle.contains("credit") ||
            obligation.categoryEnum == ObligationCategory.BNPL_PURCHASE
        ) {
            return ActiveLiabilityBucket.CREDIT_CARD
        }

        // 3. Personal & other installment loans (Personal Loan, Qarz-ol-Hasane, Auto, Checks)
        return ActiveLiabilityBucket.PERSONAL
    }

    /**
     * Evaluates all obligations into liability rows, applies active-only filtering if requested,
     * computes live badge counts for Mortgage / Personal / Credit Card / Custom categories,
     * filters by [selection], and sorts by [sortMode].
     */
    fun filterAndSortLiabilities(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        effectiveCategories: List<LoanCategoryEntity>,
        selection: ActiveLiabilityFilterSelection = ActiveLiabilityFilterSelection.All,
        sortMode: ActiveLiabilitySortMode = ActiveLiabilitySortMode.NEXT_DUE_DATE,
        activeOnly: Boolean = true
    ): ActiveLiabilityFilterResult {
        val instByOb = installments.groupBy { it.obligationId }

        // Exclude receivables — this list specifically targets liabilities
        val liabilityObligations = obligations.filter { !it.categoryEnum.isReceivable }

        val allBuiltEntries = liabilityObligations.map { ob ->
            val obInsts = instByOb[ob.id].orEmpty()
            val resolvedCat = LoanCustomCategoryEngine.resolveCategoryForObligation(ob, effectiveCategories)
            val bucket = classifyBucket(ob, resolvedCat)
            val totalPayable = obInsts.sumOf { it.effectiveTotalToman }
                .takeIf { it > 0L } ?: ob.netPayableToman
            val paid = obInsts.sumOf { it.paidAmountToman }
            val remaining = obInsts.sumOf { it.remainingToman }
                .let { sumRem ->
                    if (obInsts.isEmpty()) ob.netPayableToman.coerceAtLeast(0L) else sumRem.coerceAtLeast(0L)
                }
            val unpaidList = obInsts.filter {
                it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L
            }
            val nextDue = unpaidList.minByOrNull { it.dueDateJalali }?.dueDateJalali
            val isActive = remaining > 0L || unpaidList.isNotEmpty()
            val progress = if (totalPayable > 0L) {
                (paid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f)
            } else {
                if (isActive) 0f else 1f
            }

            ActiveLiabilityListItem(
                obligation = ob,
                installments = obInsts,
                resolvedCategory = resolvedCat,
                primaryBucket = bucket,
                totalPayableToman = totalPayable,
                paidToman = paid,
                remainingToman = remaining,
                unpaidInstallmentsCount = unpaidList.size,
                nextUnpaidDueDateJalali = nextDue,
                isActiveLiability = isActive,
                progressRatio = progress
            )
        }

        val scopedEntries = if (activeOnly) {
            allBuiltEntries.filter { it.isActiveLiability }
        } else {
            allBuiltEntries
        }

        val mortgageCount = scopedEntries.count { it.primaryBucket == ActiveLiabilityBucket.MORTGAGE }
        val personalCount = scopedEntries.count { it.primaryBucket == ActiveLiabilityBucket.PERSONAL }
        val creditCardCount = scopedEntries.count { it.primaryBucket == ActiveLiabilityBucket.CREDIT_CARD }
        val customCounts = scopedEntries
            .groupingBy { it.resolvedCategory.id }
            .eachCount()

        val matched = when (selection) {
            ActiveLiabilityFilterSelection.All -> scopedEntries
            ActiveLiabilityFilterSelection.Mortgage ->
                scopedEntries.filter { it.primaryBucket == ActiveLiabilityBucket.MORTGAGE }
            ActiveLiabilityFilterSelection.Personal ->
                scopedEntries.filter { it.primaryBucket == ActiveLiabilityBucket.PERSONAL }
            ActiveLiabilityFilterSelection.CreditCard ->
                scopedEntries.filter { it.primaryBucket == ActiveLiabilityBucket.CREDIT_CARD }
            is ActiveLiabilityFilterSelection.CustomCategory ->
                scopedEntries.filter { it.resolvedCategory.id == selection.categoryId }
        }

        val sorted = when (sortMode) {
            ActiveLiabilitySortMode.NEXT_DUE_DATE -> matched.sortedWith(
                compareBy<ActiveLiabilityListItem> { it.nextUnpaidDueDateJalali ?: "9999/99/99" }
                    .thenByDescending { it.remainingToman }
                    .thenBy { it.obligation.id }
            )
            ActiveLiabilitySortMode.HIGHEST_REMAINING -> matched.sortedWith(
                compareByDescending<ActiveLiabilityListItem> { it.remainingToman }
                    .thenBy { it.nextUnpaidDueDateJalali ?: "9999/99/99" }
                    .thenBy { it.obligation.id }
            )
            ActiveLiabilitySortMode.HIGHEST_PROGRESS -> matched.sortedWith(
                compareByDescending<ActiveLiabilityListItem> { it.progressRatio }
                    .thenBy { it.remainingToman }
                    .thenBy { it.obligation.id }
            )
        }

        return ActiveLiabilityFilterResult(
            allEntries = scopedEntries,
            filteredEntries = sorted,
            totalCountAll = scopedEntries.size,
            mortgageCount = mortgageCount,
            personalCount = personalCount,
            creditCardCount = creditCardCount,
            customCategoryCounts = customCounts,
            filteredTotalRemainingToman = sorted.sumOf { it.remainingToman },
            filteredUnpaidInstallmentsCount = sorted.sumOf { it.unpaidInstallmentsCount }
        )
    }

    /**
     * Human-readable Persian label for the currently active filter selection.
     */
    fun selectionLabelFa(
        selection: ActiveLiabilityFilterSelection,
        effectiveCategories: List<LoanCategoryEntity>
    ): String = when (selection) {
        ActiveLiabilityFilterSelection.All -> ActiveLiabilityBucket.ALL.labelFa
        ActiveLiabilityFilterSelection.Mortgage -> ActiveLiabilityBucket.MORTGAGE.labelFa
        ActiveLiabilityFilterSelection.Personal -> ActiveLiabilityBucket.PERSONAL.labelFa
        ActiveLiabilityFilterSelection.CreditCard -> ActiveLiabilityBucket.CREDIT_CARD.labelFa
        is ActiveLiabilityFilterSelection.CustomCategory ->
            effectiveCategories.firstOrNull { it.id == selection.categoryId }?.name ?: "دسته‌بندی سفارشی"
    }
}
