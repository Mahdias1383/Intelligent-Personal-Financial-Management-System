package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.JalaliDate
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import kotlin.math.ceil

/**
 * Key lifecycle & due milestones tracked across all active loans on the Jalali calendar.
 */
enum class LoanDueMilestoneType(
    val labelFa: String,
    val shortBadgeFa: String,
    val isMajor: Boolean
) {
    FINAL_PAYOFF("تسویه نهایی وام", "تسویه نهایی", true),
    CUSTOM_GOAL_TARGET("هدف تاریخ تسویه", "هدف تسویه", true),
    HALFWAY_PAYOFF("نیمه‌راه تسویه (۵۰٪)", "نیمه‌راه ۵۰٪", true),
    SEVENTY_FIVE_PERCENT("پیشرفت ۷۵٪ تسویه", "۷۵٪ تسویه", false),
    FIRST_PAYMENT("شروع اقساط وام", "قسط اول", false)
}

/**
 * Filter option representing a single active loan in the calendar filter bar.
 */
data class ActiveLoanCalendarOption(
    val obligationId: Long,
    val title: String,
    val category: LoanCategoryEntity,
    val unpaidCount: Int,
    val remainingToman: Long
)

/**
 * A single scheduled loan payment occurring on a specific Jalali calendar date.
 */
data class ScheduledLoanPaymentItem(
    val installment: InstallmentEntity,
    val obligation: ObligationEntity,
    val counterpartyName: String,
    val category: LoanCategoryEntity,
    val dueDateJalali: String,
    val amountToman: Long,
    val isPaid: Boolean,
    val isOverdue: Boolean,
    val isDueToday: Boolean,
    val daysFromToday: Int,
    val installmentNumber: Int,
    val totalInstallmentsCount: Int,
    val milestoneType: LoanDueMilestoneType?
)

/**
 * A highlighted due milestone across an active loan (e.g., 50% Halfway, Final Payoff, Target Goal).
 */
data class LoanDueMilestoneItem(
    val id: String,
    val obligationId: Long,
    val obligationTitle: String,
    val counterpartyName: String,
    val category: LoanCategoryEntity,
    val dateJalali: String,
    val year: Int,
    val month: Int,
    val day: Int,
    val milestoneType: LoanDueMilestoneType,
    val amountToman: Long,
    val isAchieved: Boolean,
    val daysFromToday: Int,
    val subtitleFa: String
)

/**
 * Data for a single day cell inside a Jalali month grid (1..29/30/31).
 */
data class JalaliLoanCalendarDayCell(
    val dayOfMonth: Int,
    val dateJalali: String,
    val weekdayIndex: Int, // 0 = شنبه .. 6 = جمعه
    val isToday: Boolean,
    val isFriday: Boolean,
    val payments: List<ScheduledLoanPaymentItem>,
    val milestones: List<LoanDueMilestoneItem>,
    val totalDueToman: Long,
    val unpaidDueToman: Long,
    val hasOverdue: Boolean,
    val hasUnpaidUpcoming: Boolean,
    val allPaidOnDay: Boolean,
    val hasMajorMilestone: Boolean,
    val accentColorHexes: List<Long>
) {
    val hasAnyActivity: Boolean
        get() = payments.isNotEmpty() || milestones.isNotEmpty()
}

/**
 * Complete view model for rendering a visual Jalali calendar month highlighting all scheduled
 * payment dates and due milestones across active loans.
 */
data class JalaliActiveLoansMonthCalendar(
    val year: Int,
    val month: Int,
    val monthTitleFa: String,
    val monthLength: Int,
    val firstDayWeekdayOffset: Int,
    val todayJalali: String,
    val days: List<JalaliLoanCalendarDayCell>,
    val activeLoansCount: Int,
    val activeLoanFilterOptions: List<ActiveLoanCalendarOption>,
    val monthScheduledPaymentsCount: Int,
    val monthUnpaidPaymentsCount: Int,
    val monthOverduePaymentsCount: Int,
    val monthTotalDueToman: Long,
    val monthUnpaidDueToman: Long,
    val monthMilestones: List<LoanDueMilestoneItem>,
    val allUpcomingMilestones: List<LoanDueMilestoneItem>,
    val nextMilestoneJumpTarget: LoanDueMilestoneItem?
)

/**
 * Pure JVM engine building the visual Jalali calendar model for scheduled payment dates
 * and due milestones across all active loans.
 */
object JalaliActiveLoansCalendarEngine {

    /**
     * Builds the complete visual Jalali calendar data for ([year], [month]).
     *
     * @param filterObligationId Optional active loan ID to focus the calendar on a single loan.
     * @param filterCategoryId Optional custom loan category ID to filter active loans by color label.
     */
    fun buildMonthCalendar(
        year: Int,
        month: Int,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        loanCategories: List<LoanCategoryEntity> = LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES,
        debtPayoffGoals: List<DebtPayoffGoalEntity> = emptyList(),
        filterObligationId: Long? = null,
        filterCategoryId: Long? = null,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): JalaliActiveLoansMonthCalendar {
        val (normYear, normMonth) = JalaliCalendarEngine.shiftJalaliYearMonth(year, month, 0)
        val monthLength = JalaliCalendarEngine.getJalaliMonthLength(normYear, normMonth)
        val firstDayDate = JalaliDate(normYear, normMonth, 1)
        val firstDayOffset = JalaliCalendarEngine.getPersianWeekdayIndex(firstDayDate)
        val normToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)

        val cpMap = counterparties.associateBy { it.id }
        val instByOb = installments.groupBy { it.obligationId }
        val goalsByOb = debtPayoffGoals.associateBy { it.obligationId }

        // Identify all active non-receivable loans (obligations with >= 1 unpaid installment)
        val allActiveDebtObligations = obligations.filter { ob ->
            if (ob.categoryEnum.isReceivable) return@filter false
            val obInsts = instByOb[ob.id].orEmpty()
            obInsts.any { it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L }
        }

        val activeOptions = allActiveDebtObligations.map { ob ->
            val obInsts = instByOb[ob.id].orEmpty()
            val cat = LoanCustomCategoryEngine.resolveCategoryForObligation(ob, loanCategories)
            ActiveLoanCalendarOption(
                obligationId = ob.id,
                title = ob.title,
                category = cat,
                unpaidCount = obInsts.count { it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L },
                remainingToman = obInsts.sumOf { it.remainingToman }
            )
        }.sortedByDescending { it.remainingToman }

        val scopedActiveLoans = allActiveDebtObligations.filter { ob ->
            val matchesLoan = filterObligationId == null || ob.id == filterObligationId
            val matchesCategory = filterCategoryId == null ||
                LoanCustomCategoryEngine.resolveCategoryForObligation(ob, loanCategories).id == filterCategoryId
            matchesLoan && matchesCategory
        }

        val allPayments = mutableListOf<ScheduledLoanPaymentItem>()
        val allMilestones = mutableListOf<LoanDueMilestoneItem>()

        scopedActiveLoans.forEach { ob ->
            val sortedInsts = instByOb[ob.id]
                .orEmpty()
                .sortedWith(compareBy<InstallmentEntity> { JalaliCalendarEngine.normalizeJalaliDate(it.dueDateJalali) }.thenBy { it.installmentNumber })
            if (sortedInsts.isEmpty()) return@forEach

            val cpName = cpMap[ob.counterpartyId]?.name ?: "طرف‌حساب"
            val category = LoanCustomCategoryEngine.resolveCategoryForObligation(ob, loanCategories)
            val totalCount = sortedInsts.size
            val halfwayIndex = if (totalCount >= 4) (ceil(totalCount / 2.0).toInt() - 1).coerceIn(1, totalCount - 2) else -1
            val seventyFiveIndex = if (totalCount >= 8) (ceil(totalCount * 0.75).toInt() - 1).coerceIn(halfwayIndex + 1, totalCount - 2) else -1
            val lastIndex = totalCount - 1

            sortedInsts.forEachIndexed { idx, inst ->
                val canonicalDue = JalaliCalendarEngine.normalizeJalaliDate(inst.dueDateJalali)
                val parsedDue = JalaliCalendarEngine.parseJalali(canonicalDue)
                val diffDays = JalaliCalendarEngine.diffJalaliDays(normToday, canonicalDue)
                val isPaid = inst.statusEnum == InstallmentStatus.PAID || inst.remainingToman <= 0L
                val isOverdue = !isPaid && (inst.statusEnum == InstallmentStatus.OVERDUE || diffDays < 0)
                val isDueToday = !isPaid && diffDays == 0

                val milestoneType = when (idx) {
                    lastIndex -> LoanDueMilestoneType.FINAL_PAYOFF
                    halfwayIndex -> LoanDueMilestoneType.HALFWAY_PAYOFF
                    seventyFiveIndex -> LoanDueMilestoneType.SEVENTY_FIVE_PERCENT
                    0 -> if (totalCount > 1) LoanDueMilestoneType.FIRST_PAYMENT else LoanDueMilestoneType.FINAL_PAYOFF
                    else -> null
                }

                allPayments.add(
                    ScheduledLoanPaymentItem(
                        installment = inst,
                        obligation = ob,
                        counterpartyName = cpName,
                        category = category,
                        dueDateJalali = canonicalDue,
                        amountToman = if (isPaid) inst.effectiveTotalToman else inst.remainingToman,
                        isPaid = isPaid,
                        isOverdue = isOverdue,
                        isDueToday = isDueToday,
                        daysFromToday = diffDays,
                        installmentNumber = inst.installmentNumber,
                        totalInstallmentsCount = totalCount,
                        milestoneType = milestoneType
                    )
                )

                if (milestoneType != null) {
                    val instNumFa = PersianCurrencyEngine.toPersianDigits(inst.installmentNumber.toString())
                    val totalFa = PersianCurrencyEngine.toPersianDigits(totalCount.toString())
                    allMilestones.add(
                        LoanDueMilestoneItem(
                            id = "ms_${ob.id}_${milestoneType.name}_${inst.id}",
                            obligationId = ob.id,
                            obligationTitle = ob.title,
                            counterpartyName = cpName,
                            category = category,
                            dateJalali = canonicalDue,
                            year = parsedDue.year,
                            month = parsedDue.month,
                            day = parsedDue.day,
                            milestoneType = milestoneType,
                            amountToman = if (isPaid) inst.effectiveTotalToman else inst.remainingToman,
                            isAchieved = isPaid,
                            daysFromToday = diffDays,
                            subtitleFa = "${milestoneType.labelFa} • قسط $instNumFa از $totalFa"
                        )
                    )
                }
            }

            // Also include any user-configured DebtPayoffGoal target date as a milestone
            goalsByOb[ob.id]?.let { goal ->
                if (goal.targetPayoffDateJalali.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(goal.targetPayoffDateJalali)) {
                    val canonicalGoalDate = JalaliCalendarEngine.normalizeJalaliDate(goal.targetPayoffDateJalali)
                    val parsedGoal = JalaliCalendarEngine.parseJalali(canonicalGoalDate)
                    val diffDays = JalaliCalendarEngine.diffJalaliDays(normToday, canonicalGoalDate)
                    val remTotal = sortedInsts.sumOf { it.remainingToman }
                    allMilestones.add(
                        LoanDueMilestoneItem(
                            id = "ms_goal_${ob.id}_${goal.id}",
                            obligationId = ob.id,
                            obligationTitle = ob.title,
                            counterpartyName = cpName,
                            category = category,
                            dateJalali = canonicalGoalDate,
                            year = parsedGoal.year,
                            month = parsedGoal.month,
                            day = parsedGoal.day,
                            milestoneType = LoanDueMilestoneType.CUSTOM_GOAL_TARGET,
                            amountToman = remTotal,
                            isAchieved = remTotal <= 0L,
                            daysFromToday = diffDays,
                            subtitleFa = "هدف شخصی تسویه کامل این وام"
                        )
                    )
                }
            }
        }

        val paymentsByDate = allPayments.groupBy { it.dueDateJalali }
        val milestonesByDate = allMilestones.groupBy { it.dateJalali }

        val dayCells = (1..monthLength).map { day ->
            val jalaliDate = JalaliDate(normYear, normMonth, day)
            val dateStr = jalaliDate.formatCanonical()
            val weekdayIdx = JalaliCalendarEngine.getPersianWeekdayIndex(jalaliDate)
            val dayPayments = paymentsByDate[dateStr].orEmpty()
                .sortedWith(compareBy<ScheduledLoanPaymentItem> { it.isPaid }.thenByDescending { it.amountToman })
            val dayMilestones = milestonesByDate[dateStr].orEmpty()
                .sortedBy { it.milestoneType.ordinal }

            val totalDue = dayPayments.sumOf { it.amountToman }
            val unpaidDue = dayPayments.filter { !it.isPaid }.sumOf { it.amountToman }
            val hasOverdue = dayPayments.any { it.isOverdue }
            val hasUnpaidUpcoming = dayPayments.any { !it.isPaid && !it.isOverdue }
            val allPaid = dayPayments.isNotEmpty() && dayPayments.all { it.isPaid }
            val hasMajorMilestone = dayMilestones.any { it.milestoneType.isMajor }

            val distinctColors = (dayPayments.map { it.category.colorHex } + dayMilestones.map { it.category.colorHex })
                .distinct()
                .take(3)

            JalaliLoanCalendarDayCell(
                dayOfMonth = day,
                dateJalali = dateStr,
                weekdayIndex = weekdayIdx,
                isToday = dateStr == normToday,
                isFriday = weekdayIdx == 6,
                payments = dayPayments,
                milestones = dayMilestones,
                totalDueToman = totalDue,
                unpaidDueToman = unpaidDue,
                hasOverdue = hasOverdue,
                hasUnpaidUpcoming = hasUnpaidUpcoming,
                allPaidOnDay = allPaid,
                hasMajorMilestone = hasMajorMilestone,
                accentColorHexes = distinctColors
            )
        }

        val monthPayments = dayCells.flatMap { it.payments }
        val monthMilestones = dayCells.flatMap { it.milestones }
            .sortedWith(compareBy<LoanDueMilestoneItem> { it.dateJalali }.thenBy { it.milestoneType.ordinal })

        val upcomingMilestones = allMilestones
            .filter { !it.isAchieved && it.milestoneType.isMajor }
            .sortedWith(compareBy<LoanDueMilestoneItem> { it.dateJalali }.thenBy { it.milestoneType.ordinal })

        val nextTarget = upcomingMilestones.firstOrNull { it.daysFromToday >= 0 }
            ?: upcomingMilestones.firstOrNull()

        return JalaliActiveLoansMonthCalendar(
            year = normYear,
            month = normMonth,
            monthTitleFa = JalaliCalendarEngine.formatJalaliMonthYear(normYear, normMonth),
            monthLength = monthLength,
            firstDayWeekdayOffset = firstDayOffset,
            todayJalali = normToday,
            days = dayCells,
            activeLoansCount = scopedActiveLoans.size,
            activeLoanFilterOptions = activeOptions,
            monthScheduledPaymentsCount = monthPayments.size,
            monthUnpaidPaymentsCount = monthPayments.count { !it.isPaid },
            monthOverduePaymentsCount = monthPayments.count { it.isOverdue },
            monthTotalDueToman = monthPayments.sumOf { it.amountToman },
            monthUnpaidDueToman = monthPayments.filter { !it.isPaid }.sumOf { it.amountToman },
            monthMilestones = monthMilestones,
            allUpcomingMilestones = upcomingMilestones,
            nextMilestoneJumpTarget = nextTarget
        )
    }
}
