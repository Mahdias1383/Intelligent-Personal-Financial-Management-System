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
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.data.TarazinoDatabase
import com.example.domain.FinancialHealthCheckEngine
import com.example.domain.FinancialHealthCheckReport
import com.example.domain.HealthCheckSensitivity
import com.example.work.TarazinoWorkConstraints
import java.util.concurrent.TimeUnit

/**
 * Manages periodic background Financial Health Checks via Jetpack WorkManager, user sensitivity
 * & cadence preferences, daily notification deduplication, and rich actionable-tip notifications
 * whenever spending behavior deviates significantly from historical norms.
 */
object FinancialHealthCheckNotificationManager {

    const val PREFS_NAME = "tarazino_prefs_v1"
    const val CHANNEL_ID = "tarazino_financial_health_check_alerts"
    private const val CHANNEL_NAME_FA = "چکاپ دوره‌ای سلامت مالی و انحراف مخارج"
    private const val CHANNEL_DESC_FA =
        "تحلیل دوره‌ای الگوی تراکنش‌ها و ارسال راهکارهای عملی هنگام انحراف قابل‌توجه مخارج از سابقه تاریخی"

    const val NOTIFICATION_ID_HEALTH_CHECK = 140305

    const val PERIODIC_WORK_NAME = "tarazino_financial_health_check_periodic_worker"
    const val IMMEDIATE_WORK_NAME = "tarazino_financial_health_check_immediate_worker"
    const val WORK_KEY_FORCE_NOTIFY = "force_financial_health_check_notify"

    const val DEFAULT_CHECK_INTERVAL_HOURS = 24L
    val SUPPORTED_INTERVAL_HOURS: List<Long> = listOf(24L, 72L, 168L)

    private const val KEY_ENABLED = "fin_health_check_enabled_v1"
    private const val KEY_INTERVAL_HOURS = "fin_health_check_interval_hours_v1"
    private const val KEY_SENSITIVITY = "fin_health_check_sensitivity_v1"
    private const val KEY_LAST_CHECKED_JALALI = "fin_health_check_last_checked_jalali_v1"
    private const val KEY_LAST_HEALTH_SCORE = "fin_health_check_last_score_v1"
    private const val KEY_LAST_NOTIFIED_DATE = "fin_health_check_last_notified_date_v1"
    private const val KEY_LAST_NOTIFIED_SIG = "fin_health_check_last_notified_sig_v1"

    fun isHealthCheckEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ENABLED, true)
    }

    fun setHealthCheckEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            ensureChannelAndSchedulePeriodicWork(context)
        } else {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }
    }

    fun getCheckIntervalHours(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getLong(KEY_INTERVAL_HOURS, DEFAULT_CHECK_INTERVAL_HOURS)
        return if (raw in SUPPORTED_INTERVAL_HOURS) raw else DEFAULT_CHECK_INTERVAL_HOURS
    }

    fun setCheckIntervalHours(context: Context, intervalHours: Long) {
        val safe = if (intervalHours in SUPPORTED_INTERVAL_HOURS) intervalHours else DEFAULT_CHECK_INTERVAL_HOURS
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_INTERVAL_HOURS, safe).apply()
        if (isHealthCheckEnabled(context)) {
            ensureChannelAndSchedulePeriodicWork(context)
        }
    }

    fun getSensitivity(context: Context): HealthCheckSensitivity {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_SENSITIVITY, HealthCheckSensitivity.BALANCED.name)
            ?: HealthCheckSensitivity.BALANCED.name
        return runCatching { HealthCheckSensitivity.valueOf(name) }
            .getOrDefault(HealthCheckSensitivity.BALANCED)
    }

    fun setSensitivity(context: Context, sensitivity: HealthCheckSensitivity) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SENSITIVITY, sensitivity.name).apply()
    }

    fun getLastCheckedJalali(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_CHECKED_JALALI, "") ?: ""
    }

    fun getLastHealthScore(context: Context): Int? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_LAST_HEALTH_SCORE)) {
            prefs.getInt(KEY_LAST_HEALTH_SCORE, 100)
        } else {
            null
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
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC_FA
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun buildPeriodicWorkRequest(
        intervalHours: Long = DEFAULT_CHECK_INTERVAL_HOURS
    ): PeriodicWorkRequest {
        val safeHours = intervalHours.coerceIn(12L, 168L)
        val flexHours = (safeHours / 4L).coerceIn(2L, 12L)
        return PeriodicWorkRequestBuilder<FinancialHealthCheckWorker>(
            safeHours,
            TimeUnit.HOURS,
            flexHours,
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

    fun buildImmediateWorkRequest(forceNotify: Boolean = false): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<FinancialHealthCheckWorker>()
            .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
            .setInputData(workDataOf(WORK_KEY_FORCE_NOTIFY to forceNotify))
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.ONE_TIME_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun ensureChannelAndSchedulePeriodicWork(context: Context) {
        runCatching {
            ensureNotificationChannel(context)
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!isHealthCheckEnabled(context)) {
                wm.cancelUniqueWork(PERIODIC_WORK_NAME)
                return
            }
            wm.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicWorkRequest(getCheckIntervalHours(context))
            )
        }
    }

    fun enqueueBackgroundHealthCheck(
        context: Context,
        forceNotify: Boolean = false
    ) {
        runCatching {
            ensureNotificationChannel(context)
            if (!forceNotify && !isHealthCheckEnabled(context)) return
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildImmediateWorkRequest(forceNotify = forceNotify)
            )
        }
    }

    fun recordCheckTelemetry(context: Context, report: FinancialHealthCheckReport) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_CHECKED_JALALI, report.todayJalali)
            .putInt(KEY_LAST_HEALTH_SCORE, report.healthScore)
            .apply()
    }

    private fun shouldSkipDuplicateToday(
        context: Context,
        report: FinancialHealthCheckReport
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastDate = prefs.getString(KEY_LAST_NOTIFIED_DATE, null)
        val lastSig = prefs.getString(KEY_LAST_NOTIFIED_SIG, null)
        return lastDate == report.todayJalali && lastSig == report.alertSignature
    }

    private fun markNotifiedToday(
        context: Context,
        report: FinancialHealthCheckReport
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_NOTIFIED_DATE, report.todayJalali)
            .putString(KEY_LAST_NOTIFIED_SIG, report.alertSignature)
            .apply()
    }

    fun postHealthCheckNotification(
        context: Context,
        report: FinancialHealthCheckReport,
        forceEvenIfHealthy: Boolean = false
    ): Boolean {
        ensureNotificationChannel(context)
        recordCheckTelemetry(context, report)
        if (!hasNotificationPermission(context)) return false
        if (!report.shouldNotify && !forceEvenIfHealthy) return false
        if (!forceEvenIfHealthy && shouldSkipDuplicateToday(context, report)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_HEALTH_CHECK,
            launchIntent,
            pendingFlags
        )

        val bigText = if (report.notificationExpandedLinesFa.isNotEmpty()) {
            report.notificationExpandedLinesFa.joinToString(separator = "\n")
        } else {
            report.notificationShortTextFa
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(report.notificationTitleFa)
            .setContentText(report.notificationShortTextFa)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(report.notificationTitleFa)
                    .bigText(bigText)
                    .setSummaryText("چکاپ هوشمند سلامت مالی • ${report.shamsiMonthNameFa}")
            )
            .setPriority(
                if (report.hasCriticalAnomaly) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return try {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID_HEALTH_CHECK,
                builder.build()
            )
            if (report.shouldNotify) {
                markNotifiedToday(context, report)
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }

    suspend fun runDatabaseHealthCheckAndNotify(
        context: Context,
        forceEvenIfHealthy: Boolean = false
    ): FinancialHealthCheckReport {
        val dao = TarazinoDatabase.getInstance(context.applicationContext).tarazinoDao()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val income = prefs.getLong("monthly_income_toman", 0L)
        val currencyName = prefs.getString("currency_unit", CurrencyUnit.TOMAN.name)
            ?: CurrencyUnit.TOMAN.name
        val currencyUnit = runCatching { CurrencyUnit.valueOf(currencyName) }
            .getOrDefault(CurrencyUnit.TOMAN)
        val privacyMasked = prefs.getBoolean("privacy_mask_enabled", false)

        val report = FinancialHealthCheckEngine.analyze(
            budgetCategories = dao.getAllBudgetCategoriesOnce(),
            obligations = dao.getAllObligationsOnce(),
            installments = dao.getAllInstallmentsOnce(),
            counterparties = dao.getAllCounterpartiesOnce(),
            recurringBills = dao.getAllRecurringBillsOnce(),
            events = dao.getAllEventsOnce(),
            monthlyIncomeToman = income,
            sensitivity = getSensitivity(context),
            todayJalali = JalaliCalendarEngine.todayJalali(),
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )

        postHealthCheckNotification(
            context = context,
            report = report,
            forceEvenIfHealthy = forceEvenIfHealthy
        )
        return report
    }
}

/**
 * Periodic Jetpack WorkManager worker that analyzes Room transaction history against
 * multi-month spending norms and notifies the user with actionable tips when spending
 * behavior deviates significantly.
 */
class FinancialHealthCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val forceNotify = inputData.getBoolean(
                FinancialHealthCheckNotificationManager.WORK_KEY_FORCE_NOTIFY,
                false
            )
            if (forceNotify || FinancialHealthCheckNotificationManager.isHealthCheckEnabled(applicationContext)) {
                FinancialHealthCheckNotificationManager.runDatabaseHealthCheckAndNotify(
                    context = applicationContext,
                    forceEvenIfHealthy = forceNotify
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}
