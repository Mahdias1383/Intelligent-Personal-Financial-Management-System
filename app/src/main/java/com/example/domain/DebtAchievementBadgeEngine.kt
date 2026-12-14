package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Visual & prestige tier for each gamified debt-payoff achievement medal.
 */
enum class AchievementBadgeTier(
    val labelFa: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val rimColorHex: Long
) {
    BRONZE(
        labelFa = "برنزی",
        primaryColorHex = 0xFFCD7F32,
        secondaryColorHex = 0xFF8C4A1C,
        rimColorHex = 0xFFF2B880
    ),
    SILVER(
        labelFa = "نقره‌ای",
        primaryColorHex = 0xFFC0C9D4,
        secondaryColorHex = 0xFF6B7787,
        rimColorHex = 0xFFF1F5F9
    ),
    EMERALD(
        labelFa = "زمردی",
        primaryColorHex = 0xFF10B981,
        secondaryColorHex = 0xFF047857,
        rimColorHex = 0xFF6EE7B7
    ),
    GOLD(
        labelFa = "طلایی",
        primaryColorHex = 0xFFF59E0B,
        secondaryColorHex = 0xFFB45309,
        rimColorHex = 0xFFFDE68A
    ),
    PLATINUM(
        labelFa = "پلاتینی",
        primaryColorHex = 0xFF38BDF8,
        secondaryColorHex = 0xFF0369A1,
        rimColorHex = 0xFFBAE6FD
    ),
    DIAMOND(
        labelFa = "الماس",
        primaryColorHex = 0xFFA855F7,
        secondaryColorHex = 0xFF6D28D9,
        rimColorHex = 0xFFE9D5FF
    ),
    OBSIDIAN_CROWN(
        labelFa = "تاج آزادی",
        primaryColorHex = 0xFFEAB308,
        secondaryColorHex = 0xFF111827,
        rimColorHex = 0xFFFEF08A
    )
}

enum class AchievementBadgeCategory(val labelFa: String) {
    DEBT_PERCENTAGE("درصد تسویه بدهی"),
    MASTERY_HABIT("نشان‌های مهارتی")
}

enum class AchievementBadgeIconKey {
    SPARK,
    ROCKET,
    SHIELD_QUARTER,
    BOLT,
    HALFWAY_STAR,
    DIAMOND_PEAK,
    SUMMIT_FLAG,
    FREEDOM_CROWN,
    LOAN_CHECK,
    NO_OVERDUE_SHIELD,
    STREAK_FLAME,
    MULTI_TROPHY
}

enum class AchievementBadgeFilter(val labelFa: String) {
    ALL("همه نشان‌ها"),
    PERCENTAGE("درصد تسویه"),
    MASTERY("مهارتی"),
    UNLOCKED("بازشده"),
    LOCKED("در مسیر")
}

data class DebtAchievementDefinition(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val celebrationMessageFa: String,
    val category: AchievementBadgeCategory,
    val tier: AchievementBadgeTier,
    val iconKey: AchievementBadgeIconKey,
    val xpReward: Int,
    val targetPercent: Int? = null,
    val sortOrder: Int
)

data class DebtAchievementBadgeItem(
    val definition: DebtAchievementDefinition,
    val isUnlocked: Boolean,
    val progressFraction: Float,
    val progressLabelFa: String,
    val remainingToUnlockToman: Long,
    val unlockedDateJalali: String?
)

data class DebtFreedomRank(
    val level: Int,
    val titleFa: String,
    val minXp: Int,
    val nextLevelMinXp: Int?,
    val accentColorHex: Long
)

data class DebtAchievementProgressReport(
    val totalDebtPayableToman: Long = 0L,
    val totalDebtPaidToman: Long = 0L,
    val totalDebtRemainingToman: Long = 0L,
    val paidPercentageExact: Double = 0.0,
    val paidPercentageInt: Int = 0,
    val paidInstallmentsCount: Int = 0,
    val overdueDebtInstallmentsCount: Int = 0,
    val fullyClearedLoansCount: Int = 0,
    val totalDebtLoansCount: Int = 0,
    val badges: List<DebtAchievementBadgeItem> = emptyList(),
    val percentageMilestones: List<DebtAchievementBadgeItem> = emptyList(),
    val masteryBadges: List<DebtAchievementBadgeItem> = emptyList(),
    val unlockedCount: Int = 0,
    val totalCount: Int = 0,
    val earnedXp: Int = 0,
    val maxPossibleXp: Int = 0,
    val currentRank: DebtFreedomRank = DebtAchievementBadgeEngine.RANKS.first(),
    val rankProgressFraction: Float = 0f,
    val xpToNextRank: Int = 0,
    val nextPercentageMilestone: DebtAchievementBadgeItem? = null,
    val latestUnlockedBadge: DebtAchievementBadgeItem? = null,
    val hasActiveDebtPortfolio: Boolean = false
)

/**
 * Pure JVM engine for the Gamified Debt Payoff Achievement Badge System.
 *
 * Strictly evaluates payable debts (excluding `PERSONAL_RECEIVABLE`) so progress percentages,
 * milestone unlocks, XP, and ranks faithfully mirror the user's real debt-elimination journey.
 */
object DebtAchievementBadgeEngine {

    val DEFINITIONS: List<DebtAchievementDefinition> = listOf(
        // === Percentage of Total Debt Paid Off Milestones ===
        DebtAchievementDefinition(
            id = "debt_pct_01",
            titleFa = "اولین جرقه تسویه",
            subtitleFa = "پرداخت حداقل ۱٪ از کل بدهی‌ها",
            celebrationMessageFa = "شروع عالی! اولین گام واقعی در مسیر حذف بدهی‌ها را با موفقیت برداشتید.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.BRONZE,
            iconKey = AchievementBadgeIconKey.SPARK,
            xpReward = 50,
            targetPercent = 1,
            sortOrder = 10
        ),
        DebtAchievementDefinition(
            id = "debt_pct_10",
            titleFa = "شتاب ۱۰ درصدی",
            subtitleFa = "تسویه ۱۰٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "ده درصد از بار بدهی شما برای همیشه حذف شد! ریتم پرداختتان فوق‌العاده است.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.BRONZE,
            iconKey = AchievementBadgeIconKey.ROCKET,
            xpReward = 100,
            targetPercent = 10,
            sortOrder = 20
        ),
        DebtAchievementDefinition(
            id = "debt_pct_25",
            titleFa = "فتح یک‌چهارم (۲۵٪)",
            subtitleFa = "تسویه ۲۵٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "یک‌چهارم کل بدهی‌ها پشت سر گذاشته شد! نشان نقره‌ای استقامت از آن شماست.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.SILVER,
            iconKey = AchievementBadgeIconKey.SHIELD_QUARTER,
            xpReward = 200,
            targetPercent = 25,
            sortOrder = 30
        ),
        DebtAchievementDefinition(
            id = "debt_pct_40",
            titleFa = "اراده پولادین (۴۰٪)",
            subtitleFa = "تسویه ۴۰٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "۴۰ درصد از بدهی‌ها تسویه شد! به نیمه مسیر آزادی مالی بسیار نزدیک شده‌اید.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.EMERALD,
            iconKey = AchievementBadgeIconKey.BOLT,
            xpReward = 300,
            targetPercent = 40,
            sortOrder = 40
        ),
        DebtAchievementDefinition(
            id = "debt_pct_50",
            titleFa = "نیمه راه آزادی (۵۰٪)",
            subtitleFa = "تسویه ۵۰٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "تبریک ویژه! نیمی از کل بدهی‌هایتان پرداخت شد؛ از اینجا به بعد سرازیری آزادی است.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.GOLD,
            iconKey = AchievementBadgeIconKey.HALFWAY_STAR,
            xpReward = 450,
            targetPercent = 50,
            sortOrder = 50
        ),
        DebtAchievementDefinition(
            id = "debt_pct_75",
            titleFa = "سه‌چهارم قله (۷۵٪)",
            subtitleFa = "تسویه ۷۵٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "شگفت‌انگیز است! ۷۵ درصد از کل بدهی‌ها تسویه شده و خط پایان دیده می‌شود.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.PLATINUM,
            iconKey = AchievementBadgeIconKey.DIAMOND_PEAK,
            xpReward = 650,
            targetPercent = 75,
            sortOrder = 60
        ),
        DebtAchievementDefinition(
            id = "debt_pct_90",
            titleFa = "آستانه پیروزی (۹۰٪)",
            subtitleFa = "تسویه ۹۰٪ از مجموع کل بدهی‌ها",
            celebrationMessageFa = "تنها ۱۰ درصد باقی مانده! نشان الماس پایانی را با افتخار دریافت کردید.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.DIAMOND,
            iconKey = AchievementBadgeIconKey.SUMMIT_FLAG,
            xpReward = 850,
            targetPercent = 90,
            sortOrder = 70
        ),
        DebtAchievementDefinition(
            id = "debt_pct_100",
            titleFa = "آزادی کامل (۱۰۰٪)",
            subtitleFa = "تسویه ۱۰۰٪ تمامی بدهی‌ها و اقساط",
            celebrationMessageFa = "افتخار بی‌نظیر! شما به آزادی کامل از بدهی رسیدید و تاج طلایی ترازینو را فتح کردید.",
            category = AchievementBadgeCategory.DEBT_PERCENTAGE,
            tier = AchievementBadgeTier.OBSIDIAN_CROWN,
            iconKey = AchievementBadgeIconKey.FREEDOM_CROWN,
            xpReward = 1200,
            targetPercent = 100,
            sortOrder = 80
        ),

        // === Bonus Mastery & Discipline Badges ===
        DebtAchievementDefinition(
            id = "mastery_first_loan_cleared",
            titleFa = "ختم اولین پرونده",
            subtitleFa = "تسویه کامل حداقل ۱ وام یا تعهد مالی",
            celebrationMessageFa = "یک پرونده بدهی به طور کامل بسته شد! اثر گلوله‌برفی شما رسماً شروع شد.",
            category = AchievementBadgeCategory.MASTERY_HABIT,
            tier = AchievementBadgeTier.GOLD,
            iconKey = AchievementBadgeIconKey.LOAN_CHECK,
            xpReward = 250,
            targetPercent = null,
            sortOrder = 90
        ),
        DebtAchievementDefinition(
            id = "mastery_zero_overdue",
            titleFa = "سپر خوش‌حسابی",
            subtitleFa = "صفر قسط معوقه با حداقل ۱ قسط پرداخت‌شده",
            celebrationMessageFa = "انضباط مالی بی‌نقص! هیچ قسط معوقه‌ای در پرونده بدهی شما وجود ندارد.",
            category = AchievementBadgeCategory.MASTERY_HABIT,
            tier = AchievementBadgeTier.EMERALD,
            iconKey = AchievementBadgeIconKey.NO_OVERDUE_SHIELD,
            xpReward = 200,
            targetPercent = null,
            sortOrder = 100
        ),
        DebtAchievementDefinition(
            id = "mastery_five_installments",
            titleFa = "تداوم ۵ قسط موفق",
            subtitleFa = "پرداخت کامل حداقل ۵ قسط بدهی",
            celebrationMessageFa = "۵ قسط متوالی با موفقیت تسویه شد؛ عادت طلایی پرداخت منظم شکل گرفته است.",
            category = AchievementBadgeCategory.MASTERY_HABIT,
            tier = AchievementBadgeTier.SILVER,
            iconKey = AchievementBadgeIconKey.STREAK_FLAME,
            xpReward = 150,
            targetPercent = null,
            sortOrder = 110
        ),
        DebtAchievementDefinition(
            id = "mastery_three_loans_cleared",
            titleFa = "فاتح سه‌گانه بدهی",
            subtitleFa = "بستن کامل حداقل ۳ پرونده وام یا بدهی",
            celebrationMessageFa = "۳ پرونده بدهی را به طور کامل تسویه کردید! شما یک استراتژیست مالی واقعی هستید.",
            category = AchievementBadgeCategory.MASTERY_HABIT,
            tier = AchievementBadgeTier.DIAMOND,
            iconKey = AchievementBadgeIconKey.MULTI_TROPHY,
            xpReward = 500,
            targetPercent = null,
            sortOrder = 120
        )
    )

    val RANKS: List<DebtFreedomRank> = listOf(
        DebtFreedomRank(1, "شروع‌کننده مصمم", 0, 150, 0xFF94A3B8),
        DebtFreedomRank(2, "برنامه‌ریز هوشمند", 150, 400, 0xFFCD7F32),
        DebtFreedomRank(3, "مدافع بودجه", 400, 800, 0xFFC0C9D4),
        DebtFreedomRank(4, "شتاب‌دهنده تسویه", 800, 1350, 0xFF10B981),
        DebtFreedomRank(5, "فرمانده اقساط", 1350, 2100, 0xFFF59E0B),
        DebtFreedomRank(6, "قهرمان بدون بدهی", 2100, 3100, 0xFF38BDF8),
        DebtFreedomRank(7, "الماس ثبات مالی", 3100, 4200, 0xFFA855F7),
        DebtFreedomRank(8, "استاد آزادی مالی", 4200, null, 0xFFEAB308)
    )

    /**
     * Evaluates all achievement milestones from the user's real Room obligations & installments.
     */
    fun evaluateProgress(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        unlockedDatesByBadgeId: Map<String, String> = emptyMap(),
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): DebtAchievementProgressReport {
        val debtObligations = obligations.filter { !it.categoryEnum.isReceivable }
        val debtObIds = debtObligations.map { it.id }.toHashSet()
        val debtInstallments = installments.filter { it.obligationId in debtObIds }

        val totalPayable = debtInstallments.sumOf { it.effectiveTotalToman.coerceAtLeast(0L) }
        val totalPaid = debtInstallments.sumOf {
            it.paidAmountToman.coerceIn(0L, it.effectiveTotalToman.coerceAtLeast(0L))
        }
        val totalRemaining = (totalPayable - totalPaid).coerceAtLeast(0L)

        val paidPctExact = if (totalPayable > 0L) {
            ((totalPaid.toDouble() / totalPayable.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val paidPctInt = if (totalPayable > 0L && totalRemaining == 0L) {
            100
        } else {
            paidPctExact.toInt().coerceIn(0, 99)
        }

        val paidInstallmentsCount = debtInstallments.count { it.statusEnum == InstallmentStatus.PAID }
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)
        val overdueCount = debtInstallments.count { inst ->
            inst.statusEnum != InstallmentStatus.PAID &&
                inst.remainingToman > 0L &&
                (inst.statusEnum == InstallmentStatus.OVERDUE ||
                    JalaliCalendarEngine.diffJalaliDays(normalizedToday, inst.dueDateJalali) < 0)
        }

        val installmentsByOb = debtInstallments.groupBy { it.obligationId }
        val fullyClearedLoansCount = debtObligations.count { ob ->
            val obInsts = installmentsByOb[ob.id].orEmpty()
            obInsts.isNotEmpty() && obInsts.all { it.statusEnum == InstallmentStatus.PAID || it.remainingToman <= 0L }
        }

        val hasPortfolio = totalPayable > 0L

        val badgeItems = DEFINITIONS.sortedBy { it.sortOrder }.map { def ->
            when {
                def.targetPercent != null -> {
                    val targetPct = def.targetPercent
                    val unlocked = hasPortfolio && (
                        if (targetPct == 100) totalRemaining == 0L
                        else paidPctExact + 1e-6 >= targetPct.toDouble()
                    )
                    val progressFraction = if (!hasPortfolio) {
                        0f
                    } else if (unlocked) {
                        1f
                    } else {
                        (paidPctExact / targetPct.toDouble()).toFloat().coerceIn(0f, 0.995f)
                    }
                    val targetAmountToman = if (!hasPortfolio) {
                        0L
                    } else if (targetPct == 100) {
                        totalPayable
                    } else {
                        ceil(totalPayable * (targetPct / 100.0)).toLong()
                    }
                    val remainingToUnlock = if (unlocked || !hasPortfolio) {
                        0L
                    } else {
                        (targetAmountToman - totalPaid).coerceAtLeast(0L)
                    }
                    val progressLabel = if (unlocked) {
                        "بازشده (${targetPct}٪)"
                    } else if (!hasPortfolio) {
                        "۰٪ از ${targetPct}٪"
                    } else {
                        "${paidPctInt}٪ از ${targetPct}٪"
                    }
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = unlocked,
                        progressFraction = progressFraction,
                        progressLabelFa = progressLabel,
                        remainingToUnlockToman = remainingToUnlock,
                        unlockedDateJalali = if (unlocked) unlockedDatesByBadgeId[def.id] else null
                    )
                }

                def.id == "mastery_first_loan_cleared" -> {
                    val unlocked = fullyClearedLoansCount >= 1
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = unlocked,
                        progressFraction = if (unlocked) 1f else 0f,
                        progressLabelFa = if (unlocked) "$fullyClearedLoansCount پرونده تسویه‌شده" else "۰ از ۱ پرونده",
                        remainingToUnlockToman = 0L,
                        unlockedDateJalali = if (unlocked) unlockedDatesByBadgeId[def.id] else null
                    )
                }

                def.id == "mastery_zero_overdue" -> {
                    val unlocked = hasPortfolio && paidInstallmentsCount >= 1 && overdueCount == 0
                    val label = when {
                        unlocked -> "۰ معوقه • عالی"
                        !hasPortfolio -> "در انتظار ثبت بدهی"
                        paidInstallmentsCount == 0 -> "نیاز به اولین پرداخت"
                        else -> "$overdueCount قسط معوقه باقی مانده"
                    }
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = unlocked,
                        progressFraction = if (unlocked) 1f else if (overdueCount == 0 && hasPortfolio) 0.5f else 0.15f,
                        progressLabelFa = label,
                        remainingToUnlockToman = 0L,
                        unlockedDateJalali = if (unlocked) unlockedDatesByBadgeId[def.id] else null
                    )
                }

                def.id == "mastery_five_installments" -> {
                    val unlocked = paidInstallmentsCount >= 5
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = unlocked,
                        progressFraction = (paidInstallmentsCount / 5f).coerceIn(0f, 1f),
                        progressLabelFa = "${paidInstallmentsCount.coerceAtMost(5)} از ۵ قسط",
                        remainingToUnlockToman = 0L,
                        unlockedDateJalali = if (unlocked) unlockedDatesByBadgeId[def.id] else null
                    )
                }

                def.id == "mastery_three_loans_cleared" -> {
                    val unlocked = fullyClearedLoansCount >= 3
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = unlocked,
                        progressFraction = (fullyClearedLoansCount / 3f).coerceIn(0f, 1f),
                        progressLabelFa = "${fullyClearedLoansCount.coerceAtMost(3)} از ۳ پرونده",
                        remainingToUnlockToman = 0L,
                        unlockedDateJalali = if (unlocked) unlockedDatesByBadgeId[def.id] else null
                    )
                }

                else -> {
                    DebtAchievementBadgeItem(
                        definition = def,
                        isUnlocked = false,
                        progressFraction = 0f,
                        progressLabelFa = "",
                        remainingToUnlockToman = 0L,
                        unlockedDateJalali = null
                    )
                }
            }
        }

        val percentageMilestones = badgeItems.filter { it.definition.category == AchievementBadgeCategory.DEBT_PERCENTAGE }
        val masteryBadges = badgeItems.filter { it.definition.category == AchievementBadgeCategory.MASTERY_HABIT }
        val unlockedBadges = badgeItems.filter { it.isUnlocked }
        val earnedXp = unlockedBadges.sumOf { it.definition.xpReward }
        val maxPossibleXp = DEFINITIONS.sumOf { it.xpReward }

        val currentRank = RANKS.lastOrNull { earnedXp >= it.minXp } ?: RANKS.first()
        val nextLevelMin = currentRank.nextLevelMinXp
        val rankProgress = if (nextLevelMin == null) {
            1f
        } else {
            val span = (nextLevelMin - currentRank.minXp).coerceAtLeast(1)
            ((earnedXp - currentRank.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        val xpToNext = if (nextLevelMin == null) 0 else (nextLevelMin - earnedXp).coerceAtLeast(0)

        val nextPercentMilestone = percentageMilestones.firstOrNull { !it.isUnlocked }
        val latestUnlocked = percentageMilestones.lastOrNull { it.isUnlocked }
            ?: unlockedBadges.lastOrNull()

        return DebtAchievementProgressReport(
            totalDebtPayableToman = totalPayable,
            totalDebtPaidToman = totalPaid,
            totalDebtRemainingToman = totalRemaining,
            paidPercentageExact = paidPctExact,
            paidPercentageInt = paidPctInt,
            paidInstallmentsCount = paidInstallmentsCount,
            overdueDebtInstallmentsCount = overdueCount,
            fullyClearedLoansCount = fullyClearedLoansCount,
            totalDebtLoansCount = debtObligations.size,
            badges = badgeItems,
            percentageMilestones = percentageMilestones,
            masteryBadges = masteryBadges,
            unlockedCount = unlockedBadges.size,
            totalCount = badgeItems.size,
            earnedXp = earnedXp,
            maxPossibleXp = maxPossibleXp,
            currentRank = currentRank,
            rankProgressFraction = rankProgress,
            xpToNextRank = xpToNext,
            nextPercentageMilestone = nextPercentMilestone,
            latestUnlockedBadge = latestUnlocked,
            hasActiveDebtPortfolio = hasPortfolio
        )
    }

    /**
     * Filters badge items for the Trophy Room tabs.
     */
    fun filterBadges(
        report: DebtAchievementProgressReport,
        filter: AchievementBadgeFilter
    ): List<DebtAchievementBadgeItem> {
        return when (filter) {
            AchievementBadgeFilter.ALL -> report.badges
            AchievementBadgeFilter.PERCENTAGE -> report.percentageMilestones
            AchievementBadgeFilter.MASTERY -> report.masteryBadges
            AchievementBadgeFilter.UNLOCKED -> report.badges.filter { it.isUnlocked }
            AchievementBadgeFilter.LOCKED -> report.badges.filter { !it.isUnlocked }
        }
    }

    /**
     * Returns newly unlocked badges that are not yet present in [acknowledgedBadgeIds],
     * sorted so the highest-impact percentage milestone appears first for celebration.
     */
    fun detectNewlyUnlockedBadges(
        report: DebtAchievementProgressReport,
        acknowledgedBadgeIds: Set<String>
    ): List<DebtAchievementBadgeItem> {
        return report.badges
            .filter { it.isUnlocked && it.definition.id !in acknowledgedBadgeIds }
            .sortedWith(
                compareByDescending<DebtAchievementBadgeItem> { it.definition.targetPercent ?: -1 }
                    .thenByDescending { it.definition.xpReward }
            )
    }

    fun serializeUnlockedDatesMap(map: Map<String, String>): String {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        return json.toString()
    }

    fun deserializeUnlockedDatesMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = LinkedHashMap<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optString(key, "")
                if (key.isNotBlank() && value.isNotBlank()) {
                    result[key] = value
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun serializeAcknowledgedIds(ids: Set<String>): String {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        return array.toString()
    }

    fun deserializeAcknowledgedIds(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    val v = array.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun formatPercentOneDecimal(pct: Double): String {
        val rounded = (pct * 10.0).roundToInt() / 10.0
        return if (rounded == rounded.toInt().toDouble()) {
            "${rounded.toInt()}٪"
        } else {
            "${rounded}٪"
        }
    }
}
