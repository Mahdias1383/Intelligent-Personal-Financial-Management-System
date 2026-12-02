package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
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
import com.example.data.TarazinoDatabase
import com.example.domain.ForeignCurrencyTransactionEngine
import com.example.domain.RecurringPatternDetectionReport
import com.example.domain.RecurringTransactionPatternDetectionEngine
import com.example.work.TarazinoWorkConstraints
import java.util.concurrent.TimeUnit

/**
 * Manages automated periodic & event-driven WorkManager scans over the local Room database
 * to discover new recurring transaction patterns and notify the user to promote them into
 * the Recurring Bills section for accurate 12-month projections.
 */
object RecurringPatternAutomationManager {

    const val PREFS_NAME = "tarazino_prefs_v1"
    const val KEY_DISMISSED_PATTERNS = "recurring_pattern_dismissed_keys_v1"
    private const val KEY_AUTO_SCAN_ENABLED = "recurring_pattern_auto_scan_enabled_v1"
    private const val KEY_LAST_NOTIFIED_SIGNATURE = "recurring_pattern_last_notified_sig_v1"

    const val CHANNEL_ID = "tarazino_recurring_pattern_suggestions"
    private const val CHANNEL_NAME_FA = "پیشنهاد هوشمند قبوض و اشتراک‌های تکراری"
    private const val CHANNEL_DESC_FA =
        "اطلاع‌رسانی خودکار هنگام شناسایی الگوهای تراکنش تکراری در پایگاه‌داده برای بهبود پیش‌بینی بلندمدت"

    const val NOTIFICATION_ID_RECURRING_PATTERNS = 140305
    const val PERIODIC_WORK_NAME = "tarazino_recurring_pattern_periodic_scanner"
    const val IMMEDIATE_WORK_NAME = "tarazino_recurring_pattern_immediate_scanner"

    fun isAutoScanEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_SCAN_ENABLED, true)
    }

    fun setAutoScanEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_SCAN_ENABLED, enabled).apply()
        if (enabled) {
            ensureChannelAndSchedulePeriodicScan(context)
        } else {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }
    }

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

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME_FA,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = CHANNEL_DESC_FA
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun buildPeriodicWorkRequest(): PeriodicWorkRequest {
        return PeriodicWorkRequestBuilder<RecurringPatternScannerWorker>(
            TarazinoWorkConstraints.DEFAULT_PERIODIC_INTERVAL_HOURS,
            TimeUnit.HOURS,
            TarazinoWorkConstraints.DEFAULT_PERIODIC_FLEX_HOURS,
            TimeUnit.HOURS
        )
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.PERIODIC_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun buildImmediateWorkRequest(): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<RecurringPatternScannerWorker>()
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.ONE_TIME_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun ensureChannelAndSchedulePeriodicScan(context: Context) {
        runCatching {
            ensureNotificationChannel(context)
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!isAutoScanEnabled(context)) {
                wm.cancelUniqueWork(PERIODIC_WORK_NAME)
                return
            }
            wm.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicWorkRequest()
            )
        }
    }

    fun enqueueImmediateDatabasePatternScan(context: Context) {
        runCatching {
            ensureNotificationChannel(context)
            if (!isAutoScanEnabled(context)) return
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildImmediateWorkRequest()
            )
        }
    }

    suspend fun scanDatabaseAndNotifyIfNewPatterns(context: Context): RecurringPatternDetectionReport {
        val db = TarazinoDatabase.getInstance(context)
        val dao = db.tarazinoDao()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val dismissedKeys = RecurringTransactionPatternDetectionEngine.deserializeDismissedKeys(
            prefs.getString(KEY_DISMISSED_PATTERNS, null)
        )
        val foreignTransactions = ForeignCurrencyTransactionEngine.deserializeTransactions(
            prefs.getString("recorded_foreign_transactions_v1", null)
        )

        val report = RecurringTransactionPatternDetectionEngine.detectRecurringPatterns(
            obligations = dao.getAllObligationsOnce(),
            installments = dao.getAllInstallmentsOnce(),
            subRecords = dao.getAllSubRecordsOnce(),
            events = dao.getAllEventsOnce(),
            budgetCategories = dao.getAllBudgetCategoriesOnce(),
            existingRecurringBills = dao.getAllRecurringBillsOnce(),
            counterparties = dao.getAllCounterpartiesOnce(),
            foreignTransactions = foreignTransactions,
            dismissedPatternKeys = dismissedKeys,
            todayJalali = JalaliCalendarEngine.todayJalali()
        )

        if (report.hasActionableSuggestions && isAutoScanEnabled(context)) {
            val lastSignature = prefs.getString(KEY_LAST_NOTIFIED_SIGNATURE, null)
            if (lastSignature != report.signature) {
                val posted = postDiscoveryNotification(context, report)
                if (posted) {
                    prefs.edit().putString(KEY_LAST_NOTIFIED_SIGNATURE, report.signature).apply()
                }
            }
        }
        return report
    }

    private fun postDiscoveryNotification(
        context: Context,
        report: RecurringPatternDetectionReport
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false
        if (!report.hasActionableSuggestions) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currencyName = prefs.getString("currency_unit", CurrencyUnit.TOMAN.name)
            ?: CurrencyUnit.TOMAN.name
        val currencyUnit = runCatching { CurrencyUnit.valueOf(currencyName) }
            .getOrDefault(CurrencyUnit.TOMAN)
        val privacyMasked = prefs.getBoolean("privacy_mask_enabled", false)

        val countFa = PersianCurrencyEngine.toPersianDigits(report.suggestions.size.toString())
        val annualFmt = PersianCurrencyEngine.formatAmount(
            amountToman = report.totalUnrecordedAnnualImpactToman,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val title = "شناسایی $countFa الگوی تراکنش تکراری جدید"
        val shortText = "افزودن به قبوض دوره‌ای اثر سالانه $annualFmt را در پیش‌بینی بلندمدت لحاظ می‌کند."
        val expandedText = buildString {
            appendLine(shortText)
            report.suggestions.take(3).forEach { s ->
                val monthlyFmt = PersianCurrencyEngine.formatAmount(
                    amountToman = s.monthlyEquivalentToman,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                appendLine("• ${s.suggestedTitleFa} (${s.suggestedCycle.labelFa} • معادل $monthlyFmt/ماه)")
            }
        }.trim()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_RECURRING_PATTERNS,
            launchIntent,
            pendingFlags
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(expandedText)
                    .setSummaryText("پایش خودکار الگوهای تکراری ترازینو")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return try {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID_RECURRING_PATTERNS,
                builder.build()
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

/**
 * WorkManager background worker that automatically scans the local Room database for recurring
 * transaction patterns and notifies the user when new unrecorded recurring bills are found.
 */
class RecurringPatternScannerWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            if (RecurringPatternAutomationManager.isAutoScanEnabled(applicationContext)) {
                RecurringPatternAutomationManager.scanDatabaseAndNotifyIfNewPatterns(applicationContext)
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}
