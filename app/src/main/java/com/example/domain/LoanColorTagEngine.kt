package com.example.domain

import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanOwnershipScope
import com.example.data.ObligationEntity

/**
 * Curated color swatch available for custom loan color tags.
 */
data class LoanTagColorOption(
    val id: String,
    val labelFa: String,
    val colorHex: Long
)

/**
 * Quick starter preset combining an ownership scope, concise Persian label, and curated color.
 */
data class LoanQuickTagPreset(
    val id: String,
    val labelFa: String,
    val scope: LoanOwnershipScope,
    val colorHex: Long
)

/**
 * Resolved visual color tag & label for a specific [ObligationEntity].
 */
data class ResolvedLoanColorTag(
    val scope: LoanOwnershipScope,
    val labelFa: String,
    val colorHex: Long,
    val isExplicitCustomLabel: Boolean,
    val isExplicitCustomColor: Boolean
)

/**
 * Interactive filter selection for differentiating active loans by ownership scope or custom label.
 */
sealed class LoanColorTagFilter {
    data object All : LoanColorTagFilter()
    data class ByScope(val scope: LoanOwnershipScope) : LoanColorTagFilter()
    data class ByCustomLabel(val normalizedLabel: String, val displayLabel: String) : LoanColorTagFilter()
}

/**
 * Summary bucket for a single custom label appearing across one or more active loans.
 */
data class CustomLoanLabelChipSummary(
    val normalizedLabel: String,
    val displayLabel: String,
    val colorHex: Long,
    val activeLoansCount: Int,
    val remainingToman: Long
)

/**
 * Portfolio-wide breakdown of active loans grouped by Personal vs. Business vs. Shared vs. Custom tags.
 */
data class LoanColorTagPortfolioBreakdown(
    val totalActiveLoansCount: Int,
    val personalCount: Int,
    val personalRemainingToman: Long,
    val businessCount: Int,
    val businessRemainingToman: Long,
    val sharedCount: Int,
    val sharedRemainingToman: Long,
    val customTaggedCount: Int,
    val customTaggedRemainingToman: Long,
    val distinctCustomLabels: List<CustomLoanLabelChipSummary>
)

/**
 * Pure JVM domain engine powering per-loan custom color tags and custom labels so users can
 * immediately distinguish Personal obligations from Business or Shared debts (and filter by any
 * custom label or scope).
 */
object LoanColorTagEngine {

    const val MAX_TAG_LABEL_LENGTH = 28

    val COLOR_PALETTE: List<LoanTagColorOption> = listOf(
        LoanTagColorOption("emerald", "زمردی (شخصی)", 0xFF10B981),
        LoanTagColorOption("sapphire", "آبی (کسب‌وکار)", 0xFF2563EB),
        LoanTagColorOption("violet", "بنفش (مشترک)", 0xFF8B5CF6),
        LoanTagColorOption("amber", "کهربایی", 0xFFD97706),
        LoanTagColorOption("ruby", "یاقوتی", 0xFFE11D48),
        LoanTagColorOption("teal", "فیروزه‌ای", 0xFF0D9488),
        LoanTagColorOption("indigo", "نیلی", 0xFF4F46E5),
        LoanTagColorOption("coral", "نارنجی", 0xFFEA580C),
        LoanTagColorOption("cyan", "آسمانی", 0xFF0284C7),
        LoanTagColorOption("rose", "رزگلد", 0xFFDB2777),
        LoanTagColorOption("olive", "زیتونی", 0xFF65A30D),
        LoanTagColorOption("slate", "ذغالی", 0xFF475569)
    )

    val QUICK_TAG_PRESETS: List<LoanQuickTagPreset> = listOf(
        LoanQuickTagPreset("personal", "شخصی", LoanOwnershipScope.PERSONAL, 0xFF10B981),
        LoanQuickTagPreset("business", "کسب‌وکار", LoanOwnershipScope.BUSINESS, 0xFF2563EB),
        LoanQuickTagPreset("shared", "مشترک", LoanOwnershipScope.SHARED, 0xFF8B5CF6),
        LoanQuickTagPreset("family_shared", "خانوادگی مشترک", LoanOwnershipScope.SHARED, 0xFFDB2777),
        LoanQuickTagPreset("partner_biz", "شراکتی / فروشگاه", LoanOwnershipScope.BUSINESS, 0xFF0284C7),
        LoanQuickTagPreset("office_ops", "دفتر / تجهیزات کار", LoanOwnershipScope.BUSINESS, 0xFF4F46E5),
        LoanQuickTagPreset("investment", "سرمایه‌گذاری", LoanOwnershipScope.CUSTOM, 0xFFD97706),
        LoanQuickTagPreset("urgent", "اولویت فوری", LoanOwnershipScope.CUSTOM, 0xFFE11D48)
    )

    fun sanitizeTagLabel(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .take(MAX_TAG_LABEL_LENGTH)
    }

    fun normalizeTagLabel(raw: String): String {
        return sanitizeTagLabel(raw)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .lowercase()
    }

    fun sanitizeOpaqueColor(colorHex: Long): Long {
        if (colorHex == 0L) return LoanOwnershipScope.PERSONAL.defaultColorHex
        return (colorHex and 0x00FFFFFFL) or 0xFF000000L
    }

    /**
     * Resolves the effective display label, scope, and opaque ARGB color for any [ObligationEntity].
     */
    fun resolveTag(obligation: ObligationEntity): ResolvedLoanColorTag {
        val scope = obligation.ownershipScopeEnum
        val cleanCustomLabel = sanitizeTagLabel(obligation.customTagLabel)
        val hasExplicitLabel = cleanCustomLabel.isNotBlank()
        val hasExplicitColor = obligation.customTagColorHex != 0L

        val displayLabel = if (hasExplicitLabel) cleanCustomLabel else scope.labelFa
        val effectiveColor = if (hasExplicitColor) {
            sanitizeOpaqueColor(obligation.customTagColorHex)
        } else {
            scope.defaultColorHex
        }

        return ResolvedLoanColorTag(
            scope = scope,
            labelFa = displayLabel,
            colorHex = effectiveColor,
            isExplicitCustomLabel = hasExplicitLabel,
            isExplicitCustomColor = hasExplicitColor
        )
    }

    /**
     * Checks whether a given [ObligationEntity] matches the currently active [LoanColorTagFilter].
     */
    fun matchesFilter(obligation: ObligationEntity, filter: LoanColorTagFilter): Boolean {
        return when (filter) {
            is LoanColorTagFilter.All -> true
            is LoanColorTagFilter.ByScope -> obligation.ownershipScopeEnum == filter.scope
            is LoanColorTagFilter.ByCustomLabel -> {
                val clean = normalizeTagLabel(obligation.customTagLabel)
                clean.isNotBlank() && clean == filter.normalizedLabel
            }
        }
    }

    /**
     * Computes counts and remaining balances across Personal, Business, Shared, and Custom labels
     * for active liabilities (strictly excluding receivables and paid-off obligations when [activeOnly] is true).
     */
    fun analyzePortfolioBreakdown(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        activeOnly: Boolean = true
    ): LoanColorTagPortfolioBreakdown {
        val instByOb = installments.groupBy { it.obligationId }

        var totalCount = 0
        var personalCount = 0
        var personalRem = 0L
        var businessCount = 0
        var businessRem = 0L
        var sharedCount = 0
        var sharedRem = 0L
        var customCount = 0
        var customRem = 0L

        val customLabelMap = linkedMapOf<String, CustomLoanLabelChipSummary>()

        obligations
            .filter { !it.categoryEnum.isReceivable }
            .forEach { ob ->
                val obInsts = instByOb[ob.id].orEmpty()
                val unpaidInsts = obInsts.filter { it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L }
                val remaining = if (obInsts.isEmpty()) ob.netPayableToman else unpaidInsts.sumOf { it.remainingToman }
                val isActive = remaining > 0L || unpaidInsts.isNotEmpty()
                if (activeOnly && !isActive) return@forEach

                totalCount++
                val resolved = resolveTag(ob)
                when (resolved.scope) {
                    LoanOwnershipScope.PERSONAL -> {
                        personalCount++
                        personalRem += remaining
                    }
                    LoanOwnershipScope.BUSINESS -> {
                        businessCount++
                        businessRem += remaining
                    }
                    LoanOwnershipScope.SHARED -> {
                        sharedCount++
                        sharedRem += remaining
                    }
                    LoanOwnershipScope.CUSTOM -> {
                        customCount++
                        customRem += remaining
                    }
                }

                // Collect distinct explicit custom labels (skip labels identical to built-in scope names)
                if (resolved.isExplicitCustomLabel) {
                    val norm = normalizeTagLabel(resolved.labelFa)
                    val builtInNorms = LoanOwnershipScope.entries.map { normalizeTagLabel(it.labelFa) }.toSet()
                    if (norm.isNotBlank() && norm !in builtInNorms) {
                        val existing = customLabelMap[norm]
                        if (existing == null) {
                            customLabelMap[norm] = CustomLoanLabelChipSummary(
                                normalizedLabel = norm,
                                displayLabel = resolved.labelFa,
                                colorHex = resolved.colorHex,
                                activeLoansCount = 1,
                                remainingToman = remaining
                            )
                        } else {
                            customLabelMap[norm] = existing.copy(
                                activeLoansCount = existing.activeLoansCount + 1,
                                remainingToman = existing.remainingToman + remaining
                            )
                        }
                    }
                }
            }

        return LoanColorTagPortfolioBreakdown(
            totalActiveLoansCount = totalCount,
            personalCount = personalCount,
            personalRemainingToman = personalRem,
            businessCount = businessCount,
            businessRemainingToman = businessRem,
            sharedCount = sharedCount,
            sharedRemainingToman = sharedRem,
            customTaggedCount = customCount,
            customTaggedRemainingToman = customRem,
            distinctCustomLabels = customLabelMap.values.sortedByDescending { it.remainingToman }
        )
    }

    fun filterLabelFa(filter: LoanColorTagFilter): String = when (filter) {
        is LoanColorTagFilter.All -> "همه برچسب‌ها"
        is LoanColorTagFilter.ByScope -> filter.scope.labelFa
        is LoanColorTagFilter.ByCustomLabel -> filter.displayLabel
    }
}
