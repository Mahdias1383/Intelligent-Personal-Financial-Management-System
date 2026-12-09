package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentStatus
import com.example.data.TarazinoDatabase
import com.example.domain.AdvanceReminderSettings
import com.example.domain.AdvanceReminderSettingsCodec
import com.example.domain.LoanInstallmentSchedulePlan
import com.example.domain.LoanInstallmentScheduleReminderEngine
import com.example.domain.ScheduledLoanPaymentNotification
import com.example.widget.TarazinoQuickLogWidgetProvider
import com.example.work.TarazinoWorkConstraints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private const val TAG = "LoanPaymentWorkMgr"

/**
 * Manages the Android NotificationChannel, Jetpack WorkManager periodic & per-installment
 * multi-stage scheduled workers, customizable [AdvanceReminderSettings], per-day deduplication,
 * and interactive local push notification dispatch for upcoming loan and installment payments.
 */
object UpcomingLoanPaymentWorkScheduler {

    const val CHANNEL_ID = "tarazino_loan_installment_schedule_reminders"
    const val CHANNEL_NAME_FA = "یادآور زمان‌بندی‌شده اقساط و وام‌ها"
    const val CHANNEL_DESC_FA = "اعلان‌های محلی دقیق بر اساس برنامه اقساط و وام‌های ثبت‌شده با امکان ثبت پرداخت سریع"

    const val PERIODIC_SWEEP_WORK_NAME = "tarazino_loan_schedule_periodic_sweep"
    const val IMMEDIATE_SYNC_WORK_NAME = "tarazino_loan_schedule_immediate_sync"
    const val TAG_SCHEDULED_LOAN_REMINDER = "tag_scheduled_loan_installment_reminder"
    const val TAG_PERIODIC_LOAN_SWEEP = "tag_periodic_loan_installment_sweep"

    const val KEY_TARGET_INSTALLMENT_ID = "target_installment_id"
    const val KEY_TARGET_ADVANCE_STAGE = "target_advance_stage"
    const val KEY_FORCE_NOTIFY = "force_notify"

    const val ACTION_MARK_INSTALLMENT_PAID = "com.example.notification.ACTION_MARK_INSTALLMENT_PAID"
    const val ACTION_SNOOZE_INSTALLMENT_ONE_DAY = "com.example.notification.ACTION_SNOOZE_INSTALLMENT_ONE_DAY"
    const val EXTRA_INSTALLMENT_ID = "extra_installment_id"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_SNOOZE_DAYS = "extra_snooze_days"

    private const val PREFS_NAME = "tarazino_loan_schedule_work_prefs"
    private const val MAIN_APP_PREFS_NAME = "tarazino_prefs_v1"
    private const val KEY_ENABLED = "loan_schedule_work_enabled"
    private const val KEY_LEAD_DAYS = "loan_schedule_lead_days"
    private const val KEY_REMINDER_HOUR = "loan_schedule_reminder_hour"
    private const val KEY_ADVANCE_SETTINGS_V1 = "loan_schedule_advance_settings_v1"
    private const val KEY_SCHEDULED_COUNT = "loan_schedule_queued_count"
    private const val KEY_LAST_SYNC_JALALI = "loan_schedule_last_sync_jalali"
    private const val KEY_NOTIFIED_DEDUP_SET = "loan_schedule_notified_keys"

    private const val NOTIFICATION_ID_BASE = 240_000
    private const val GROUP_KEY_LOAN_PAYMENTS = "com.example.group.LOAN_PAYMENTS"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getSettings(context: Context): AdvanceReminderSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ADVANCE_SETTINGS_V1, null)
        val legacyEnabled = prefs.getBoolean(KEY_ENABLED, true)
        val legacyLead = prefs.getInt(KEY_LEAD_DAYS, LoanInstallmentScheduleReminderEngine.DEFAULT_LEAD_DAYS)
        val legacyHour = prefs.getInt(KEY_REMINDER_HOUR, LoanInstallmentScheduleReminderEngine.DEFAULT_REMINDER_HOUR_24)
        return AdvanceReminderSettingsCodec.deserialize(
            raw = raw,
            fallbackEnabled = legacyEnabled,
            fallbackLeadDays = legacyLead,
            fallbackHour24 = legacyHour
        )
    }

    fun saveSettings(context: Context, settings: AdvanceReminderSettings, rescheduleNow: Boolean = true) {
        val clean = settings.sanitized()
        val maxLead = clean.maxActiveLeadDays()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADVANCE_SETTINGS_V1, AdvanceReminderSettingsCodec.serialize(clean))
            .putBoolean(KEY_ENABLED, clean.enabled)
            .putInt(KEY_LEAD_DAYS, maxLead)
            .putInt(KEY_REMINDER_HOUR, clean.reminderHour24)
            .apply()

        // Keep legacy summary alert window aligned with the user's highest configured advance lead days
        context.getSharedPreferences(MAIN_APP_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("alert_advance_days", maxLead)
            .apply()

        if (rescheduleNow) {
            if (clean.enabled) {
                schedulePeriodicSweep(context)
                triggerImmediateScheduleSync(context, forceNotifyNext = false)
            } else {
                cancelAllScheduledReminders(context)
            }
        }
    }

    fun isEnabled(context: Context): Boolean = getSettings(context).enabled

    fun setEnabled(context: Context, enabled: Boolean) {
        saveSettings(context, getSettings(context).copy(enabled = enabled), rescheduleNow = true)
    }

    fun getLeadDays(context: Context): Int = getSettings(context).maxActiveLeadDays()

    fun setLeadDays(context: Context, leadDays: Int) {
        val safe = leadDays.coerceIn(1, 30)
        val current = getSettings(context)
        saveSettings(
            context,
            current.copy(
                loanPaymentLeadDays = setOf(safe),
                installmentDueLeadDays = setOf(safe)
            ),
            rescheduleNow = true
        )
    }

    fun getReminderHour24(context: Context): Int = getSettings(context).reminderHour24

    fun setReminderHour24(context: Context, hour24: Int) {
        val current = getSettings(context)
        saveSettings(
            context,
            current.copy(reminderHour24 = hour24.coerceIn(0, 23)),
            rescheduleNow = true
        )
    }

    fun getLastScheduledCount(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SCHEDULED_COUNT, 0)
    }

    fun getLastSyncJalali(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SYNC_JALALI, null)
            ?: JalaliCalendarEngine.todayJalali()
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME_FA,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC_FA
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun buildPeriodicSweepWorkRequest(): PeriodicWorkRequest {
        return PeriodicWorkRequestBuilder<UpcomingLoanPaymentReminderWorker>(
            TarazinoWorkConstraints.DEFAULT_PERIODIC_INTERVAL_HOURS,
            TimeUnit.HOURS,
            TarazinoWorkConstraints.DEFAULT_PERIODIC_FLEX_HOURS,
            TimeUnit.HOURS
        )
            .addTag(TAG_PERIODIC_LOAN_SWEEP)
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.PERIODIC_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun buildImmediateSyncWorkRequest(forceNotifyNext: Boolean = false): OneTimeWorkRequest {
        val input = Data.Builder()
            .putLong(KEY_TARGET_INSTALLMENT_ID, -1L)
            .putInt(KEY_TARGET_ADVANCE_STAGE, Int.MIN_VALUE)
            .putBoolean(KEY_FORCE_NOTIFY, forceNotifyNext)
            .build()
        return OneTimeWorkRequestBuilder<UpcomingLoanPaymentReminderWorker>()
            .setInputData(input)
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.ONE_TIME_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun buildTargetedInstallmentWorkRequest(
        item: ScheduledLoanPaymentNotification
    ): OneTimeWorkRequest {
        val input = Data.Builder()
            .putLong(KEY_TARGET_INSTALLMENT_ID, item.installmentId)
            .putInt(KEY_TARGET_ADVANCE_STAGE, item.advanceDaysBeforeDue)
            .putBoolean(KEY_FORCE_NOTIFY, false)
            .build()
        return OneTimeWorkRequestBuilder<UpcomingLoanPaymentReminderWorker>()
            .setInitialDelay(item.initialDelayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag(TAG_SCHEDULED_LOAN_REMINDER)
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.ONE_TIME_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun uniqueWorkNameForInstallment(installmentId: Long): String =
        "tarazino_loan_installment_due_$installmentId"

    fun uniqueWorkNameForInstallmentStage(installmentId: Long, advanceDaysBeforeDue: Int): String =
        "tarazino_loan_installment_due_${installmentId}_d$advanceDaysBeforeDue"

    fun notificationIdForInstallment(installmentId: Long): Int =
        NOTIFICATION_ID_BASE + (installmentId.toInt() and 0x7FFF)

    fun schedulePeriodicSweep(context: Context) {
        runCatching {
            ensureNotificationChannel(context)
            if (!isEnabled(context)) {
                cancelAllScheduledReminders(context)
                return
            }
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_SWEEP_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicSweepWorkRequest()
            )
        }.onFailure { err ->
            Log.e(TAG, "Failed to schedule periodic loan payment reminder sweep", err)
        }
    }

    fun triggerImmediateScheduleSync(
        context: Context,
        forceNotifyNext: Boolean = false
    ) {
        runCatching {
            ensureNotificationChannel(context)
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_SYNC_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildImmediateSyncWorkRequest(forceNotifyNext = forceNotifyNext)
            )
        }.onFailure { err ->
            Log.e(TAG, "Failed to enqueue immediate loan payment schedule sync", err)
        }
    }

    fun cancelAllScheduledReminders(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(PERIODIC_SWEEP_WORK_NAME)
            wm.cancelAllWorkByTag(TAG_SCHEDULED_LOAN_REMINDER)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SCHEDULED_COUNT, 0)
                .apply()
        }
    }

    fun cancelReminderForInstallment(context: Context, installmentId: Long) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(uniqueWorkNameForInstallment(installmentId))
            AdvanceReminderSettings.PRESET_ADVANCE_DAY_OPTIONS.forEach { stage ->
                wm.cancelUniqueWork(uniqueWorkNameForInstallmentStage(installmentId, stage))
            }
            wm.cancelUniqueWork(uniqueWorkNameForInstallmentStage(installmentId, 0))
            NotificationManagerCompat.from(context)
                .cancel(notificationIdForInstallment(installmentId))
        }
    }

    /**
     * Reads the stored loan & installment schedule from Room, reconciles WorkManager's
     * per-installment multi-stage delayed `OneTimeWorkRequest` queue using [AdvanceReminderSettings],
     * and records sync telemetry.
     */
    suspend fun syncScheduleWithWorkManager(context: Context): LoanInstallmentSchedulePlan {
        ensureNotificationChannel(context)
        val settings = getSettings(context)
        val plan = evaluateCurrentScheduleFromRoom(context)
        val wm = WorkManager.getInstance(context.applicationContext)

        if (!settings.enabled) {
            cancelAllScheduledReminders(context)
            return plan
        }

        // Keep periodic sweep active as a resilient daily safety net
        wm.enqueueUniquePeriodicWork(
            PERIODIC_SWEEP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            buildPeriodicSweepWorkRequest()
        )

        // Cancel stale future jobs and re-queue exact multi-stage OneTimeWorkRequests
        wm.cancelAllWorkByTag(TAG_SCHEDULED_LOAN_REMINDER)
        plan.futureScheduledItems.forEach { item ->
            wm.enqueueUniqueWork(
                uniqueWorkNameForInstallmentStage(item.installmentId, item.advanceDaysBeforeDue),
                ExistingWorkPolicy.REPLACE,
                buildTargetedInstallmentWorkRequest(item)
            )
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SCHEDULED_COUNT, plan.futureScheduledItems.size + plan.immediateItems.size)
            .putString(KEY_LAST_SYNC_JALALI, plan.todayJalali)
            .apply()

        return plan
    }

    suspend fun evaluateCurrentScheduleFromRoom(context: Context): LoanInstallmentSchedulePlan {
        val db = TarazinoDatabase.getInstance(context)
        val dao = db.tarazinoDao()
        val mainPrefs = context.getSharedPreferences(MAIN_APP_PREFS_NAME, Context.MODE_PRIVATE)

        val currencyName = mainPrefs.getString("currency_unit", CurrencyUnit.TOMAN.name) ?: CurrencyUnit.TOMAN.name
        val currencyUnit = runCatching { CurrencyUnit.valueOf(currencyName) }.getOrDefault(CurrencyUnit.TOMAN)
        val privacyMasked = mainPrefs.getBoolean("privacy_mask_enabled", false)

        val installments = dao.getAllInstallmentsOnce()
        val obligations = dao.getAllObligationsOnce()
        val counterparties = dao.getAllCounterpartiesOnce()
        val settings = getSettings(context)

        return LoanInstallmentScheduleReminderEngine.buildCustomSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            settings = settings,
            todayJalali = JalaliCalendarEngine.todayJalali(),
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    fun wasAlreadyNotifiedToday(context: Context, dedupKey: String): Boolean {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_NOTIFIED_DEDUP_SET, emptySet())
            .orEmpty()
        return dedupKey in stored
    }

    fun markNotifiedToday(context: Context, dedupKey: String, todayJalali: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_DEDUP_SET, emptySet()).orEmpty()
        val updated = existing
            .filter { it.endsWith("_$todayJalali") }
            .toMutableSet()
            .apply { add(dedupKey) }
        prefs.edit().putStringSet(KEY_NOTIFIED_DEDUP_SET, updated).apply()
    }

    /**
     * Dispatches a high-priority local push notification for a specific loan/installment payment
     * honoring user sound/vibration/snooze preferences with interactive **"ثبت پرداخت"** and **"تعویق"** actions.
     */
    fun postInstallmentNotification(
        context: Context,
        item: ScheduledLoanPaymentNotification,
        ignoreDeduplication: Boolean = false
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false
        val today = JalaliCalendarEngine.todayJalali()
        if (!ignoreDeduplication && wasAlreadyNotifiedToday(context, item.dedupKey)) return false

        val settings = getSettings(context)
        val snoozeDays = settings.snoozeDefaultDays.coerceIn(1, 7)
        val snoozeLabelFa = "تعویق ${PersianCurrencyEngine.toPersianDigits(snoozeDays.toString())} روز"

        val notifId = notificationIdForInstallment(item.installmentId)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            pendingFlags
        )

        val markPaidIntent = Intent(context, LoanPaymentNotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_INSTALLMENT_PAID
            putExtra(EXTRA_INSTALLMENT_ID, item.installmentId)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        val markPaidPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 10_000,
            markPaidIntent,
            pendingFlags
        )

        val snoozeIntent = Intent(context, LoanPaymentNotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE_INSTALLMENT_ONE_DAY
            putExtra(EXTRA_INSTALLMENT_ID, item.installmentId)
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
            putExtra(EXTRA_SNOOZE_DAYS, snoozeDays)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 20_000,
            snoozeIntent,
            pendingFlags
        )

        var defaults = 0
        if (settings.soundEnabled) defaults = defaults or NotificationCompat.DEFAULT_SOUND
        if (settings.vibrationEnabled) defaults = defaults or NotificationCompat.DEFAULT_VIBRATE

        val summarySuffix = if (item.stageLabelFa.isNotBlank()) " • ${item.stageLabelFa}" else ""
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(item.notificationTitleFa)
            .setContentText(item.notificationBodyFa)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(item.notificationTitleFa)
                    .bigText(item.notificationExpandedTextFa)
                    .setSummaryText("یادآور اقساط$summarySuffix • ${item.dueDateVerboseFa}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setGroup(GROUP_KEY_LOAN_PAYMENTS)
            .setAutoCancel(true)
            .setDefaults(defaults)
            .setSilent(!settings.soundEnabled && !settings.vibrationEnabled)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "ثبت پرداخت", markPaidPendingIntent)
            .addAction(0, snoozeLabelFa, snoozePendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            if (!ignoreDeduplication) {
                markNotifiedToday(context, item.dedupKey, today)
            }
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission denied while posting loan reminder", se)
            false
        }
    }
}

/**
 * Jetpack WorkManager [CoroutineWorker] that triggers local push notifications for upcoming
 * loan and installment payments based on the stored Room database schedule and user [AdvanceReminderSettings].
 */
class UpcomingLoanPaymentReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            if (!UpcomingLoanPaymentWorkScheduler.isEnabled(applicationContext)) {
                return Result.success()
            }

            val targetInstallmentId = inputData.getLong(
                UpcomingLoanPaymentWorkScheduler.KEY_TARGET_INSTALLMENT_ID,
                -1L
            )
            val targetStage = inputData.getInt(
                UpcomingLoanPaymentWorkScheduler.KEY_TARGET_ADVANCE_STAGE,
                Int.MIN_VALUE
            )
            val forceNotify = inputData.getBoolean(
                UpcomingLoanPaymentWorkScheduler.KEY_FORCE_NOTIFY,
                false
            )

            val plan = UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(applicationContext)

            if (targetInstallmentId > 0L) {
                val matching = plan.allPlannedItems.firstOrNull {
                    it.installmentId == targetInstallmentId &&
                        (targetStage == Int.MIN_VALUE || it.advanceDaysBeforeDue == targetStage)
                } ?: plan.allPlannedItems.firstOrNull { it.installmentId == targetInstallmentId }
                if (matching != null) {
                    UpcomingLoanPaymentWorkScheduler.postInstallmentNotification(
                        context = applicationContext,
                        item = matching,
                        ignoreDeduplication = forceNotify
                    )
                }
            } else {
                val toNotify = if (plan.immediateItems.isNotEmpty()) {
                    plan.immediateItems.take(3)
                } else if (forceNotify && plan.allPlannedItems.isNotEmpty()) {
                    listOf(plan.allPlannedItems.first())
                } else {
                    emptyList()
                }

                toNotify.forEach { item ->
                    UpcomingLoanPaymentWorkScheduler.postInstallmentNotification(
                        context = applicationContext,
                        item = item,
                        ignoreDeduplication = forceNotify
                    )
                }
            }

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "UpcomingLoanPaymentReminderWorker encountered an error", e)
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}

/**
 * Local BroadcastReceiver handling interactive quick actions ("ثبت پرداخت" / "تعویق")
 * directly from upcoming loan/installment push notifications.
 */
class LoanPaymentNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val installmentId = intent.getLongExtra(UpcomingLoanPaymentWorkScheduler.EXTRA_INSTALLMENT_ID, -1L)
        val notifId = intent.getIntExtra(UpcomingLoanPaymentWorkScheduler.EXTRA_NOTIFICATION_ID, -1)
        val requestedSnoozeDays = intent.getIntExtra(
            UpcomingLoanPaymentWorkScheduler.EXTRA_SNOOZE_DAYS,
            UpcomingLoanPaymentWorkScheduler.getSettings(context).snoozeDefaultDays
        ).coerceIn(1, 7)
        if (installmentId <= 0L) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = TarazinoDatabase.getInstance(appContext).tarazinoDao()
                val target = dao.getAllInstallmentsOnce().firstOrNull { it.id == installmentId }
                if (target != null) {
                    val today = JalaliCalendarEngine.todayJalali()
                    when (action) {
                        UpcomingLoanPaymentWorkScheduler.ACTION_MARK_INSTALLMENT_PAID -> {
                            dao.updateInstallment(
                                target.copy(
                                    status = InstallmentStatus.PAID.name,
                                    paidAmountToman = target.amountToman,
                                    paidDateJalali = today,
                                    snoozedUntilJalali = ""
                                )
                            )
                            UpcomingLoanPaymentWorkScheduler.cancelReminderForInstallment(appContext, installmentId)
                        }

                        UpcomingLoanPaymentWorkScheduler.ACTION_SNOOZE_INSTALLMENT_ONE_DAY -> {
                            val baseDate = target.snoozedUntilJalali.takeIf { it.isNotBlank() } ?: target.dueDateJalali
                            val snoozedDate = JalaliCalendarEngine.addJalaliDays(
                                if (JalaliCalendarEngine.diffJalaliDays(today, baseDate) < 0) today else baseDate,
                                requestedSnoozeDays
                            )
                            dao.updateInstallment(
                                target.copy(snoozedUntilJalali = snoozedDate)
                            )
                        }
                    }
                    UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(appContext)
                    TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
                }

                if (notifId > 0) {
                    NotificationManagerCompat.from(appContext).cancel(notifId)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed handling loan notification quick action: $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
