package com.example.widget

import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.PaymentInterval
import com.example.data.ScheduleMode
import com.example.data.TrustPriority
import com.example.domain.InstallmentScheduleEngine
import java.util.Locale

/**
 * Supported quick-log workflows available directly from the Home Screen Widget or Quick-Add Button.
 */
enum class WidgetQuickLogMode(val labelFa: String) {
    EXPENSE("ثبت هزینه سریع"),
    DEBT_PAYMENT("پرداخت بدهی / قسط")
}

/**
 * Pre-configured 1-tap quick expense preset for rapid home screen expense recording.
 */
data class QuickExpensePreset(
    val id: String,
    val titleFa: String,
    val shortBadgeFa: String,
    val defaultAmountToman: Long,
    val budgetCategory: BudgetCategoryIconKey
)

/**
 * Snapshot rendered inside the Home Screen Widget (`RemoteViews`).
 */
data class QuickLogWidgetSnapshot(
    val todayJalali: String,
    val totalRemainingDebtToman: Long,
    val activeUnpaidDebtCount: Int,
    val urgentCount: Int,
    val nextDueInstallmentId: Long?,
    val nextDueObligationTitleFa: String,
    val nextDueInstallmentTitleFa: String,
    val nextDueRemainingToman: Long,
    val nextDueDateJalali: String,
    val nextDueRelativeLabelFa: String,
    val summaryHeaderFa: String,
    val currentMonthBudgetSpentToman: Long = 0L,
    val currentMonthBudgetLimitToman: Long = 0L
)

/**
 * Validation result for quick-log input submitted from the floating widget sheet.
 */
sealed class QuickLogValidationResult {
    data object Valid : QuickLogValidationResult()
    data class Invalid(val errorMessageFa: String) : QuickLogValidationResult()
}

/**
 * Pair of newly created obligation + single installment records for a quick expense or new debt.
 */
data class QuickExpenseBundle(
    val obligation: ObligationEntity,
    val installment: InstallmentEntity,
    val budgetCategoryIconKey: BudgetCategoryIconKey = BudgetCategoryIconKey.OTHER
)

/**
 * Pure domain engine powering the **Tarazino Home Screen Quick-Add Expense Button**,
 * **Home Screen Quick-Log Widget**, and lightweight floating quick-entry overlay.
 */
object QuickLogWidgetEngine {

    val QUICK_EXPENSE_PRESETS: List<QuickExpensePreset> = listOf(
        QuickExpensePreset(
            id = "groceries",
            titleFa = "خرید روزمره و خواروبار",
            shortBadgeFa = "سوپرمارکت",
            defaultAmountToman = 350_000L,
            budgetCategory = BudgetCategoryIconKey.FOOD
        ),
        QuickExpensePreset(
            id = "transport",
            titleFa = "حمل‌ونقل و تاکسی",
            shortBadgeFa = "تاکسی و سوخت",
            defaultAmountToman = 150_000L,
            budgetCategory = BudgetCategoryIconKey.TRANSPORT
        ),
        QuickExpensePreset(
            id = "cafe_food",
            titleFa = "کافه و رستوران",
            shortBadgeFa = "کافه و غذا",
            defaultAmountToman = 280_000L,
            budgetCategory = BudgetCategoryIconKey.ENTERTAINMENT
        ),
        QuickExpensePreset(
            id = "utilities",
            titleFa = "قبض و اینترنت",
            shortBadgeFa = "قبض و اینترنت",
            defaultAmountToman = 200_000L,
            budgetCategory = BudgetCategoryIconKey.UTILITIES
        ),
        QuickExpensePreset(
            id = "health",
            titleFa = "درمان و دارو",
            shortBadgeFa = "دارو و درمان",
            defaultAmountToman = 400_000L,
            budgetCategory = BudgetCategoryIconKey.HEALTH
        ),
        QuickExpensePreset(
            id = "shopping",
            titleFa = "پوشاک و خرید شخصی",
            shortBadgeFa = "خرید شخصی",
            defaultAmountToman = 650_000L,
            budgetCategory = BudgetCategoryIconKey.SHOPPING
        )
    )

    /**
     * Automatically infers the most appropriate [BudgetCategoryIconKey] from an expense title.
     */
    fun inferBudgetCategoryIconKey(title: String): BudgetCategoryIconKey {
        val normalized = title.trim()
        if (normalized.isEmpty()) return BudgetCategoryIconKey.FOOD

        QUICK_EXPENSE_PRESETS.firstOrNull {
            it.titleFa == normalized || it.shortBadgeFa == normalized
        }?.let { return it.budgetCategory }

        return when {
            normalized.contains("خواروبار") ||
                normalized.contains("سوپرمارکت") ||
                normalized.contains("خوراک") ||
                normalized.contains("نان") ||
                normalized.contains("میوه") ||
                normalized.contains("غذا") -> BudgetCategoryIconKey.FOOD

            normalized.contains("تاکسی") ||
                normalized.contains("اسنپ") ||
                normalized.contains("تپسی") ||
                normalized.contains("بنزین") ||
                normalized.contains("سوخت") ||
                normalized.contains("مترو") ||
                normalized.contains("حمل") ||
                normalized.contains("خودرو") -> BudgetCategoryIconKey.TRANSPORT

            normalized.contains("کافه") ||
                normalized.contains("رستوران") ||
                normalized.contains("تفریح") ||
                normalized.contains("سینما") ||
                normalized.contains("قهوه") -> BudgetCategoryIconKey.ENTERTAINMENT

            normalized.contains("قبض") ||
                normalized.contains("اینترنت") ||
                normalized.contains("برق") ||
                normalized.contains("گاز") ||
                normalized.contains("آب") ||
                normalized.contains("موبایل") ||
                normalized.contains("شارژ") -> BudgetCategoryIconKey.UTILITIES

            normalized.contains("دارو") ||
                normalized.contains("درمان") ||
                normalized.contains("پزشک") ||
                normalized.contains("دکتر") ||
                normalized.contains("آزمایش") ||
                normalized.contains("سلامت") -> BudgetCategoryIconKey.HEALTH

            normalized.contains("اجاره") ||
                normalized.contains("مسکن") ||
                normalized.contains("خانه") -> BudgetCategoryIconKey.HOUSING

            normalized.contains("کتاب") ||
                normalized.contains("آموزش") ||
                normalized.contains("کلاس") ||
                normalized.contains("دانشگاه") -> BudgetCategoryIconKey.EDUCATION

            normalized.contains("لباس") ||
                normalized.contains("پوشاک") ||
                normalized.contains("کفش") ||
                normalized.contains("خرید") -> BudgetCategoryIconKey.SHOPPING

            else -> BudgetCategoryIconKey.OTHER
        }
    }

    /**
     * Default monthly budget limit in Toman when creating a new [BudgetCategoryEntity] on the fly
     * during a home screen quick-add expense action.
     */
    fun defaultMonthlyLimitForCategory(
        iconKey: BudgetCategoryIconKey,
        expenseAmountToman: Long
    ): Long {
        val base = when (iconKey) {
            BudgetCategoryIconKey.HOUSING -> 18_000_000L
            BudgetCategoryIconKey.FOOD -> 10_000_000L
            BudgetCategoryIconKey.TRANSPORT -> 4_000_000L
            BudgetCategoryIconKey.UTILITIES -> 2_500_000L
            BudgetCategoryIconKey.HEALTH -> 4_000_000L
            BudgetCategoryIconKey.SHOPPING -> 6_000_000L
            BudgetCategoryIconKey.ENTERTAINMENT -> 3_500_000L
            BudgetCategoryIconKey.EDUCATION -> 4_000_000L
            BudgetCategoryIconKey.OTHER -> 4_000_000L
        }
        return base.coerceAtLeast(expenseAmountToman.coerceAtLeast(1L) * 2L)
    }

    /**
     * Computes an updated or newly created [BudgetCategoryEntity] for the current Jalali year-month
     * when a quick expense is recorded from the Home Screen Quick-Add Button.
     */
    fun buildUpdatedOrNewBudgetCategoryForQuickExpense(
        existingCategories: List<BudgetCategoryEntity>,
        title: String,
        amountToman: Long,
        selectedIconKey: BudgetCategoryIconKey = inferBudgetCategoryIconKey(title),
        dateJalali: String = JalaliCalendarEngine.todayJalali()
    ): BudgetCategoryEntity {
        val safeAmount = amountToman.coerceAtLeast(1L)
        val parsedDate = JalaliCalendarEngine.parseJalali(dateJalali)
        val yearMonthKey = "%04d/%02d".format(Locale.US, parsedDate.year, parsedDate.month)
        val monthCategories = existingCategories.filter { it.yearMonthJalali.trim() == yearMonthKey }

        val matchingExisting = monthCategories.firstOrNull {
            it.iconKeyEnum == selectedIconKey
        } ?: monthCategories.firstOrNull {
            it.name.contains(selectedIconKey.defaultNameFa) || selectedIconKey.defaultNameFa.contains(it.name)
        }

        val cleanTitle = title.trim().ifBlank { selectedIconKey.defaultNameFa }
        val logLine = "ثبت سریع ($dateJalali): $cleanTitle (${PersianCurrencyEngine.formatAmount(safeAmount)})"

        return if (matchingExisting != null) {
            val mergedNotes = if (matchingExisting.notes.isBlank()) {
                logLine
            } else {
                "${matchingExisting.notes}\n$logLine".takeLast(320)
            }
            matchingExisting.copy(
                actualSpentToman = (matchingExisting.actualSpentToman + safeAmount).coerceAtLeast(0L),
                notes = mergedNotes
            )
        } else {
            BudgetCategoryEntity(
                id = 0L,
                name = selectedIconKey.defaultNameFa,
                iconKey = selectedIconKey.name,
                colorHex = selectedIconKey.colorHex,
                yearMonthJalali = yearMonthKey,
                monthlyLimitToman = defaultMonthlyLimitForCategory(selectedIconKey, safeAmount),
                actualSpentToman = safeAmount,
                notes = logLine,
                createdAtJalali = dateJalali
            )
        }
    }

    /**
     * Computes the live home-screen widget summary and selects the single highest-priority
     * upcoming/overdue debt installment for 1-tap instant settlement directly on the home screen.
     */
    fun buildSnapshot(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        budgetCategories: List<BudgetCategoryEntity> = emptyList()
    ): QuickLogWidgetSnapshot {
        val parsedToday = JalaliCalendarEngine.parseJalali(todayJalali)
        val currentYearMonth = "%04d/%02d".format(Locale.US, parsedToday.year, parsedToday.month)
        val currentMonthCats = budgetCategories.filter { it.yearMonthJalali.trim() == currentYearMonth }
        val monthBudgetSpent = currentMonthCats.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
        val monthBudgetLimit = currentMonthCats.sumOf { it.monthlyLimitToman.coerceAtLeast(0L) }

        val debtObsById = obligations
            .filter { !it.categoryEnum.isReceivable }
            .associateBy { it.id }

        val unpaidDebtInstallments = installments
            .filter { inst ->
                inst.obligationId in debtObsById &&
                    inst.statusEnum != InstallmentStatus.PAID &&
                    inst.remainingToman > 0L
            }
            .sortedWith(
                compareByDescending<InstallmentEntity> {
                    it.statusEnum == InstallmentStatus.OVERDUE ||
                        JalaliCalendarEngine.diffJalaliDays(todayJalali, it.dueDateJalali) < 0
                }
                    .thenBy { it.dueDateJalali }
                    .thenBy { it.installmentNumber }
            )

        val totalRemaining = unpaidDebtInstallments.sumOf { it.remainingToman }
        val activeDebtIds = unpaidDebtInstallments.map { it.obligationId }.toSet()
        val urgentCount = unpaidDebtInstallments.count { inst ->
            val diff = JalaliCalendarEngine.diffJalaliDays(todayJalali, inst.dueDateJalali)
            inst.statusEnum == InstallmentStatus.OVERDUE || diff <= 7
        }

        val nextInst = unpaidDebtInstallments.firstOrNull()
        val nextOb = nextInst?.let { debtObsById[it.obligationId] }

        val summaryText = if (totalRemaining > 0L) {
            "مانده بدهی: ${PersianCurrencyEngine.formatAmount(totalRemaining)}"
        } else if (monthBudgetSpent > 0L) {
            "هزینه ماه جاری: ${PersianCurrencyEngine.formatAmount(monthBudgetSpent)}"
        } else {
            "بدون بدهی فعال — آماده ثبت هزینه"
        }

        return QuickLogWidgetSnapshot(
            todayJalali = todayJalali,
            totalRemainingDebtToman = totalRemaining,
            activeUnpaidDebtCount = activeDebtIds.size,
            urgentCount = urgentCount,
            nextDueInstallmentId = nextInst?.id,
            nextDueObligationTitleFa = nextOb?.title ?: "همه اقساط تسویه شده‌اند!",
            nextDueInstallmentTitleFa = nextInst?.title ?: "",
            nextDueRemainingToman = nextInst?.remainingToman ?: 0L,
            nextDueDateJalali = nextInst?.dueDateJalali ?: todayJalali,
            nextDueRelativeLabelFa = if (nextInst != null) {
                JalaliCalendarEngine.formatRelativeDueStatusFa(todayJalali, nextInst.dueDateJalali)
            } else {
                "آزادی مالی"
            },
            summaryHeaderFa = summaryText,
            currentMonthBudgetSpentToman = monthBudgetSpent,
            currentMonthBudgetLimitToman = monthBudgetLimit
        )
    }

    /**
     * Validates user inputs before committing a quick expense or debt payment from the widget.
     */
    fun validateInput(
        mode: WidgetQuickLogMode,
        title: String,
        amountToman: Long,
        selectedInstallmentId: Long?
    ): QuickLogValidationResult {
        if (amountToman <= 0L) {
            return QuickLogValidationResult.Invalid("لطفاً مبلغ معتبر و بزرگ‌تر از صفر وارد کنید.")
        }
        return when (mode) {
            WidgetQuickLogMode.EXPENSE -> {
                if (title.trim().isEmpty()) {
                    QuickLogValidationResult.Invalid("لطفاً عنوان هزینه را وارد یا انتخاب کنید.")
                } else {
                    QuickLogValidationResult.Valid
                }
            }
            WidgetQuickLogMode.DEBT_PAYMENT -> {
                if (selectedInstallmentId == null || selectedInstallmentId <= 0L) {
                    QuickLogValidationResult.Invalid("لطفاً یک قسط بدهی را برای ثبت پرداخت انتخاب کنید.")
                } else {
                    QuickLogValidationResult.Valid
                }
            }
        }
    }

    /**
     * Creates an [ObligationEntity] + [InstallmentEntity] pair for a quick expense logged from
     * the home screen widget or quick-add button.
     */
    fun createQuickExpenseBundle(
        counterpartyId: Long,
        title: String,
        amountToman: Long,
        category: ObligationCategory = ObligationCategory.PERSONAL_DEBT,
        budgetCategoryIconKey: BudgetCategoryIconKey = inferBudgetCategoryIconKey(title),
        markAsPaidImmediately: Boolean = true,
        note: String = "",
        dateJalali: String = JalaliCalendarEngine.todayJalali(),
        trackingSuffix: String = "${System.currentTimeMillis() % 10000}"
    ): QuickExpenseBundle {
        val cleanTitle = title.trim().ifBlank { "هزینه سریع" }
        val safeAmount = amountToman.coerceAtLeast(1L)

        val obligation = ObligationEntity(
            id = 0L,
            counterpartyId = counterpartyId,
            title = cleanTitle,
            category = category.name,
            scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
            principalAmountToman = safeAmount,
            profitOrFeeToman = 0L,
            downPaymentToman = 0L,
            installmentCount = 1,
            paymentInterval = PaymentInterval.MONTHLY.name,
            firstDueDateJalali = dateJalali,
            trustPriority = TrustPriority.NORMAL.name,
            trackingOrCheckCode = "WGT-$trackingSuffix",
            notes = note.trim().ifBlank { "ثبت سریع از دکمه صفحه اصلی (${budgetCategoryIconKey.defaultNameFa})" },
            createdAtJalali = dateJalali
        )

        val installment = InstallmentEntity(
            id = 0L,
            obligationId = 0L,
            installmentNumber = 1,
            title = cleanTitle,
            dueDateJalali = dateJalali,
            amountToman = safeAmount,
            paidAmountToman = if (markAsPaidImmediately) safeAmount else 0L,
            status = if (markAsPaidImmediately) InstallmentStatus.PAID.name else InstallmentStatus.PENDING.name,
            paidDateJalali = if (markAsPaidImmediately) dateJalali else "",
            trackingCode = if (markAsPaidImmediately) "WGT-EXP-$trackingSuffix" else "",
            note = note.trim().ifBlank { "ثبت‌شده با دکمه سریع صفحه اصلی ترازینو" }
        )

        return QuickExpenseBundle(
            obligation = obligation,
            installment = installment,
            budgetCategoryIconKey = budgetCategoryIconKey
        )
    }

    /**
     * Applies either a full or partial payment to an existing unpaid debt [installment].
     */
    fun applyQuickDebtPayment(
        installment: InstallmentEntity,
        paymentAmountToman: Long,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        trackingCode: String = "WGT-PAY-${System.currentTimeMillis() % 10000}"
    ): InstallmentEntity {
        val safePayment = paymentAmountToman.coerceAtLeast(0L)
        val newTotalPaid = (installment.paidAmountToman + safePayment)
            .coerceAtMost(installment.effectiveTotalToman)

        return InstallmentScheduleEngine.applyPaymentUpdate(
            installment = installment,
            paidAmountToman = newTotalPaid,
            paidDateJalali = todayJalali,
            trackingCode = trackingCode.ifBlank { installment.trackingCode },
            todayJalali = todayJalali
        )
    }
}
