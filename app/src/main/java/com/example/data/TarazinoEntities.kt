package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EntityCategory(
    val labelFa: String,
    val badgeFa: String,
    val defaultColorHex: Long
) {
    BANK("بانک‌های عامل", "بانک", 0xFF35B8AB),
    BNPL_PLATFORM("پلتفرم خرید اقساطی", "خرید اقساطی", 0xFF4DA3B8),
    INSTITUTION("صندوق قرض‌الحسنه / موسسه", "صندوق و موسسه", 0xFF689EB8),
    PERSON("اشخاص حقیقی (دوست، خانواده، صاحب‌خانه)", "شخص حقیقی", 0xFFDAB978)
}

enum class TrustPriority(
    val labelFa: String,
    val weight: Int,
    val badgeColorHex: Long
) {
    CRITICAL("حیاتی / قول شرف و چک صیادی", 3, 0xFFD96B6B),
    HIGH("اولویت بالا / خوش‌حسابی بانکی", 2, 0xFFDAB978),
    NORMAL("عادی / برنامه‌ریزی‌شده", 1, 0xFF35B8AB)
}

enum class ObligationCategory(
    val labelFa: String,
    val shortLabelFa: String,
    val isReceivable: Boolean,
    val colorHex: Long
) {
    INSTALLMENT_LOAN("وام و تسهیلات اقساطی بانکی/صندوقی", "وام اقساطی", false, 0xFF35B8AB),
    BNPL_PURCHASE("خرید اقساطی کالا و خدمات", "خرید اقساطی", false, 0xFF4DA3B8),
    PERSONAL_DEBT("بدهی و قرض دریافتی از اشخاص/موسسات", "قرض و بدهی", false, 0xFFDAB978),
    PERSONAL_RECEIVABLE("طلب و قرض داده‌شده به دیگران", "طلب از دیگران", true, 0xFF53C9BD),
    CHECK_OR_BILL("چک صیادی، اجاره‌بها یا تعهدات دوره‌ای", "چک صیادی / اجاره", false, 0xFFC99B68)
}

enum class ScheduleMode(val labelFa: String) {
    AUTO_SCHEDULE("محاسبه خودکار جدول اقساط"),
    RUNNING_LEDGER("حساب دفتری پویا و خریدهای موردی")
}

enum class PaymentInterval(
    val labelFa: String,
    val monthsStep: Int,
    val daysStep: Int
) {
    MONTHLY("ماهانه", 1, 0),
    WEEKLY("هفتگی (۷ روز)", 0, 7),
    BIWEEKLY("دوهفته‌یک‌بار (۱۴ روز)", 0, 14),
    BIMONTHLY("دوماه‌یک‌بار", 2, 0),
    QUARTERLY("فصلی (۳ ماه یک‌بار)", 3, 0)
}

enum class InstallmentStatus(val labelFa: String, val colorHex: Long) {
    PAID("پرداخت‌شده", 0xFF35B8AB),
    PARTIAL("پرداخت جزئی", 0xFF4DA3B8),
    PENDING("در انتظار پرداخت", 0xFFDAB978),
    OVERDUE("معوقه (گذشته از سررسید)", 0xFFD96B6B)
}

enum class SubRecordType(val labelFa: String) {
    CHARGE("افزودن خرید / افزایش بدهی یا اصل"),
    PAYMENT("ثبت پرداخت / کسر از مانده")
}

/**
 * Ownership / responsibility scope allowing users to instantly differentiate Personal obligations
 * from Business or Shared (family / partner) debts, or assign an arbitrary custom tag.
 */
enum class LoanOwnershipScope(
    val labelFa: String,
    val descriptionFa: String,
    val defaultColorHex: Long
) {
    PERSONAL(
        labelFa = "شخصی",
        descriptionFa = "وام‌ها و بدهی‌های شخصی و فردی",
        defaultColorHex = 0xFF10B981
    ),
    BUSINESS(
        labelFa = "کسب‌وکار",
        descriptionFa = "تسهیلات و تعهدات کاری، مغازه یا شرکت",
        defaultColorHex = 0xFF2563EB
    ),
    SHARED(
        labelFa = "مشترک",
        descriptionFa = "بدهی‌های مشترک خانوادگی یا شراکتی",
        defaultColorHex = 0xFF8B5CF6
    ),
    CUSTOM(
        labelFa = "برچسب دلخواه",
        descriptionFa = "برچسب و رنگ اختصاصی برای دسته‌بندی سریع",
        defaultColorHex = 0xFFD97706
    )
}

@Entity(tableName = "counterparties")
data class CounterpartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = EntityCategory.BANK.name,
    val avatarColorHex: Long = 0xFF35B8AB,
    val cardNumber: String = "",
    val shebaNumber: String = "",
    val phoneNumber: String = "",
    val trustPriority: String = TrustPriority.NORMAL.name,
    val description: String = "",
    val createdAtJalali: String = "1405/08/01"
) {
    val categoryEnum: EntityCategory
        get() = runCatching { EntityCategory.valueOf(category) }.getOrDefault(EntityCategory.BANK)

    val priorityEnum: TrustPriority
        get() = runCatching { TrustPriority.valueOf(trustPriority) }.getOrDefault(TrustPriority.NORMAL)
}

@Entity(tableName = "obligations")
data class ObligationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val counterpartyId: Long,
    val title: String,
    val category: String = ObligationCategory.INSTALLMENT_LOAN.name,
    val scheduleMode: String = ScheduleMode.AUTO_SCHEDULE.name,
    val principalAmountToman: Long,
    val profitOrFeeToman: Long = 0L,
    val downPaymentToman: Long = 0L,
    val installmentCount: Int = 12,
    val paymentInterval: String = PaymentInterval.MONTHLY.name,
    val firstDueDateJalali: String,
    val trustPriority: String = TrustPriority.NORMAL.name,
    val trackingOrCheckCode: String = "",
    val notes: String = "",
    val createdAtJalali: String = "1405/08/01",
    val customCategoryId: Long? = null,
    val ownershipScope: String = LoanOwnershipScope.PERSONAL.name,
    val customTagLabel: String = "",
    val customTagColorHex: Long = 0L
) {
    val categoryEnum: ObligationCategory
        get() = runCatching { ObligationCategory.valueOf(category) }.getOrDefault(ObligationCategory.INSTALLMENT_LOAN)

    val scheduleModeEnum: ScheduleMode
        get() = runCatching { ScheduleMode.valueOf(scheduleMode) }.getOrDefault(ScheduleMode.AUTO_SCHEDULE)

    val intervalEnum: PaymentInterval
        get() = runCatching { PaymentInterval.valueOf(paymentInterval) }.getOrDefault(PaymentInterval.MONTHLY)

    val priorityEnum: TrustPriority
        get() = runCatching { TrustPriority.valueOf(trustPriority) }.getOrDefault(TrustPriority.NORMAL)

    val ownershipScopeEnum: LoanOwnershipScope
        get() = runCatching { LoanOwnershipScope.valueOf(ownershipScope) }.getOrDefault(LoanOwnershipScope.PERSONAL)

    val netPayableToman: Long
        get() = (principalAmountToman + profitOrFeeToman - downPaymentToman).coerceAtLeast(0L)
}

@Entity(tableName = "installments")
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val installmentNumber: Int,
    val title: String,
    val dueDateJalali: String,
    val amountToman: Long,
    val paidAmountToman: Long = 0L,
    val lateFeeToman: Long = 0L,
    val discountToman: Long = 0L,
    val status: String = InstallmentStatus.PENDING.name,
    val paidDateJalali: String = "",
    val trackingCode: String = "",
    val snoozedUntilJalali: String = "",
    val note: String = "",
    val receiptAttachmentUri: String = "",
    val receiptAttachmentLabel: String = ""
) {
    val statusEnum: InstallmentStatus
        get() = runCatching { InstallmentStatus.valueOf(status) }.getOrDefault(InstallmentStatus.PENDING)

    val effectiveTotalToman: Long
        get() = (amountToman + lateFeeToman - discountToman).coerceAtLeast(0L)

    val remainingToman: Long
        get() = (effectiveTotalToman - paidAmountToman).coerceAtLeast(0L)
}

@Entity(tableName = "ledger_sub_records")
data class LedgerSubRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val title: String,
    val dateJalali: String,
    val amountToman: Long,
    val recordType: String = SubRecordType.CHARGE.name,
    val receiptCode: String = "",
    val note: String = ""
) {
    val recordTypeEnum: SubRecordType
        get() = runCatching { SubRecordType.valueOf(recordType) }.getOrDefault(SubRecordType.CHARGE)
}

enum class EventType(
    val labelFa: String,
    val badgeFa: String,
    val colorHex: Long
) {
    LOAN_DUE_DATE("سررسید وام و قسط", "سررسید وام", 0xFFDAB978),
    RECURRING_BILL("قبض و اشتراک ماهانه", "قبض و اشتراک", 0xFF9F7AEA),
    PAYMENT_MILESTONE("نقطه عطف پرداخت", "نقطه عطف", 0xFF35B8AB),
    CHECK_MATURITY("سررسید چک صیادی", "چک صیادی", 0xFFD96B6B),
    REMINDER("یادآور مالی", "یادآور", 0xFF4DA3B8)
}

/**
 * Room entity persisted in the `events` table storing loan due dates, payment milestones,
 * Sayadi check maturities, and custom financial calendar reminders using canonical Persian
 * Solar Hijri (Jalali) dates (`YYYY/MM/DD`).
 */
@Entity(
    tableName = "events",
    indices = [
        Index(value = ["dateJalali"]),
        Index(value = ["obligationId"]),
        Index(value = ["installmentId"])
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val eventType: String = EventType.LOAN_DUE_DATE.name,
    val dateJalali: String,
    val amountToman: Long = 0L,
    val isCompleted: Boolean = false,
    val obligationId: Long? = null,
    val installmentId: Long? = null,
    val counterpartyName: String = "",
    val notes: String = "",
    val createdAtJalali: String = ""
) {
    val eventTypeEnum: EventType
        get() = runCatching { EventType.valueOf(eventType) }.getOrDefault(EventType.LOAN_DUE_DATE)
}

/**
 * Room SQL aggregation projection summarizing monthly expense trends from persisted
 * `events` rows (payment milestones, loan due dates, and Sayadi check maturities).
 */
data class MonthlyMilestoneExpenseAggregate(
    val yearMonth: String,
    val totalAmountToman: Long,
    val completedAmountToman: Long,
    val pendingAmountToman: Long,
    val milestoneAmountToman: Long,
    val loanDueAmountToman: Long,
    val checkAmountToman: Long,
    val totalEventCount: Int,
    val milestoneCount: Int,
    val completedCount: Int
)

enum class BudgetCategoryIconKey(
    val defaultNameFa: String,
    val colorHex: Long
) {
    HOUSING("مسکن و اجاره", 0xFF35B8AB),
    FOOD("خوراک و سوپرمارکت", 0xFFDAB978),
    TRANSPORT("حمل‌ونقل و سوخت", 0xFF4DA3B8),
    UTILITIES("قبوض و اینترنت", 0xFF689EB8),
    HEALTH("سلامت و درمان", 0xFFE07A86),
    ENTERTAINMENT("تفریح و رستوران", 0xFFA794E8),
    EDUCATION("آموزش و کتاب", 0xFF53C9BD),
    SHOPPING("پوشاک و خرید", 0xFFC99B68),
    OTHER("سایر هزینه‌ها", 0xFF7B93A4)
}

/**
 * Room entity persisted in `budget_categories` storing user-defined monthly budget categories
 * (e.g., housing, food, transport) and actual tracked spending for each Jalali year-month (`YYYY/MM`).
 */
@Entity(
    tableName = "budget_categories",
    indices = [Index(value = ["yearMonthJalali"])]
)
data class BudgetCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = BudgetCategoryIconKey.OTHER.name,
    val colorHex: Long = BudgetCategoryIconKey.OTHER.colorHex,
    val yearMonthJalali: String,
    val monthlyLimitToman: Long,
    val actualSpentToman: Long = 0L,
    val notes: String = "",
    val createdAtJalali: String = ""
) {
    val iconKeyEnum: BudgetCategoryIconKey
        get() = runCatching { BudgetCategoryIconKey.valueOf(iconKey) }
            .getOrDefault(BudgetCategoryIconKey.OTHER)
}

enum class SavingsGoalCategory(
    val labelFa: String,
    val colorHex: Long
) {
    EMERGENCY_FUND("صندوق اضطراری", 0xFF35B8AB),
    HOME_DEPOSIT("ودیعه و مسکن", 0xFFDAB978),
    TRAVEL("سفر و تعطیلات", 0xFF4DA3B8),
    VEHICLE("خودرو و وسیله نقلیه", 0xFF689EB8),
    EDUCATION("آموزش و مهارت", 0xFF53C9BD),
    GOLD_INVESTMENT("طلا و سرمایه‌گذاری", 0xFFE8C67D),
    CUSTOM("هدف اختصاصی", 0xFFA794E8)
}

/**
 * Room entity persisted in `savings_goals` storing custom user-defined savings goals
 * with target amounts, current progress, planned monthly budget contributions, and
 * optional linkage to a monthly [BudgetCategoryEntity].
 */
@Entity(
    tableName = "savings_goals",
    indices = [
        Index(value = ["linkedBudgetCategoryId"]),
        Index(value = ["targetDateJalali"])
    ]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = SavingsGoalCategory.CUSTOM.name,
    val colorHex: Long = SavingsGoalCategory.CUSTOM.colorHex,
    val targetAmountToman: Long,
    val savedAmountToman: Long = 0L,
    val monthlyContributionTargetToman: Long = 0L,
    val targetDateJalali: String = "",
    val linkedBudgetCategoryId: Long? = null,
    val notes: String = "",
    val createdAtJalali: String = ""
) {
    val categoryEnum: SavingsGoalCategory
        get() = runCatching { SavingsGoalCategory.valueOf(category) }
            .getOrDefault(SavingsGoalCategory.CUSTOM)
}

enum class RecurringBillCategory(
    val labelFa: String,
    val shortBadgeFa: String,
    val colorHex: Long,
    val defaultBudgetIconKey: BudgetCategoryIconKey
) {
    RENT_HOUSING("اجاره مسکن و خوابگاه", "اجاره مسکن", 0xFF35B8AB, BudgetCategoryIconKey.HOUSING),
    SUBSCRIPTION("اشتراک‌ها و پلتفرم‌ها", "اشتراک ماهانه", 0xFFA794E8, BudgetCategoryIconKey.ENTERTAINMENT),
    UTILITIES_INTERNET("قبوض ثابت، اینترنت و موبایل", "قبوض و اینترنت", 0xFF4DA3B8, BudgetCategoryIconKey.UTILITIES),
    BUILDING_HOA("شارژ ساختمان و خدمات", "شارژ ساختمان", 0xFFDAB978, BudgetCategoryIconKey.HOUSING),
    INSURANCE_EDUCATION("بیمه، شهریه و باشگاه", "بیمه و شهریه", 0xFF53C9BD, BudgetCategoryIconKey.EDUCATION),
    OTHER_BILL("سایر تعهدات ثابت ماهانه", "تعهد ثابت", 0xFF7B93A4, BudgetCategoryIconKey.OTHER)
}

enum class RecurringBillingCycle(
    val labelFa: String,
    val divisorMonths: Int
) {
    MONTHLY("ماهانه", 1),
    QUARTERLY("فصلی (هر ۳ ماه)", 3),
    YEARLY("سالانه (تقسیم بر ۱۲ ماه)", 12)
}

/**
 * Room entity persisted in `recurring_bills` storing recurring monthly bills (rent, subscriptions,
 * fixed utilities, HOA charges, insurance) that automatically subtract from the projected monthly budget.
 */
@Entity(
    tableName = "recurring_bills",
    indices = [
        Index(value = ["category"]),
        Index(value = ["dueDayOfMonth"])
    ]
)
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = RecurringBillCategory.RENT_HOUSING.name,
    val amountToman: Long,
    val billingCycle: String = RecurringBillingCycle.MONTHLY.name,
    val dueDayOfMonth: Int = 1,
    val isActive: Boolean = true,
    val autoDeductFromBudget: Boolean = true,
    val lastPaidYearMonthJalali: String = "",
    val notes: String = "",
    val createdAtJalali: String = ""
) {
    val categoryEnum: RecurringBillCategory
        get() = runCatching { RecurringBillCategory.valueOf(category) }
            .getOrDefault(RecurringBillCategory.OTHER_BILL)

    val billingCycleEnum: RecurringBillingCycle
        get() = runCatching { RecurringBillingCycle.valueOf(billingCycle) }
            .getOrDefault(RecurringBillingCycle.MONTHLY)

    val monthlyEquivalentToman: Long
        get() {
            val divisor = billingCycleEnum.divisorMonths.coerceAtLeast(1)
            return ((amountToman.coerceAtLeast(0L) + divisor - 1) / divisor)
        }
}

/**
 * Room entity persisted in `debt_payoff_goals` allowing users to set a custom target payoff date
 * and optional monthly payoff commitment for clearing any specific debt obligation.
 */
@Entity(
    tableName = "debt_payoff_goals",
    indices = [
        Index(value = ["obligationId"], unique = true),
        Index(value = ["targetPayoffDateJalali"])
    ]
)
data class DebtPayoffGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val targetPayoffDateJalali: String,
    val monthlyCommitmentToman: Long = 0L,
    val note: String = "",
    val createdAtJalali: String = "",
    val updatedAtJalali: String = ""
)

/**
 * Room entity persisted in `net_worth_snapshots` storing monthly historical asset and extra
 * liability snapshots so the Net Worth tracker can chart Assets vs. Liabilities over time
 * alongside live Room obligations, installments, receivables, and savings goals.
 */
@Entity(
    tableName = "net_worth_snapshots",
    indices = [
        Index(value = ["yearMonthJalali"], unique = true)
    ]
)
data class NetWorthSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonthJalali: String,
    val cashAndBankToman: Long = 0L,
    val investmentsAndGoldToman: Long = 0L,
    val propertyAndOtherAssetsToman: Long = 0L,
    val extraLiabilitiesToman: Long = 0L,
    val note: String = "",
    val recordedAtJalali: String = ""
) {
    val manualAssetsTotalToman: Long
        get() = (cashAndBankToman + investmentsAndGoldToman + propertyAndOtherAssetsToman).coerceAtLeast(0L)
}

enum class LoanCategoryIconKey(val labelFa: String) {
    MORTGAGE("مسکن و رهن"),
    PERSONAL_LOAN("وام شخصی"),
    CREDIT_CARD("کارت اعتباری"),
    AUTO_LOAN("خودرو"),
    BNPL("خرید اقساطی"),
    QARZ_HASANEH("قرض‌الحسنه"),
    EDUCATION("تحصیلی"),
    BUSINESS("کسب‌وکار"),
    MEDICAL("درمان"),
    CUSTOM("برچسب سفارشی")
}

/**
 * Room entity persisted in `loan_categories` storing user-defined custom loan/installment
 * categories and color labels (as well as user customizations to built-in starter categories
 * such as Mortgage, Personal Loan, Credit Card, Auto Loan, BNPL, and Interest-Free Loan).
 */
@Entity(
    tableName = "loan_categories",
    indices = [
        Index(value = ["sortOrder"])
    ]
)
data class LoanCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val iconKey: String = LoanCategoryIconKey.CUSTOM.name,
    val baseObligationCategory: String = ObligationCategory.INSTALLMENT_LOAN.name,
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 100
) {
    val iconKeyEnum: LoanCategoryIconKey
        get() = runCatching { LoanCategoryIconKey.valueOf(iconKey) }
            .getOrDefault(LoanCategoryIconKey.CUSTOM)

    val baseCategoryEnum: ObligationCategory
        get() = runCatching { ObligationCategory.valueOf(baseObligationCategory) }
            .getOrDefault(ObligationCategory.INSTALLMENT_LOAN)
}
