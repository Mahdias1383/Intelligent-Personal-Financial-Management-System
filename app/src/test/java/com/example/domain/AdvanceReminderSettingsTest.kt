package com.example.domain

import com.example.core.JalaliCalendarEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.ScheduleMode
import com.example.notification.UpcomingLoanPaymentWorkScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AdvanceReminderSettingsTest {

    @Test
    fun codecRoundTripAndLegacyFallback_preserveAllCustomFields() {
        val original = AdvanceReminderSettings(
            enabled = true,
            includeLoanPayments = true,
            includeInstallmentDues = false,
            loanPaymentLeadDays = setOf(14, 7, 2),
            installmentDueLeadDays = setOf(5, 1),
            notifyOnDueDate = false,
            notifyOverdueDaily = true,
            reminderHour24 = 18,
            reminderMinute = 45,
            quietHoursEnabled = true,
            quietStartHour24 = 23,
            quietEndHour24 = 8,
            vibrationEnabled = false,
            soundEnabled = true,
            snoozeDefaultDays = 3
        )

        val serialized = AdvanceReminderSettingsCodec.serialize(original)
        val decoded = AdvanceReminderSettingsCodec.deserialize(serialized)

        assertEquals(original.sanitized(), decoded)
        assertEquals(14, decoded.maxActiveLeadDays())

        // Legacy fallback when no serialized string exists yet
        val legacy = AdvanceReminderSettingsCodec.deserialize(
            raw = null,
            fallbackEnabled = true,
            fallbackLeadDays = 5,
            fallbackHour24 = 10
        )
        assertTrue(legacy.enabled)
        assertEquals(5, legacy.maxActiveLeadDays())
        assertEquals(10, legacy.reminderHour24)
    }

    @Test
    fun quietHoursResolution_shiftsOvernightAndDaytimeWindowsAccurately() {
        // Overnight quiet window 22:00..07:00 shifts 23:30 -> 07:00
        val lateNight = AdvanceReminderSettings(
            reminderHour24 = 23,
            reminderMinute = 30,
            quietHoursEnabled = true,
            quietStartHour24 = 22,
            quietEndHour24 = 7
        )
        assertTrue(lateNight.isShiftedByQuietHours())
        assertEquals(7 to 0, lateNight.resolveEffectiveDeliveryTime())

        // Morning 09:30 is outside 22:00..07:00 -> untouched
        val morning = lateNight.copy(reminderHour24 = 9, reminderMinute = 30)
        assertFalse(morning.isShiftedByQuietHours())
        assertEquals(9 to 30, morning.resolveEffectiveDeliveryTime())

        // Disabled quiet hours leaves 23:30 untouched
        val quietOff = lateNight.copy(quietHoursEnabled = false)
        assertFalse(quietOff.isShiftedByQuietHours())
        assertEquals(23 to 30, quietOff.resolveEffectiveDeliveryTime())

        // Same-day quiet window 13:00..16:00 shifts 14:15 -> 16:00
        val afternoon = AdvanceReminderSettings(
            reminderHour24 = 14,
            reminderMinute = 15,
            quietHoursEnabled = true,
            quietStartHour24 = 13,
            quietEndHour24 = 16
        )
        assertTrue(afternoon.isShiftedByQuietHours())
        assertEquals(16 to 0, afternoon.resolveEffectiveDeliveryTime())
    }

    @Test
    fun customSchedulePlan_appliesSeparateLoanAndInstallmentAdvanceStagesAndCategories() {
        val tz = TimeZone.getTimeZone("UTC")
        val today = "1405/06/10"
        val (gy, gm, gd) = JalaliCalendarEngine.jalaliToGregorian(1405, 6, 10)
        val nowMillis = Calendar.getInstance(tz).apply {
            clear()
            set(gy, gm - 1, gd, 8, 0, 0)
        }.timeInMillis

        val counterparties = listOf(
            CounterpartyEntity(id = 1L, name = "بانک ملی", category = "BANK"),
            CounterpartyEntity(id = 2L, name = "اسنپ‌پی", category = "MERCHANT")
        )
        val obligations = listOf(
            ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "وام مسکن ملی",
                category = ObligationCategory.INSTALLMENT_LOAN.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 100_000_000L,
                firstDueDateJalali = "1405/06/20"
            ),
            ObligationEntity(
                id = 20L,
                counterpartyId = 2L,
                title = "خرید قسطی لپ‌تاپ",
                category = ObligationCategory.BNPL_PURCHASE.name,
                scheduleMode = ScheduleMode.AUTO_SCHEDULE.name,
                principalAmountToman = 20_000_000L,
                firstDueDateJalali = "1405/06/08"
            )
        )
        val installments = listOf(
            // Bank Loan due in 10 days (1405/06/20)
            InstallmentEntity(
                id = 101L,
                obligationId = 10L,
                installmentNumber = 4,
                title = "قسط ۴ وام مسکن",
                dueDateJalali = "1405/06/20",
                amountToman = 8_000_000L,
                status = InstallmentStatus.PENDING.name
            ),
            // BNPL Installment due in 10 days (1405/06/20)
            InstallmentEntity(
                id = 201L,
                obligationId = 20L,
                installmentNumber = 2,
                title = "قسط ۲ لپ‌تاپ",
                dueDateJalali = "1405/06/20",
                amountToman = 2_500_000L,
                status = InstallmentStatus.PENDING.name
            ),
            // Overdue BNPL installment (2 days ago: 1405/06/08)
            InstallmentEntity(
                id = 202L,
                obligationId = 20L,
                installmentNumber = 1,
                title = "قسط ۱ معوق",
                dueDateJalali = "1405/06/08",
                amountToman = 2_500_000L,
                status = InstallmentStatus.PENDING.name
            )
        )

        val settings = AdvanceReminderSettings(
            enabled = true,
            includeLoanPayments = true,
            includeInstallmentDues = true,
            loanPaymentLeadDays = setOf(7, 3, 1),
            installmentDueLeadDays = setOf(2),
            notifyOnDueDate = true,
            notifyOverdueDaily = true,
            reminderHour24 = 9,
            reminderMinute = 30,
            quietHoursEnabled = true
        )

        val plan = LoanInstallmentScheduleReminderEngine.buildCustomSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            settings = settings,
            todayJalali = today,
            nowEpochMillis = nowMillis,
            timeZone = tz
        )

        val loanItems = plan.allPlannedItems.filter { it.installmentId == 101L }
        val bnplFutureItems = plan.allPlannedItems.filter { it.installmentId == 201L }
        val overdueItems = plan.allPlannedItems.filter { it.installmentId == 202L }

        // Loan has 4 stages: 7d, 3d, 1d, 0d (due date)
        assertEquals(listOf(7, 3, 1, 0), loanItems.map { it.advanceDaysBeforeDue })
        assertEquals(4, loanItems.map { it.dedupKey }.toSet().size)

        // BNPL installment has 2 stages: 2d, 0d (independent of loan lead days)
        assertEquals(listOf(2, 0), bnplFutureItems.map { it.advanceDaysBeforeDue })

        // Exact minute preserved (09:30 -> 7d stage triggers 1405/06/13 09:30 = 3 days + 1.5h from 06/10 08:00)
        val loan7d = loanItems.first { it.advanceDaysBeforeDue == 7 }
        assertEquals("1405/06/13", loan7d.reminderTriggerDateJalali)
        assertEquals(9, loan7d.reminderHour24)
        assertEquals(30, loan7d.reminderMinute)
        val expectedDelay = ((3L * 24L + 1L) * 60L + 30L) * 60_000L
        assertEquals(expectedDelay, loan7d.initialDelayMillis)

        // Overdue included when notifyOverdueDaily = true
        assertEquals(1, overdueItems.size)
        assertEquals(LoanReminderUrgency.OVERDUE, overdueItems.first().urgency)

        // Total upcoming amount deduplicates multi-stage reminders for the same installment (8M + 2.5M + 2.5M)
        assertEquals(13_000_000L, plan.totalUpcomingAmountToman)

        // Unique WorkManager names differ per advance stage
        assertNotEquals(
            UpcomingLoanPaymentWorkScheduler.uniqueWorkNameForInstallmentStage(101L, 7),
            UpcomingLoanPaymentWorkScheduler.uniqueWorkNameForInstallmentStage(101L, 1)
        )

        // Toggling off loans + overdue filters them cleanly
        val filteredPlan = LoanInstallmentScheduleReminderEngine.buildCustomSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            settings = settings.copy(
                includeLoanPayments = false,
                notifyOverdueDaily = false,
                notifyOnDueDate = false
            ),
            todayJalali = today,
            nowEpochMillis = nowMillis,
            timeZone = tz
        )
        assertEquals(1, filteredPlan.allPlannedItems.size)
        assertEquals(201L, filteredPlan.allPlannedItems.first().installmentId)
        assertEquals(2, filteredPlan.allPlannedItems.first().advanceDaysBeforeDue)
    }
}
