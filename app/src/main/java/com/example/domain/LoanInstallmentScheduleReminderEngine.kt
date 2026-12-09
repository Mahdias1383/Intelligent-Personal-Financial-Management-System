package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import java.util.Calendar
import java.util.TimeZone

/**
 * Urgency bucket for an upcoming or overdue loan/installment payment in the stored schedule.
 */
enum class LoanReminderUrgency(val badgeFa: String) {
    OVERDUE("معوق"),
    DUE_TODAY("سررسید امروز"),
    DUE_SOON("نزدیک به سررسید"),
    SCHEDULED_FUTURE("زمان‌بندی‌شده")
}

/**
 * Exact scheduled notification plan item computed for one stored loan or installment payment.
 */
data class ScheduledLoanPaymentNotification(
    val installmentId: Long,
    val obligationId: Long,
    val obligationTitle: String,
    val counterpartyName: String,
    val installmentNumber: Int,
    val isLoanObligation: Boolean,
    val dueDateJalali: String,
    val dueDateVerboseFa: String,
    val reminderTriggerDateJalali: String,
    val reminderTriggerVerboseFa: String,
    val reminderHour24: Int,
    val daysUntilDue: Int,
    val initialDelayMillis: Long,
    val remainingAmountToman: Long,
    val urgency: LoanReminderUrgency,
    val dedupKey: String,
    val notificationTitleFa: String,
    val notificationBodyFa: String,
    val notificationExpandedTextFa: String,
    val reminderMinute: Int = 0,
    val advanceDaysBeforeDue: Int = 0,
    val stageLabelFa: String = ""
) {
    val shouldNotifyImmediately: Boolean
        get() = urgency == LoanReminderUrgency.OVERDUE ||
            urgency == LoanReminderUrgency.DUE_TODAY ||
            urgency == LoanReminderUrgency.DUE_SOON
}

/**
 * Complete reminder schedule evaluation over all stored loan and installment payments.
 */
data class LoanInstallmentSchedulePlan(
    val todayJalali: String,
    val leadDays: Int,
    val reminderHour24: Int,
    val horizonDays: Int,
    val immediateItems: List<ScheduledLoanPaymentNotification>,
    val futureScheduledItems: List<ScheduledLoanPaymentNotification>,
    val allPlannedItems: List<ScheduledLoanPaymentNotification>,
    val totalUpcomingAmountToman: Long,
    val reminderMinute: Int = 0
)

/**
 * Pure-JVM scheduling engine that converts the stored Room loan & installment schedule
 * into exact WorkManager trigger plans with per-day deduplication keys and Persian copy.
 */
object LoanInstallmentScheduleReminderEngine {

    const val DEFAULT_LEAD_DAYS = 3
    const val DEFAULT_REMINDER_HOUR_24 = 9
    const val DEFAULT_HORIZON_DAYS = 45
    const val MAX_QUEUED_ONE_TIME_WORKERS = 24

    fun buildSchedulePlan(
        installments: List<InstallmentEntity>,
        obligations: List<ObligationEntity>,
        counterparties: List<CounterpartyEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        leadDays: Int = DEFAULT_LEAD_DAYS,
        reminderHour24: Int = DEFAULT_REMINDER_HOUR_24,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        nowEpochMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): LoanInstallmentSchedulePlan {
        val safeLeadDays = leadDays.coerceIn(1, 30)
        val safeHour = reminderHour24.coerceIn(0, 23)
        val safeHorizon = horizonDays.coerceIn(safeLeadDays, 90)

        val obligationById = obligations.associateBy { it.id }
        val counterpartyById = counterparties.associateBy { it.id }

        val planned = mutableListOf<ScheduledLoanPaymentNotification>()

        for (inst in installments) {
            if (inst.status == InstallmentStatus.PAID.name) continue
            val remaining = inst.remainingToman
            if (remaining <= 0L) continue

            val obligation = obligationById[inst.obligationId] ?: continue
            if (obligation.categoryEnum.isReceivable) continue

            val effectiveDueDate = inst.snoozedUntilJalali.takeIf { it.isNotBlank() } ?: inst.dueDateJalali
            val daysUntilDue = JalaliCalendarEngine.diffJalaliDays(todayJalali, effectiveDueDate)
            if (daysUntilDue > safeHorizon) continue

            val urgency = when {
                daysUntilDue < 0 -> LoanReminderUrgency.OVERDUE
                daysUntilDue == 0 -> LoanReminderUrgency.DUE_TODAY
                daysUntilDue <= safeLeadDays -> LoanReminderUrgency.DUE_SOON
                else -> LoanReminderUrgency.SCHEDULED_FUTURE
            }

            val rawTriggerDate = JalaliCalendarEngine.addJalaliDays(effectiveDueDate, -safeLeadDays)
            val triggerDate = if (JalaliCalendarEngine.diffJalaliDays(todayJalali, rawTriggerDate) < 0) {
                todayJalali
            } else {
                rawTriggerDate
            }

            val delayMillis = if (urgency == LoanReminderUrgency.SCHEDULED_FUTURE) {
                computeInitialDelayMillis(
                    triggerDateJalali = triggerDate,
                    reminderHour24 = safeHour,
                    reminderMinute = 0,
                    nowEpochMillis = nowEpochMillis,
                    timeZone = timeZone
                )
            } else {
                0L
            }

            val counterpartyName = counterpartyById[obligation.counterpartyId]?.name ?: "بانک / طرف حساب"
            val isLoan = obligation.categoryEnum == ObligationCategory.INSTALLMENT_LOAN ||
                obligation.categoryEnum == ObligationCategory.BNPL_PURCHASE
            val kindLabelFa = if (obligation.categoryEnum == ObligationCategory.INSTALLMENT_LOAN) "قسط وام" else "قسط"
            val dueVerbose = JalaliCalendarEngine.formatJalaliShortText(effectiveDueDate)
            val triggerVerbose = JalaliCalendarEngine.formatJalaliShortText(triggerDate)
            val instNumFa = PersianCurrencyEngine.toPersianDigits(inst.installmentNumber.toString())
            val amountFa = PersianCurrencyEngine.formatAmount(remaining, currencyUnit, includeUnit = true, privacyMasked = privacyMasked)
            val relativeStatus = JalaliCalendarEngine.formatRelativeDueStatusFa(todayJalali, effectiveDueDate)

            val titleFa = when (urgency) {
                LoanReminderUrgency.OVERDUE -> "هشدار $kindLabelFa معوق: ${obligation.title}"
                LoanReminderUrgency.DUE_TODAY -> "سررسید امروز $kindLabelFa: ${obligation.title}"
                LoanReminderUrgency.DUE_SOON -> "یادآور $kindLabelFa پیش‌رو: ${obligation.title}"
                LoanReminderUrgency.SCHEDULED_FUTURE -> "یادآور زمان‌بندی‌شده: ${obligation.title}"
            }

            val bodyFa = "قسط $instNumFa ($counterpartyName) • $amountFa • $relativeStatus ($dueVerbose)"
            val expandedFa = buildString {
                appendLine("$kindLabelFa شماره $instNumFa از «${obligation.title}»")
                appendLine("طرف حساب: $counterpartyName")
                appendLine("مبلغ قابل پرداخت: $amountFa")
                append("تاریخ سررسید: $dueVerbose ($relativeStatus)")
            }

            planned += ScheduledLoanPaymentNotification(
                installmentId = inst.id,
                obligationId = obligation.id,
                obligationTitle = obligation.title,
                counterpartyName = counterpartyName,
                installmentNumber = inst.installmentNumber,
                isLoanObligation = isLoan,
                dueDateJalali = effectiveDueDate,
                dueDateVerboseFa = dueVerbose,
                reminderTriggerDateJalali = triggerDate,
                reminderTriggerVerboseFa = triggerVerbose,
                reminderHour24 = safeHour,
                daysUntilDue = daysUntilDue,
                initialDelayMillis = delayMillis,
                remainingAmountToman = remaining,
                urgency = urgency,
                dedupKey = "loan_rem_${inst.id}_${effectiveDueDate}_$todayJalali",
                notificationTitleFa = titleFa,
                notificationBodyFa = bodyFa,
                notificationExpandedTextFa = expandedFa,
                reminderMinute = 0,
                advanceDaysBeforeDue = safeLeadDays,
                stageLabelFa = AdvanceReminderSettings.formatAdvanceStageLabelFa(safeLeadDays)
            )
        }

        val sorted = planned.sortedWith(
            compareBy<ScheduledLoanPaymentNotification> { it.daysUntilDue }
                .thenByDescending { it.remainingAmountToman }
        )

        val immediate = sorted.filter { it.shouldNotifyImmediately }
        val future = sorted.filter { !it.shouldNotifyImmediately }.take(MAX_QUEUED_ONE_TIME_WORKERS)

        return LoanInstallmentSchedulePlan(
            todayJalali = todayJalali,
            leadDays = safeLeadDays,
            reminderHour24 = safeHour,
            horizonDays = safeHorizon,
            immediateItems = immediate,
            futureScheduledItems = future,
            allPlannedItems = sorted,
            totalUpcomingAmountToman = sorted.sumOf { it.remainingAmountToman },
            reminderMinute = 0
        )
    }

    /**
     * Evaluates the stored Room schedule using full [AdvanceReminderSettings]:
     * - Separate multi-stage advance lead days for Bank/Credit Loans vs. Installment Due Dates
     * - Optional same-day due-date alert and daily overdue escalation
     * - Exact delivery hour & minute with automatic Quiet Hours deferral
     */
    fun buildCustomSchedulePlan(
        installments: List<InstallmentEntity>,
        obligations: List<ObligationEntity>,
        counterparties: List<CounterpartyEntity>,
        settings: AdvanceReminderSettings,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        nowEpochMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): LoanInstallmentSchedulePlan {
        val clean = settings.sanitized()
        val maxLead = clean.maxActiveLeadDays()
        val (effectiveHour, effectiveMinute) = clean.resolveEffectiveDeliveryTime()
        val safeHorizon = horizonDays.coerceIn(maxLead, 90)

        if (!clean.enabled) {
            return LoanInstallmentSchedulePlan(
                todayJalali = todayJalali,
                leadDays = maxLead,
                reminderHour24 = effectiveHour,
                horizonDays = safeHorizon,
                immediateItems = emptyList(),
                futureScheduledItems = emptyList(),
                allPlannedItems = emptyList(),
                totalUpcomingAmountToman = 0L,
                reminderMinute = effectiveMinute
            )
        }

        val obligationById = obligations.associateBy { it.id }
        val counterpartyById = counterparties.associateBy { it.id }
        val planned = mutableListOf<ScheduledLoanPaymentNotification>()
        val uniqueInstallmentAmounts = LinkedHashMap<Long, Long>()

        for (inst in installments) {
            if (inst.status == InstallmentStatus.PAID.name) continue
            val remaining = inst.remainingToman
            if (remaining <= 0L) continue

            val obligation = obligationById[inst.obligationId] ?: continue
            if (obligation.categoryEnum.isReceivable) continue

            val isBankLoan = obligation.categoryEnum == ObligationCategory.INSTALLMENT_LOAN
            if (isBankLoan && !clean.includeLoanPayments) continue
            if (!isBankLoan && !clean.includeInstallmentDues) continue

            val effectiveDueDate = inst.snoozedUntilJalali.takeIf { it.isNotBlank() } ?: inst.dueDateJalali
            val daysUntilDue = JalaliCalendarEngine.diffJalaliDays(todayJalali, effectiveDueDate)
            if (daysUntilDue > safeHorizon) continue

            val counterpartyName = counterpartyById[obligation.counterpartyId]?.name ?: "بانک / طرف حساب"
            val kindLabelFa = if (isBankLoan) "قسط وام" else "قسط"
            val dueVerbose = JalaliCalendarEngine.formatJalaliShortText(effectiveDueDate)
            val instNumFa = PersianCurrencyEngine.toPersianDigits(inst.installmentNumber.toString())
            val amountFa = PersianCurrencyEngine.formatAmount(remaining, currencyUnit, includeUnit = true, privacyMasked = privacyMasked)
            val relativeStatus = JalaliCalendarEngine.formatRelativeDueStatusFa(todayJalali, effectiveDueDate)

            fun createNotificationItem(
                urgency: LoanReminderUrgency,
                triggerDate: String,
                delayMillis: Long,
                stageDays: Int,
                dedupSuffix: String
            ): ScheduledLoanPaymentNotification {
                val stageLabel = AdvanceReminderSettings.formatAdvanceStageLabelFa(stageDays)
                val triggerVerbose = JalaliCalendarEngine.formatJalaliShortText(triggerDate)
                val titleFa = when (urgency) {
                    LoanReminderUrgency.OVERDUE -> "هشدار $kindLabelFa معوق: ${obligation.title}"
                    LoanReminderUrgency.DUE_TODAY -> "سررسید امروز $kindLabelFa: ${obligation.title}"
                    LoanReminderUrgency.DUE_SOON -> "یادآور ($stageLabel) $kindLabelFa: ${obligation.title}"
                    LoanReminderUrgency.SCHEDULED_FUTURE -> "یادآور ($stageLabel): ${obligation.title}"
                }
                val bodyFa = "قسط $instNumFa ($counterpartyName) • $amountFa • $relativeStatus ($dueVerbose)"
                val expandedFa = buildString {
                    appendLine("$kindLabelFa شماره $instNumFa از «${obligation.title}»")
                    appendLine("مرحله یادآوری: $stageLabel • ساعت ${AdvanceReminderSettings.formatTime24Fa(effectiveHour, effectiveMinute)}")
                    appendLine("طرف حساب: $counterpartyName")
                    appendLine("مبلغ قابل پرداخت: $amountFa")
                    append("تاریخ سررسید: $dueVerbose ($relativeStatus)")
                }
                return ScheduledLoanPaymentNotification(
                    installmentId = inst.id,
                    obligationId = obligation.id,
                    obligationTitle = obligation.title,
                    counterpartyName = counterpartyName,
                    installmentNumber = inst.installmentNumber,
                    isLoanObligation = isBankLoan,
                    dueDateJalali = effectiveDueDate,
                    dueDateVerboseFa = dueVerbose,
                    reminderTriggerDateJalali = triggerDate,
                    reminderTriggerVerboseFa = triggerVerbose,
                    reminderHour24 = effectiveHour,
                    daysUntilDue = daysUntilDue,
                    initialDelayMillis = delayMillis,
                    remainingAmountToman = remaining,
                    urgency = urgency,
                    dedupKey = "loan_rem_${inst.id}_${effectiveDueDate}_${dedupSuffix}_$todayJalali",
                    notificationTitleFa = titleFa,
                    notificationBodyFa = bodyFa,
                    notificationExpandedTextFa = expandedFa,
                    reminderMinute = effectiveMinute,
                    advanceDaysBeforeDue = stageDays,
                    stageLabelFa = stageLabel
                )
            }

            when {
                daysUntilDue < 0 -> {
                    if (clean.notifyOverdueDaily) {
                        uniqueInstallmentAmounts[inst.id] = remaining
                        planned += createNotificationItem(
                            urgency = LoanReminderUrgency.OVERDUE,
                            triggerDate = todayJalali,
                            delayMillis = 0L,
                            stageDays = -1,
                            dedupSuffix = "overdue"
                        )
                    }
                }

                daysUntilDue == 0 -> {
                    if (clean.notifyOnDueDate) {
                        uniqueInstallmentAmounts[inst.id] = remaining
                        planned += createNotificationItem(
                            urgency = LoanReminderUrgency.DUE_TODAY,
                            triggerDate = todayJalali,
                            delayMillis = 0L,
                            stageDays = 0,
                            dedupSuffix = "d0"
                        )
                    }
                }

                else -> {
                    val offsets = clean.effectiveTriggerOffsetsFor(isBankLoan)
                    if (offsets.isEmpty()) continue

                    var addedImmediateForThisInst = false
                    var closestPassedOffset: Int? = null

                    for (offset in offsets) {
                        val triggerDate = JalaliCalendarEngine.addJalaliDays(effectiveDueDate, -offset)
                        val daysUntilTrigger = JalaliCalendarEngine.diffJalaliDays(todayJalali, triggerDate)
                        when {
                            daysUntilTrigger > 0 -> {
                                val delay = computeInitialDelayMillis(
                                    triggerDateJalali = triggerDate,
                                    reminderHour24 = effectiveHour,
                                    reminderMinute = effectiveMinute,
                                    nowEpochMillis = nowEpochMillis,
                                    timeZone = timeZone
                                )
                                uniqueInstallmentAmounts[inst.id] = remaining
                                planned += createNotificationItem(
                                    urgency = LoanReminderUrgency.SCHEDULED_FUTURE,
                                    triggerDate = triggerDate,
                                    delayMillis = delay,
                                    stageDays = offset,
                                    dedupSuffix = "d$offset"
                                )
                            }

                            daysUntilTrigger == 0 -> {
                                uniqueInstallmentAmounts[inst.id] = remaining
                                addedImmediateForThisInst = true
                                planned += createNotificationItem(
                                    urgency = LoanReminderUrgency.DUE_SOON,
                                    triggerDate = todayJalali,
                                    delayMillis = 0L,
                                    stageDays = offset,
                                    dedupSuffix = "d$offset"
                                )
                            }

                            else -> {
                                // Track the closest passed advance offset for catch-up notice
                                if (closestPassedOffset == null || offset < closestPassedOffset) {
                                    closestPassedOffset = offset
                                }
                            }
                        }
                    }

                    // If we are inside an advance window whose trigger day already passed and no exact stage fired today
                    if (!addedImmediateForThisInst && closestPassedOffset != null && daysUntilDue <= closestPassedOffset) {
                        uniqueInstallmentAmounts[inst.id] = remaining
                        planned += createNotificationItem(
                            urgency = LoanReminderUrgency.DUE_SOON,
                            triggerDate = todayJalali,
                            delayMillis = 0L,
                            stageDays = closestPassedOffset,
                            dedupSuffix = "d$closestPassedOffset"
                        )
                    }
                }
            }
        }

        val sorted = planned.sortedWith(
            compareBy<ScheduledLoanPaymentNotification> { it.initialDelayMillis }
                .thenBy { it.daysUntilDue }
                .thenByDescending { it.remainingAmountToman }
        )

        val immediate = sorted.filter { it.shouldNotifyImmediately }
        val future = sorted.filter { !it.shouldNotifyImmediately }.take(MAX_QUEUED_ONE_TIME_WORKERS)

        return LoanInstallmentSchedulePlan(
            todayJalali = todayJalali,
            leadDays = maxLead,
            reminderHour24 = effectiveHour,
            horizonDays = safeHorizon,
            immediateItems = immediate,
            futureScheduledItems = future,
            allPlannedItems = sorted,
            totalUpcomingAmountToman = uniqueInstallmentAmounts.values.sum(),
            reminderMinute = effectiveMinute
        )
    }

    /**
     * Converts a Jalali trigger date (`YYYY/MM/DD`) and local hour-of-day (`0..23`) into
     * an exact non-negative delay in milliseconds relative to [nowEpochMillis].
     */
    fun computeInitialDelayMillis(
        triggerDateJalali: String,
        reminderHour24: Int,
        nowEpochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long = computeInitialDelayMillis(
        triggerDateJalali = triggerDateJalali,
        reminderHour24 = reminderHour24,
        reminderMinute = 0,
        nowEpochMillis = nowEpochMillis,
        timeZone = timeZone
    )

    fun computeInitialDelayMillis(
        triggerDateJalali: String,
        reminderHour24: Int,
        reminderMinute: Int,
        nowEpochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val parsed = JalaliCalendarEngine.parseJalali(triggerDateJalali)
        val (gy, gm, gd) = JalaliCalendarEngine.jalaliToGregorian(parsed.year, parsed.month, parsed.day)
        val cal = Calendar.getInstance(timeZone).apply {
            clear()
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, (gm - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, gd.coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, reminderHour24.coerceIn(0, 23))
            set(Calendar.MINUTE, reminderMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis - nowEpochMillis).coerceAtLeast(0L)
    }

    fun formatHour24Fa(hour24: Int, minute: Int = 0): String {
        return AdvanceReminderSettings.formatTime24Fa(hour24, minute)
    }
}
