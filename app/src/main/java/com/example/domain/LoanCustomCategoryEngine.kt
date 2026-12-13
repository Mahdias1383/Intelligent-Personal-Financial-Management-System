package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.LoanCategoryIconKey
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import kotlin.math.roundToInt

/**
 * Named color swatch option for custom loan & installment category labels.
 */
data class LoanCategoryColorSwatch(
    val id: String,
    val labelFa: String,
    val colorHex: Long
)

/**
 * Aggregated portfolio summary for a single custom or built-in loan/installment category.
 */
data class LoanCategoryPortfolioSummary(
    val category: LoanCategoryEntity,
    val obligationsCount: Int,
    val activeObligationsCount: Int,
    val totalPayableToman: Long,
    val remainingToman: Long,
    val unpaidInstallmentsCount: Int,
    val sharePercent: Int
)

/**
 * Validation result when creating or updating a custom loan/installment category.
 */
sealed class LoanCategoryValidationResult {
    data class Valid(val sanitized: LoanCategoryEntity) : LoanCategoryValidationResult()
    data class Invalid(val reasonFa: String) : LoanCategoryValidationResult()
}

/**
 * Pure JVM domain engine managing custom loan & installment categories, color labels,
 * starter presets (Mortgage, Personal Loan, Credit Card, Auto Loan, BNPL, Interest-Free Loan),
 * resolution for existing obligations, and category-level balance summaries.
 */
object LoanCustomCategoryEngine {

    const val BUILT_IN_ID_MORTGAGE = -1L
    const val BUILT_IN_ID_PERSONAL_LOAN = -2L
    const val BUILT_IN_ID_CREDIT_CARD = -3L
    const val BUILT_IN_ID_AUTO_LOAN = -4L
    const val BUILT_IN_ID_BNPL = -5L
    const val BUILT_IN_ID_QARZ_HASANEH = -6L

    const val MAX_CATEGORY_NAME_LENGTH = 32

    val COLOR_SWATCHES: List<LoanCategoryColorSwatch> = listOf(
        LoanCategoryColorSwatch("emerald", "زمردی", 0xFF10B981),
        LoanCategoryColorSwatch("sapphire", "لاجوردی", 0xFF2563EB),
        LoanCategoryColorSwatch("violet", "ارغوانی", 0xFF7C3AED),
        LoanCategoryColorSwatch("amber", "کهربایی", 0xFFD97706),
        LoanCategoryColorSwatch("ruby", "یاقوتی", 0xFFE11D48),
        LoanCategoryColorSwatch("teal", "فیروزه‌ای", 0xFF0D9488),
        LoanCategoryColorSwatch("indigo", "نیلی", 0xFF4F46E5),
        LoanCategoryColorSwatch("coral", "مرجانی", 0xFFEA580C),
        LoanCategoryColorSwatch("cyan", "آسمانی", 0xFF0284C7),
        LoanCategoryColorSwatch("olive", "زیتونی", 0xFF65A30D),
        LoanCategoryColorSwatch("rose", "رزگلد", 0xFFDB2777),
        LoanCategoryColorSwatch("slate", "سنگی", 0xFF475569)
    )

    val BUILT_IN_STARTER_CATEGORIES: List<LoanCategoryEntity> = listOf(
        LoanCategoryEntity(
            id = BUILT_IN_ID_MORTGAGE,
            name = "وام مسکن",
            colorHex = 0xFF2563EB,
            iconKey = LoanCategoryIconKey.MORTGAGE.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = true,
            sortOrder = 10
        ),
        LoanCategoryEntity(
            id = BUILT_IN_ID_PERSONAL_LOAN,
            name = "وام شخصی",
            colorHex = 0xFF10B981,
            iconKey = LoanCategoryIconKey.PERSONAL_LOAN.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = true,
            sortOrder = 20
        ),
        LoanCategoryEntity(
            id = BUILT_IN_ID_CREDIT_CARD,
            name = "کارت اعتباری",
            colorHex = 0xFF7C3AED,
            iconKey = LoanCategoryIconKey.CREDIT_CARD.name,
            baseObligationCategory = ObligationCategory.BNPL_PURCHASE.name,
            isBuiltIn = true,
            sortOrder = 30
        ),
        LoanCategoryEntity(
            id = BUILT_IN_ID_AUTO_LOAN,
            name = "وام خودرو",
            colorHex = 0xFFD97706,
            iconKey = LoanCategoryIconKey.AUTO_LOAN.name,
            baseObligationCategory = ObligationCategory.INSTALLMENT_LOAN.name,
            isBuiltIn = true,
            sortOrder = 40
        ),
        LoanCategoryEntity(
            id = BUILT_IN_ID_BNPL,
            name = "خرید اقساطی",
            colorHex = 0xFF0D9488,
            iconKey = LoanCategoryIconKey.BNPL.name,
            baseObligationCategory = ObligationCategory.BNPL_PURCHASE.name,
            isBuiltIn = true,
            sortOrder = 50
        ),
        LoanCategoryEntity(
            id = BUILT_IN_ID_QARZ_HASANEH,
            name = "وام قرض‌الحسنه",
            colorHex = 0xFF0284C7,
            iconKey = LoanCategoryIconKey.QARZ_HASANEH.name,
            baseObligationCategory = ObligationCategory.PERSONAL_DEBT.name,
            isBuiltIn = true,
            sortOrder = 60
        )
    )

    /**
     * Merges Room-persisted [persistedCategories] with [BUILT_IN_STARTER_CATEGORIES].
     * Any persisted row with a matching negative built-in ID overrides the default name/color/icon,
     * while positive-ID rows represent user-created custom categories.
     */
    fun resolveEffectiveCategories(
        persistedCategories: List<LoanCategoryEntity>
    ): List<LoanCategoryEntity> {
        val persistedById = persistedCategories.associateBy { it.id }
        val builtInMerged = BUILT_IN_STARTER_CATEGORIES.map { starter ->
            persistedById[starter.id]?.copy(isBuiltIn = true) ?: starter
        }
        val customOnly = persistedCategories
            .filter { it.id > 0L }
            .sortedWith(compareBy<LoanCategoryEntity> { it.sortOrder }.thenBy { it.id })
        return (builtInMerged + customOnly).sortedWith(
            compareBy<LoanCategoryEntity> { it.sortOrder }.thenBy { it.id }
        )
    }

    /**
     * Normalizes category names for case- and whitespace-insensitive duplicate checks.
     */
    fun normalizeCategoryName(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .lowercase()
    }

    /**
     * Validates a category draft before saving to Room.
     */
    fun validateCategoryDraft(
        draftId: Long,
        rawName: String,
        colorHex: Long,
        iconKey: LoanCategoryIconKey,
        baseObligationCategory: ObligationCategory,
        existingCategories: List<LoanCategoryEntity>
    ): LoanCategoryValidationResult {
        val cleanedName = rawName.trim().replace(Regex("\\s+"), " ")
        if (cleanedName.isEmpty()) {
            return LoanCategoryValidationResult.Invalid("لطفاً نام دسته‌بندی را وارد کنید.")
        }
        if (cleanedName.length > MAX_CATEGORY_NAME_LENGTH) {
            return LoanCategoryValidationResult.Invalid("نام دسته‌بندی حداکثر می‌تواند ۳۲ کاراکتر باشد.")
        }
        val normalizedTarget = normalizeCategoryName(cleanedName)
        val hasDuplicate = existingCategories.any { existing ->
            existing.id != draftId && normalizeCategoryName(existing.name) == normalizedTarget
        }
        if (hasDuplicate) {
            return LoanCategoryValidationResult.Invalid("دسته‌بندی با نام «$cleanedName» از قبل وجود دارد.")
        }

        val opaqueColorHex = sanitizeOpaqueArgb(colorHex)
        val isBuiltIn = draftId < 0L || existingCategories.any { it.id == draftId && it.isBuiltIn }
        val existingSortOrder = existingCategories.firstOrNull { it.id == draftId }?.sortOrder
        val nextSortOrder = existingSortOrder
            ?: ((existingCategories.maxOfOrNull { it.sortOrder } ?: 60) + 10)

        return LoanCategoryValidationResult.Valid(
            LoanCategoryEntity(
                id = draftId,
                name = cleanedName,
                colorHex = opaqueColorHex,
                iconKey = iconKey.name,
                baseObligationCategory = baseObligationCategory.name,
                isBuiltIn = isBuiltIn,
                sortOrder = nextSortOrder
            )
        )
    }

    /**
     * Ensures the color label is a valid fully opaque ARGB color (alpha = 0xFF).
     */
    fun sanitizeOpaqueArgb(colorHex: Long): Long {
        val rgb = colorHex and 0x00FFFFFFL
        return if (rgb == 0L && (colorHex ushr 24) == 0L) {
            COLOR_SWATCHES.first().colorHex
        } else {
            0xFF000000L or rgb
        }
    }

    /**
     * Resolves the visual [LoanCategoryEntity] for an [ObligationEntity].
     * 1. Exact match on `obligation.customCategoryId` if set and present in [effectiveCategories].
     * 2. Intelligent fallback based on title keywords (مسکن/رهن, خودرو, کارت اعتباری, قرض‌الحسنه)
     *    and base [ObligationCategory] so existing obligations immediately display relevant color labels.
     */
    fun resolveCategoryForObligation(
        obligation: ObligationEntity,
        effectiveCategories: List<LoanCategoryEntity>
    ): LoanCategoryEntity {
        val byId = effectiveCategories.associateBy { it.id }
        obligation.customCategoryId?.let { explicitId ->
            byId[explicitId]?.let { return it }
        }

        val normalizedTitle = normalizeCategoryName(obligation.title)
        val inferredId = when {
            normalizedTitle.contains("مسکن") ||
                normalizedTitle.contains("رهن") ||
                normalizedTitle.contains("خانه") ||
                normalizedTitle.contains("mortgage") -> BUILT_IN_ID_MORTGAGE
            normalizedTitle.contains("خودرو") ||
                normalizedTitle.contains("ماشین") ||
                normalizedTitle.contains("auto") -> BUILT_IN_ID_AUTO_LOAN
            normalizedTitle.contains("کارت اعتباری") ||
                normalizedTitle.contains("credit") -> BUILT_IN_ID_CREDIT_CARD
            normalizedTitle.contains("قرض‌الحسنه") ||
                normalizedTitle.contains("قرض الحسنه") ||
                normalizedTitle.contains("صندوق") -> BUILT_IN_ID_QARZ_HASANEH
            obligation.categoryEnum == ObligationCategory.BNPL_PURCHASE -> BUILT_IN_ID_BNPL
            obligation.categoryEnum == ObligationCategory.PERSONAL_DEBT -> BUILT_IN_ID_QARZ_HASANEH
            else -> BUILT_IN_ID_PERSONAL_LOAN
        }

        return byId[inferredId]
            ?: effectiveCategories.firstOrNull { it.baseCategoryEnum == obligation.categoryEnum }
            ?: effectiveCategories.firstOrNull()
            ?: BUILT_IN_STARTER_CATEGORIES.first()
    }

    /**
     * Filters [obligations] by a selected [categoryId] (null = return all obligations).
     */
    fun filterObligationsByCategory(
        obligations: List<ObligationEntity>,
        selectedCategoryId: Long?,
        effectiveCategories: List<LoanCategoryEntity>
    ): List<ObligationEntity> {
        if (selectedCategoryId == null) return obligations
        return obligations.filter { ob ->
            resolveCategoryForObligation(ob, effectiveCategories).id == selectedCategoryId
        }
    }

    /**
     * Summarizes debt obligations and remaining unpaid balances grouped by custom/built-in category.
     * Excludes receivables (`ObligationCategory.PERSONAL_RECEIVABLE`) from liability totals.
     */
    fun summarizePortfolioByCategory(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        effectiveCategories: List<LoanCategoryEntity>
    ): List<LoanCategoryPortfolioSummary> {
        val debtObligations = obligations.filter { !it.categoryEnum.isReceivable }
        val instByOb = installments.groupBy { it.obligationId }

        val grouped = debtObligations.groupBy { ob ->
            resolveCategoryForObligation(ob, effectiveCategories).id
        }

        val grandTotalRemaining = debtObligations.sumOf { ob ->
            instByOb[ob.id].orEmpty().sumOf { it.remainingToman }
        }

        return effectiveCategories.map { cat ->
            val catObs = grouped[cat.id].orEmpty()
            var totalPayable = 0L
            var remaining = 0L
            var activeCount = 0
            var unpaidInstallments = 0

            catObs.forEach { ob ->
                val obInsts = instByOb[ob.id].orEmpty()
                val obPayable = obInsts.sumOf { it.effectiveTotalToman }
                val obRem = obInsts.sumOf { it.remainingToman }
                totalPayable += obPayable
                remaining += obRem
                if (obRem > 0L) activeCount++
                unpaidInstallments += obInsts.count {
                    it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L
                }
            }

            val sharePct = if (grandTotalRemaining > 0L && remaining > 0L) {
                ((remaining.toDouble() / grandTotalRemaining.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }

            LoanCategoryPortfolioSummary(
                category = cat,
                obligationsCount = catObs.size,
                activeObligationsCount = activeCount,
                totalPayableToman = totalPayable,
                remainingToman = remaining,
                unpaidInstallmentsCount = unpaidInstallments,
                sharePercent = sharePct
            )
        }
    }
}
