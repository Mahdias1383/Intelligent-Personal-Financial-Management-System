package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.TarazinoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Android Home Screen Widget provider (`Tarazino • ثبت سریع`) enabling users to:
 * 1. View their live remaining debt total and most urgent next due installment.
 * 2. Settle the next due installment in **1 tap directly on the home screen** without opening the app.
 * 3. Launch a lightweight floating quick-log overlay over the home screen to log a new expense
 *    or a custom/partial debt payment without launching the full application.
 *
 * All database I/O is delegated off the broadcast queue to [TarazinoWidgetSyncWorker] via
 * Jetpack [WorkManager] with system-friendly [Constraints] so BroadcastReceiver callbacks return
 * immediately (<1ms) without holding broadcast wakelocks or triggering OEM throttling (e.g., Xiaomi MIUI/HyperOS).
 */
class TarazinoQuickLogWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        enqueueWidgetWork(
            context = context.applicationContext,
            action = ACTION_REFRESH_WIDGET,
            isPassiveSystemUpdate = true
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appCtx = context.applicationContext
        when (intent.action) {
            ACTION_QUICK_PAY_NEXT_INSTALLMENT -> {
                val targetInstallmentId = intent.getLongExtra(EXTRA_INSTALLMENT_ID, -1L)
                enqueueWidgetWork(
                    context = appCtx,
                    action = ACTION_QUICK_PAY_NEXT_INSTALLMENT,
                    installmentId = targetInstallmentId,
                    isPassiveSystemUpdate = false
                )
            }

            ACTION_REFRESH_WIDGET -> {
                enqueueWidgetWork(
                    context = appCtx,
                    action = ACTION_REFRESH_WIDGET,
                    isPassiveSystemUpdate = false
                )
            }
        }
    }

    companion object {
        const val ACTION_QUICK_PAY_NEXT_INSTALLMENT =
            "com.example.widget.ACTION_QUICK_PAY_NEXT_INSTALLMENT"
        const val ACTION_REFRESH_WIDGET =
            "com.example.widget.ACTION_REFRESH_WIDGET"
        const val EXTRA_INSTALLMENT_ID = "extra_installment_id"
        const val EXTRA_QUICK_LOG_MODE = "extra_quick_log_mode"

        internal const val WORK_KEY_ACTION = "widget_work_action"
        internal const val WORK_KEY_INSTALLMENT_ID = "widget_work_installment_id"
        private const val WIDGET_REFRESH_WORK_NAME = "tarazino_widget_refresh_worker"
        private const val WIDGET_QUICK_PAY_WORK_NAME = "tarazino_widget_quick_pay_worker"

        /**
         * Refreshes all placed instances of the Tarazino Quick-Log Home Screen Widget via [WorkManager].
         */
        fun requestRefreshAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(
                ComponentName(appCtx, TarazinoQuickLogWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            enqueueWidgetWork(
                context = appCtx,
                action = ACTION_REFRESH_WIDGET,
                isPassiveSystemUpdate = true
            )
        }

        private fun enqueueWidgetWork(
            context: Context,
            action: String,
            installmentId: Long = -1L,
            isPassiveSystemUpdate: Boolean
        ) {
            runCatching {
                val constraintsBuilder = Constraints.Builder()
                    .setRequiresStorageNotLow(true)
                if (isPassiveSystemUpdate) {
                    constraintsBuilder.setRequiresBatteryNotLow(true)
                }

                val workRequest = OneTimeWorkRequestBuilder<TarazinoWidgetSyncWorker>()
                    .setConstraints(constraintsBuilder.build())
                    .setInputData(
                        workDataOf(
                            WORK_KEY_ACTION to action,
                            WORK_KEY_INSTALLMENT_ID to installmentId
                        )
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                    .build()

                val uniqueName = if (action == ACTION_QUICK_PAY_NEXT_INSTALLMENT) {
                    WIDGET_QUICK_PAY_WORK_NAME
                } else {
                    WIDGET_REFRESH_WORK_NAME
                }

                WorkManager.getInstance(context).enqueueUniqueWork(
                    uniqueName,
                    ExistingWorkPolicy.REPLACE,
                    workRequest
                )
            }
        }

        /**
         * Requests the Android launcher (API 26+) to pin the Quick-Log Widget onto the user's home screen.
         * Returns `true` if the pin request dialog was triggered, `false` if unsupported by launcher.
         */
        fun requestPinToHomeScreen(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, TarazinoQuickLogWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        internal suspend fun updateWidgetsFromDatabase(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val dao = TarazinoDatabase.getInstance(context).tarazinoDao()
            val obligations = dao.getAllObligationsOnce()
            val installments = dao.getAllInstallmentsOnce()
            val snapshot = QuickLogWidgetEngine.buildSnapshot(
                obligations = obligations,
                installments = installments
            )
            val prefs = context.getSharedPreferences("tarazino_prefs_v1", Context.MODE_PRIVATE)
            val privacyPolicy = com.example.domain.ConnectivityPrivacyEngine.deserializePolicy(
                prefs.getString("connectivity_privacy_policy_v1", null)
            )
            val hideAmounts = privacyPolicy.hideAmountsInWidget ||
                prefs.getBoolean("privacy_mask_enabled", false)

            appWidgetIds.forEach { appWidgetId ->
                val views = buildRemoteViews(context, snapshot, hideAmounts = hideAmounts)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            snapshot: QuickLogWidgetSnapshot,
            hideAmounts: Boolean = false
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tarazino_quick_log)
            val headerText = if (hideAmounts) {
                "مانده کل: •••,••• تومان (حالت حریم خصوصی)"
            } else {
                snapshot.summaryHeaderFa
            }
            views.setTextViewText(R.id.widget_total_debt_summary, headerText)

            if (snapshot.nextDueInstallmentId != null) {
                views.setTextViewText(
                    R.id.widget_next_due_title,
                    snapshot.nextDueObligationTitleFa
                )
                val formattedAmount = PersianCurrencyEngine.formatAmount(
                    amountToman = snapshot.nextDueRemainingToman,
                    privacyMasked = hideAmounts
                )
                views.setTextViewText(
                    R.id.widget_next_due_subtitle,
                    "$formattedAmount • ${snapshot.nextDueRelativeLabelFa}"
                )
                views.setViewVisibility(R.id.widget_btn_one_tap_pay, View.VISIBLE)

                val payIntent = Intent(context, TarazinoQuickLogWidgetProvider::class.java).apply {
                    action = ACTION_QUICK_PAY_NEXT_INSTALLMENT
                    putExtra(EXTRA_INSTALLMENT_ID, snapshot.nextDueInstallmentId)
                }
                val payPending = PendingIntent.getBroadcast(
                    context,
                    1001,
                    payIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_one_tap_pay, payPending)
            } else {
                views.setTextViewText(
                    R.id.widget_next_due_title,
                    context.getString(R.string.widget_no_pending_debt)
                )
                views.setTextViewText(
                    R.id.widget_next_due_subtitle,
                    "برای ثبت هزینه جدید روی «+ ثبت هزینه» بزنید"
                )
                views.setViewVisibility(R.id.widget_btn_one_tap_pay, View.GONE)
            }

            // Refresh button
            val refreshIntent = Intent(context, TarazinoQuickLogWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1002,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPending)

            // Quick Log Expense button -> opens floating translucent dialog overlay (not full app)
            val expenseIntent = Intent(context, QuickLogWidgetActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_LOG_MODE, WidgetQuickLogMode.EXPENSE.name)
            }
            val expensePending = PendingIntent.getActivity(
                context,
                2001,
                expenseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_log_expense, expensePending)

            // Quick Log Debt Payment button -> opens floating translucent dialog overlay
            val paymentIntent = Intent(context, QuickLogWidgetActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_LOG_MODE, WidgetQuickLogMode.DEBT_PAYMENT.name)
            }
            val paymentPending = PendingIntent.getActivity(
                context,
                2002,
                paymentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_log_payment, paymentPending)

            return views
        }
    }
}

/**
 * WorkManager-managed [CoroutineWorker] that handles all Home Screen Widget database reads,
 * 1-tap installment settlements, and RemoteViews refreshes outside of BroadcastReceiver `goAsync()`.
 */
class TarazinoWidgetSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val action = inputData.getString(TarazinoQuickLogWidgetProvider.WORK_KEY_ACTION)
                ?: TarazinoQuickLogWidgetProvider.ACTION_REFRESH_WIDGET

            if (action == TarazinoQuickLogWidgetProvider.ACTION_QUICK_PAY_NEXT_INSTALLMENT) {
                val targetInstallmentId = inputData.getLong(
                    TarazinoQuickLogWidgetProvider.WORK_KEY_INSTALLMENT_ID,
                    -1L
                )
                if (targetInstallmentId > 0L) {
                    val dao = TarazinoDatabase.getInstance(applicationContext).tarazinoDao()
                    val target = dao.getAllInstallmentsOnce().firstOrNull { it.id == targetInstallmentId }
                    if (target != null && target.remainingToman > 0L) {
                        val updated = QuickLogWidgetEngine.applyQuickDebtPayment(
                            installment = target,
                            paymentAmountToman = target.remainingToman,
                            todayJalali = JalaliCalendarEngine.todayJalali()
                        )
                        dao.updateInstallment(updated)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                applicationContext,
                                "«${target.title}» با موفقیت پرداخت و ثبت شد.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }

            val manager = AppWidgetManager.getInstance(applicationContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(applicationContext, TarazinoQuickLogWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                TarazinoQuickLogWidgetProvider.updateWidgetsFromDatabase(
                    context = applicationContext,
                    appWidgetManager = manager,
                    appWidgetIds = ids
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}
