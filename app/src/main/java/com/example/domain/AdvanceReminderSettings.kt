package com.example.domain

import com.example.core.PersianCurrencyEngine

/**
 * User-customizable settings for advance reminder notifications covering both
 * bank/credit loan payments and general installment due dates.
 */
data class AdvanceReminderSettings(
    val enabled: Boolean = true,
    val includeLoanPayments: Boolean = true,
    val includeInstallmentDues: Boolean = true,
    val loanPaymentLeadDays: Set<Int> = DEFAULT_LOAN_LEAD_DAYS,
    val installmentDueLeadDays: Set<Int> = DEFAULT_INSTALLMENT_LEAD_DAYS,
    val notifyOnDueDate: Boolean = true,
    val notifyOverdueDaily: Boolean = true,
    val reminderHour24: Int = LoanInstallmentScheduleReminderEngine.DEFAULT_REMINDER_HOUR_24,
    val reminderMinute: Int = 0,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour24: Int = 22,
    val quietEndHour24: Int = 7,
    val vibrationEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val snoozeDefaultDays: Int = 1
) {
    fun sanitized(): AdvanceReminderSettings {
        val cleanLoanDays = loanPaymentLeadDays
            .map { it.coerceIn(MIN_ADVANCE_DAYS, MAX_ADVANCE_DAYS) }
            .toSortedSet(compareByDescending { it })
        val cleanInstallmentDays = installmentDueLeadDays
            .map { it.coerceIn(MIN_ADVANCE_DAYS, MAX_ADVANCE_DAYS) }
            .toSortedSet(compareByDescending { it })
        return copy(
            loanPaymentLeadDays = cleanLoanDays,
            installmentDueLeadDays = cleanInstallmentDays,
            reminderHour24 = reminderHour24.coerceIn(0, 23),
            reminderMinute = reminderMinute.coerceIn(0, 59),
            quietStartHour24 = quietStartHour24.coerceIn(0, 23),
            quietEndHour24 = quietEndHour24.coerceIn(0, 23),
            snoozeDefaultDays = snoozeDefaultDays.coerceIn(1, 7)
        )
    }

    /**
     * Returns all active trigger offsets (days before due date) for a given obligation kind.
     * Includes `0` when [notifyOnDueDate] is enabled. Returns empty if that category is disabled.
     */
    fun effectiveTriggerOffsetsFor(isLoanPayment: Boolean): List<Int> {
        if (!enabled) return emptyList()
        if (isLoanPayment && !includeLoanPayments) return emptyList()
        if (!isLoanPayment && !includeInstallmentDues) return emptyList()

        val base = if (isLoanPayment) loanPaymentLeadDays else installmentDueLeadDays
        val combined = mutableSetOf<Int>()
        base.forEach { combined += it.coerceIn(MIN_ADVANCE_DAYS, MAX_ADVANCE_DAYS) }
        if (notifyOnDueDate) {
            combined += 0
        }
        return combined.sortedDescending()
    }

    /**
     * Highest advance lead-day across enabled categories (used for backward-compatible
     * summary views and legacy alert advance window synchronization).
     */
    fun maxActiveLeadDays(): Int {
        val loanMax = if (includeLoanPayments) loanPaymentLeadDays.maxOrNull() ?: 0 else 0
        val instMax = if (includeInstallmentDues) installmentDueLeadDays.maxOrNull() ?: 0 else 0
        return maxOf(loanMax, instMax, 1).coerceIn(1, MAX_ADVANCE_DAYS)
    }

    /**
     * Returns the effective local delivery `(hour24, minute)` after honoring [quietHoursEnabled].
     * If the chosen time falls inside quiet hours, delivery automatically shifts to [quietEndHour24]:00.
     */
    fun resolveEffectiveDeliveryTime(): Pair<Int, Int> {
        val safeH = reminderHour24.coerceIn(0, 23)
        val safeM = reminderMinute.coerceIn(0, 59)
        if (!quietHoursEnabled) return safeH to safeM
        return if (isHourInQuietWindow(safeH, quietStartHour24.coerceIn(0, 23), quietEndHour24.coerceIn(0, 23))) {
            quietEndHour24.coerceIn(0, 23) to 0
        } else {
            safeH to safeM
        }
    }

    fun isShiftedByQuietHours(): Boolean {
        if (!quietHoursEnabled) return false
        return isHourInQuietWindow(
            hour24 = reminderHour24.coerceIn(0, 23),
            quietStartHour24 = quietStartHour24.coerceIn(0, 23),
            quietEndHour24 = quietEndHour24.coerceIn(0, 23)
        )
    }

    companion object {
        const val MIN_ADVANCE_DAYS = 1
        const val MAX_ADVANCE_DAYS = 30
        val DEFAULT_LOAN_LEAD_DAYS: Set<Int> = setOf(7, 3, 1)
        val DEFAULT_INSTALLMENT_LEAD_DAYS: Set<Int> = setOf(3, 1)
        val PRESET_ADVANCE_DAY_OPTIONS: List<Int> = listOf(1, 2, 3, 5, 7, 14, 30)
        val PRESET_SNOOZE_DAY_OPTIONS: List<Int> = listOf(1, 2, 3)

        fun isHourInQuietWindow(
            hour24: Int,
            quietStartHour24: Int,
            quietEndHour24: Int
        ): Boolean {
            if (quietStartHour24 == quietEndHour24) return false
            return if (quietStartHour24 > quietEndHour24) {
                // Overnight quiet window, e.g., 22:00 .. 07:00
                hour24 >= quietStartHour24 || hour24 < quietEndHour24
            } else {
                // Same-day quiet window, e.g., 13:00 .. 16:00
                hour24 in quietStartHour24 until quietEndHour24
            }
        }

        fun formatTime24Fa(hour24: Int, minute: Int): String {
            val hh = hour24.coerceIn(0, 23).toString().padStart(2, '0')
            val mm = minute.coerceIn(0, 59).toString().padStart(2, '0')
            return PersianCurrencyEngine.toPersianDigits("$hh:$mm")
        }

        fun formatAdvanceStageLabelFa(daysBeforeDue: Int): String {
            return when {
                daysBeforeDue < 0 -> "پیگیری معوق"
                daysBeforeDue == 0 -> "روز سررسید"
                else -> "${PersianCurrencyEngine.toPersianDigits(daysBeforeDue.toString())} روز قبل"
            }
        }

        fun formatLeadDaysSummaryFa(
            leadDays: Set<Int>,
            includeDueDate: Boolean
        ): String {
            val parts = leadDays
                .map { it.coerceIn(MIN_ADVANCE_DAYS, MAX_ADVANCE_DAYS) }
                .sortedDescending()
                .map { "${PersianCurrencyEngine.toPersianDigits(it.toString())} روز قبل" }
                .toMutableList()
            if (includeDueDate) {
                parts += "روز سررسید"
            }
            return if (parts.isEmpty()) "بدون یادآور" else parts.joinToString("، ")
        }
    }
}

/**
 * Deterministic, reflection-free serializer/deserializer for persisting [AdvanceReminderSettings]
 * in SharedPreferences with graceful migration from legacy single-lead-day settings.
 */
object AdvanceReminderSettingsCodec {

    fun serialize(settings: AdvanceReminderSettings): String {
        val clean = settings.sanitized()
        val loanCsv = clean.loanPaymentLeadDays.sortedDescending().joinToString(",")
        val instCsv = clean.installmentDueLeadDays.sortedDescending().joinToString(",")
        return listOf(
            "v=1",
            "en=${if (clean.enabled) 1 else 0}",
            "incLoan=${if (clean.includeLoanPayments) 1 else 0}",
            "incInst=${if (clean.includeInstallmentDues) 1 else 0}",
            "loanDays=$loanCsv",
            "instDays=$instCsv",
            "dueDay=${if (clean.notifyOnDueDate) 1 else 0}",
            "overdue=${if (clean.notifyOverdueDaily) 1 else 0}",
            "hour=${clean.reminderHour24}",
            "min=${clean.reminderMinute}",
            "qEn=${if (clean.quietHoursEnabled) 1 else 0}",
            "qStart=${clean.quietStartHour24}",
            "qEnd=${clean.quietEndHour24}",
            "vib=${if (clean.vibrationEnabled) 1 else 0}",
            "snd=${if (clean.soundEnabled) 1 else 0}",
            "snooze=${clean.snoozeDefaultDays}"
        ).joinToString(";")
    }

    fun deserialize(
        raw: String?,
        fallbackEnabled: Boolean = true,
        fallbackLeadDays: Int = LoanInstallmentScheduleReminderEngine.DEFAULT_LEAD_DAYS,
        fallbackHour24: Int = LoanInstallmentScheduleReminderEngine.DEFAULT_REMINDER_HOUR_24
    ): AdvanceReminderSettings {
        if (raw.isNullOrBlank()) {
            val safeLead = fallbackLeadDays.coerceIn(
                AdvanceReminderSettings.MIN_ADVANCE_DAYS,
                AdvanceReminderSettings.MAX_ADVANCE_DAYS
            )
            return AdvanceReminderSettings(
                enabled = fallbackEnabled,
                loanPaymentLeadDays = setOf(safeLead, 1).filter { it <= safeLead }.toSet(),
                installmentDueLeadDays = setOf(safeLead),
                reminderHour24 = fallbackHour24.coerceIn(0, 23)
            ).sanitized()
        }

        val map = mutableMapOf<String, String>()
        raw.split(";").forEach { token ->
            val eqIdx = token.indexOf('=')
            if (eqIdx > 0) {
                val k = token.substring(0, eqIdx).trim()
                val v = token.substring(eqIdx + 1).trim()
                map[k] = v
            }
        }

        fun parseBool(key: String, default: Boolean): Boolean = when (map[key]) {
            "1", "true" -> true
            "0", "false" -> false
            else -> default
        }

        fun parseInt(key: String, default: Int): Int = map[key]?.toIntOrNull() ?: default

        fun parseDaysSet(key: String, default: Set<Int>): Set<Int> {
            val value = map[key] ?: return default
            if (value.isBlank()) return emptySet()
            return value.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in AdvanceReminderSettings.MIN_ADVANCE_DAYS..AdvanceReminderSettings.MAX_ADVANCE_DAYS }
                .toSet()
        }

        return AdvanceReminderSettings(
            enabled = parseBool("en", fallbackEnabled),
            includeLoanPayments = parseBool("incLoan", true),
            includeInstallmentDues = parseBool("incInst", true),
            loanPaymentLeadDays = parseDaysSet("loanDays", AdvanceReminderSettings.DEFAULT_LOAN_LEAD_DAYS),
            installmentDueLeadDays = parseDaysSet("instDays", AdvanceReminderSettings.DEFAULT_INSTALLMENT_LEAD_DAYS),
            notifyOnDueDate = parseBool("dueDay", true),
            notifyOverdueDaily = parseBool("overdue", true),
            reminderHour24 = parseInt("hour", fallbackHour24),
            reminderMinute = parseInt("min", 0),
            quietHoursEnabled = parseBool("qEn", true),
            quietStartHour24 = parseInt("qStart", 22),
            quietEndHour24 = parseInt("qEnd", 7),
            vibrationEnabled = parseBool("vib", true),
            soundEnabled = parseBool("snd", true),
            snoozeDefaultDays = parseInt("snooze", 1)
        ).sanitized()
    }
}
