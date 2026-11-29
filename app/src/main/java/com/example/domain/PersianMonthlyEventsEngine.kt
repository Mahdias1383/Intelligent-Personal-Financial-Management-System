package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.core.JalaliDate
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity

/**
 * Filter chips supported by the Persian monthly events calendar view.
 */
enum class MonthlyEventFilter(val labelFa: String) {
    ALL("همه رویدادها"),
    LOAN_DUE_DATE("سررسید وام"),
    PAYMENT_MILESTONE("نقاط عطف"),
    CHECK_AND_REMINDER("چک و یادآور"),
    COMPLETED("تکمیل‌شده")
}

/**
 * Unified calendar display model merging persisted Room [EventEntity] rows with any legacy
 * [InstallmentEntity] due dates that are not yet mirrored in the `events` table.
 */
data class MonthlyCalendarEventItem(
    val stableKey: String,
    val persistedEventId: Long?,
    val linkedInstallment: InstallmentEntity?,
    val title: String,
    val eventType: EventType,
    val dateJalali: String,
    val dayOfMonth: Int,
    val amountToman: Long,
    val isCompleted: Boolean,
    val isOverdue: Boolean,
    val counterpartyName: String,
    val notes: String,
    val relativeStatusFa: String
)

/**
 * Single day cell inside a 7-column Persian (Shamsi) monthly calendar grid.
 */
data class PersianCalendarDayCell(
    val dayOfMonth: Int,
    val dateJalali: String,
    val weekdayIndex: Int,
    val isToday: Boolean,
    val isFriday: Boolean,
    val events: List<MonthlyCalendarEventItem>,
    val loanDueCount: Int,
    val milestoneCount: Int,
    val checkOrReminderCount: Int,
    val completedCount: Int,
    val totalAmountToman: Long
) {
    val totalEvents: Int get() = events.size
    val hasEvents: Boolean get() = events.isNotEmpty()
    val hasOverdueEvent: Boolean get() = events.any { it.isOverdue && !it.isCompleted }
}

/**
 * Complete monthly projection for a single Persian (Jalali) year & month.
 */
data class PersianMonthlyCalendarModel(
    val year: Int,
    val month: Int,
    val monthTitleFa: String,
    val seasonNameFa: String,
    val daysInMonth: Int,
    val isLeapYear: Boolean,
    val leadingEmptySlots: Int,
    val cells: List<PersianCalendarDayCell>,
    val allMonthEvents: List<MonthlyCalendarEventItem>,
    val loanDueCount: Int,
    val milestoneCount: Int,
    val completedCount: Int,
    val pendingCount: Int,
    val totalMonthAmountToman: Long
)

/**
 * Pure domain engine powering the Compose Persian Monthly Events View.
 * Strictly follows Iranian Solar Hijri (Jalali) month lengths (31/30/29 or 30 in leap years)
 * and Saturday-first (`شنبه`..`جمعه`) weekday alignment.
 */
object PersianMonthlyEventsEngine {

    fun buildMonthModel(
        year: Int,
        month: Int,
        events: List<EventEntity>,
        installments: List<InstallmentEntity> = emptyList(),
        obligations: List<ObligationEntity> = emptyList(),
        counterparties: List<CounterpartyEntity> = emptyList(),
        filter: MonthlyEventFilter = MonthlyEventFilter.ALL,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): PersianMonthlyCalendarModel {
        val (normYear, normMonth) = JalaliCalendarEngine.shiftJalaliYearMonth(year, month, 0)
        val daysInMonth = JalaliCalendarEngine.getJalaliMonthLength(normYear, normMonth)
        val isLeapYear = JalaliCalendarEngine.isJalaliLeapYear(normYear)
        val firstDayDate = JalaliDate(normYear, normMonth, 1)
        val leadingEmptySlots = JalaliCalendarEngine.getPersianWeekdayIndex(firstDayDate)
        val normalizedToday = JalaliCalendarEngine.normalizeJalaliDate(todayJalali)

        val obligationById = obligations.associateBy { it.id }
        val counterpartyById = counterparties.associateBy { it.id }
        val installmentById = installments.associateBy { it.id }

        val mergedItems = mutableListOf<MonthlyCalendarEventItem>()
        val coveredInstallmentIds = HashSet<Long>()

        // 1. Persisted Room `events` rows for this Jalali month
        for (ev in events) {
            val parsed = JalaliCalendarEngine.parseJalali(ev.dateJalali)
            if (parsed.year != normYear || parsed.month != normMonth) continue
            val canonicalDate = parsed.formatCanonical()
            val linkedInst = ev.installmentId?.let { installmentById[it] }
            if (ev.installmentId != null) {
                coveredInstallmentIds.add(ev.installmentId)
            }
            val effectiveCompleted = ev.isCompleted || linkedInst?.statusEnum == InstallmentStatus.PAID
            val diffDays = JalaliCalendarEngine.diffJalaliDays(normalizedToday, canonicalDate)
            val isOverdue = !effectiveCompleted && diffDays < 0
            mergedItems.add(
                MonthlyCalendarEventItem(
                    stableKey = "event_${ev.id}",
                    persistedEventId = ev.id,
                    linkedInstallment = linkedInst,
                    title = ev.title,
                    eventType = ev.eventTypeEnum,
                    dateJalali = canonicalDate,
                    dayOfMonth = parsed.day,
                    amountToman = ev.amountToman,
                    isCompleted = effectiveCompleted,
                    isOverdue = isOverdue,
                    counterpartyName = ev.counterpartyName,
                    notes = ev.notes,
                    relativeStatusFa = if (effectiveCompleted) {
                        "تکمیل‌شده"
                    } else {
                        JalaliCalendarEngine.formatRelativeDueStatusFa(normalizedToday, canonicalDate)
                    }
                )
            )
        }

        // 2. Fallback projection for any unlinked InstallmentEntity due dates (e.g., upgraded from v1)
        for (inst in installments) {
            if (inst.id in coveredInstallmentIds) continue
            val parsed = JalaliCalendarEngine.parseJalali(inst.dueDateJalali)
            if (parsed.year != normYear || parsed.month != normMonth) continue
            val canonicalDate = parsed.formatCanonical()
            val ob = obligationById[inst.obligationId]
            val cpName = ob?.let { counterpartyById[it.counterpartyId]?.name }.orEmpty()
            val eventType = if (ob?.categoryEnum == ObligationCategory.CHECK_OR_BILL) {
                EventType.CHECK_MATURITY
            } else {
                EventType.LOAN_DUE_DATE
            }
            val isDone = inst.statusEnum == InstallmentStatus.PAID
            val diffDays = JalaliCalendarEngine.diffJalaliDays(normalizedToday, canonicalDate)
            mergedItems.add(
                MonthlyCalendarEventItem(
                    stableKey = "inst_${inst.id}",
                    persistedEventId = null,
                    linkedInstallment = inst,
                    title = inst.title.ifBlank { ob?.title ?: "قسط #${inst.installmentNumber}" },
                    eventType = eventType,
                    dateJalali = canonicalDate,
                    dayOfMonth = parsed.day,
                    amountToman = inst.effectiveTotalToman,
                    isCompleted = isDone,
                    isOverdue = !isDone && diffDays < 0,
                    counterpartyName = cpName,
                    notes = inst.note,
                    relativeStatusFa = if (isDone) {
                        "پرداخت‌شده"
                    } else {
                        JalaliCalendarEngine.formatRelativeDueStatusFa(normalizedToday, canonicalDate)
                    }
                )
            )
        }

        val filteredItems = mergedItems
            .filter { item -> matchesFilter(item, filter) }
            .sortedWith(
                compareBy<MonthlyCalendarEventItem>(
                    { it.dateJalali },
                    { it.isCompleted },
                    { it.eventType.ordinal },
                    { it.stableKey }
                )
            )

        val eventsByDay = filteredItems.groupBy { it.dayOfMonth }

        val cells = (1..daysInMonth).map { day ->
            val dateObj = JalaliDate(normYear, normMonth, day)
            val dateStr = dateObj.formatCanonical()
            val weekday = JalaliCalendarEngine.getPersianWeekdayIndex(dateObj)
            val dayEvents = eventsByDay[day].orEmpty()
            PersianCalendarDayCell(
                dayOfMonth = day,
                dateJalali = dateStr,
                weekdayIndex = weekday,
                isToday = dateStr == normalizedToday,
                isFriday = weekday == 6,
                events = dayEvents,
                loanDueCount = dayEvents.count { it.eventType == EventType.LOAN_DUE_DATE },
                milestoneCount = dayEvents.count { it.eventType == EventType.PAYMENT_MILESTONE },
                checkOrReminderCount = dayEvents.count {
                    it.eventType == EventType.CHECK_MATURITY || it.eventType == EventType.REMINDER
                },
                completedCount = dayEvents.count { it.isCompleted },
                totalAmountToman = dayEvents.sumOf { it.amountToman }
            )
        }

        return PersianMonthlyCalendarModel(
            year = normYear,
            month = normMonth,
            monthTitleFa = JalaliCalendarEngine.formatJalaliMonthYear(normYear, normMonth),
            seasonNameFa = JalaliCalendarEngine.getSeasonName(normMonth),
            daysInMonth = daysInMonth,
            isLeapYear = isLeapYear,
            leadingEmptySlots = leadingEmptySlots,
            cells = cells,
            allMonthEvents = filteredItems,
            loanDueCount = filteredItems.count { it.eventType == EventType.LOAN_DUE_DATE },
            milestoneCount = filteredItems.count { it.eventType == EventType.PAYMENT_MILESTONE },
            completedCount = filteredItems.count { it.isCompleted },
            pendingCount = filteredItems.count { !it.isCompleted },
            totalMonthAmountToman = filteredItems.sumOf { it.amountToman }
        )
    }

    private fun matchesFilter(item: MonthlyCalendarEventItem, filter: MonthlyEventFilter): Boolean {
        return when (filter) {
            MonthlyEventFilter.ALL -> true
            MonthlyEventFilter.LOAN_DUE_DATE -> item.eventType == EventType.LOAN_DUE_DATE
            MonthlyEventFilter.PAYMENT_MILESTONE -> item.eventType == EventType.PAYMENT_MILESTONE
            MonthlyEventFilter.CHECK_AND_REMINDER ->
                item.eventType == EventType.CHECK_MATURITY || item.eventType == EventType.REMINDER
            MonthlyEventFilter.COMPLETED -> item.isCompleted
        }
    }
}
