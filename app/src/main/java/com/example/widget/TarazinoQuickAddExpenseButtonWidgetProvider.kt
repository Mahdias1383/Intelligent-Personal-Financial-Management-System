package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryIconKey
import com.example.data.TarazinoDatabase
import com.example.work.TarazinoWorkConstraints

/**
 * Compact Home Screen Quick-Add Expense Button Widget (`ترازینو • دکمه ثبت سریع هزینه`)
 * and Pinned Home Screen Shortcut manager.
 *
 * Allows users to tap a single button on their Android Home Screen to instantly open the
 * translucent floating quick-add expense overlay ([QuickLogWidgetActivity]) and record a new
 * expense without opening the full application interface ([com.example.MainActivity]).
 */
class TarazinoQuickAddExpenseButtonWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        // Apply immediate responsive click bindings first, then enqueue background DB sync
        appWidgetIds.forEach { appWidgetId ->
            val views = buildRemoteViews(
                context = context,
                monthSpentToman = 0L,
                hideAmounts = false
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
        requestRefreshAll(context)
    }

    companion object {
        const val ACTION_QUICK_ADD_EXPENSE = "com.example.widget.ACTION_QUICK_ADD_EXPENSE"
        const val EXTRA_PRESET_TITLE = "extra_quick_add_preset_title"
        const val EXTRA_PRESET_AMOUNT_TOMAN = "extra_quick_add_preset_amount_toman"
        const val EXTRA_PRESET_CATEGORY_KEY = "extra_quick_add_preset_category_key"

        private const val QUICK_ADD_BUTTON_SYNC_WORK_NAME =
            "tarazino_quick_add_button_widget_sync_worker"
        private const val PINNED_SHORTCUT_ID = "tarazino_home_quick_add_expense_btn"

        /**
         * Launches the lightweight floating quick-add expense overlay ([QuickLogWidgetActivity])
         * directly without opening or navigating the full application interface.
         */
        fun launchQuickAddExpenseOverlay(
            context: Context,
            presetTitle: String? = null,
            presetAmountToman: Long? = null,
            presetCategory: BudgetCategoryIconKey? = null,
            mode: WidgetQuickLogMode = WidgetQuickLogMode.EXPENSE
        ) {
            val intent = buildQuickAddActivityIntent(
                context = context,
                presetTitle = presetTitle,
                presetAmountToman = presetAmountToman,
                presetCategory = presetCategory,
                mode = mode
            )
            context.startActivity(intent)
        }

        fun buildQuickAddActivityIntent(
            context: Context,
            presetTitle: String? = null,
            presetAmountToman: Long? = null,
            presetCategory: BudgetCategoryIconKey? = null,
            mode: WidgetQuickLogMode = WidgetQuickLogMode.EXPENSE
        ): Intent {
            return Intent(context, QuickLogWidgetActivity::class.java).apply {
                action = ACTION_QUICK_ADD_EXPENSE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                putExtra(TarazinoQuickLogWidgetProvider.EXTRA_QUICK_LOG_MODE, mode.name)
                if (!presetTitle.isNullOrBlank()) {
                    putExtra(EXTRA_PRESET_TITLE, presetTitle)
                }
                if (presetAmountToman != null && presetAmountToman > 0L) {
                    putExtra(EXTRA_PRESET_AMOUNT_TOMAN, presetAmountToman)
                }
                if (presetCategory != null) {
                    putExtra(EXTRA_PRESET_CATEGORY_KEY, presetCategory.name)
                }
            }
        }

        /**
         * Requests the Android Launcher (API 26+) to pin a 1x1 "+ ثبت سریع هزینه" shortcut button
         * directly onto the user's home screen that opens the floating overlay without opening MainActivity.
         */
        fun requestPinQuickAddLauncherShortcut(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val shortcutManager = context.getSystemService(ShortcutManager::class.java) ?: return false
            if (!shortcutManager.isRequestPinShortcutSupported) return false

            val shortcutIntent = Intent(context, QuickLogWidgetActivity::class.java).apply {
                action = ACTION_QUICK_ADD_EXPENSE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(
                    TarazinoQuickLogWidgetProvider.EXTRA_QUICK_LOG_MODE,
                    WidgetQuickLogMode.EXPENSE.name
                )
            }

            val shortcutInfo = ShortcutInfo.Builder(context, PINNED_SHORTCUT_ID)
                .setShortLabel(context.getString(R.string.shortcut_quick_add_expense_short_label))
                .setLongLabel(context.getString(R.string.shortcut_quick_add_expense_long_label))
                .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher_round))
                .setIntent(shortcutIntent)
                .build()

            return shortcutManager.requestPinShortcut(shortcutInfo, null)
        }

        /**
         * Requests the Android Launcher (API 26+) to pin the compact Quick-Add Expense Button Widget
         * onto the user's home screen.
         */
        fun requestPinQuickAddWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, TarazinoQuickAddExpenseButtonWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        /**
         * Refreshes all placed instances of the compact Quick-Add Expense Button Widget.
         */
        fun requestRefreshAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(
                ComponentName(appCtx, TarazinoQuickAddExpenseButtonWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            runCatching {
                val workRequest = OneTimeWorkRequestBuilder<TarazinoQuickAddButtonWidgetWorker>()
                    .setConstraints(TarazinoWorkConstraints.localBackgroundConstraints())
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniqueWork(
                    QUICK_ADD_BUTTON_SYNC_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    workRequest
                )
            }
        }

        internal suspend fun updateWidgetsFromDatabase(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val dao = TarazinoDatabase.getInstance(context).tarazinoDao()
            val obligations = dao.getAllObligationsOnce()
            val installments = dao.getAllInstallmentsOnce()
            val budgetCategories = dao.getAllBudgetCategoriesOnce()
            val snapshot = QuickLogWidgetEngine.buildSnapshot(
                obligations = obligations,
                installments = installments,
                budgetCategories = budgetCategories
            )
            val prefs = context.getSharedPreferences("tarazino_prefs_v1", Context.MODE_PRIVATE)
            val privacyPolicy = com.example.domain.ConnectivityPrivacyEngine.deserializePolicy(
                prefs.getString("connectivity_privacy_policy_v1", null)
            )
            val hideAmounts = privacyPolicy.hideAmountsInWidget ||
                prefs.getBoolean("privacy_mask_enabled", false)

            appWidgetIds.forEach { appWidgetId ->
                val views = buildRemoteViews(
                    context = context,
                    monthSpentToman = snapshot.currentMonthBudgetSpentToman,
                    hideAmounts = hideAmounts
                )
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        internal fun buildRemoteViews(
            context: Context,
            monthSpentToman: Long,
            hideAmounts: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tarazino_quick_add_button)

            val statusText = when {
                hideAmounts -> "ثبت امن"
                monthSpentToman > 0L -> PersianCurrencyEngine.formatAmount(monthSpentToman)
                else -> context.getString(R.string.widget_quick_add_ready_status)
            }
            views.setTextViewText(R.id.widget_quick_add_month_status, statusText)

            // 1. Primary "+ ثبت سریع هزینه" button
            val primaryIntent = buildQuickAddActivityIntent(
                context = context,
                mode = WidgetQuickLogMode.EXPENSE
            )
            val primaryPending = PendingIntent.getActivity(
                context,
                3001,
                primaryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_quick_add_primary_btn, primaryPending)
            views.setOnClickPendingIntent(R.id.widget_quick_add_month_status, primaryPending)

            // 2. Preset 1: Groceries / Food
            val foodPreset = QuickLogWidgetEngine.QUICK_EXPENSE_PRESETS[0]
            val foodIntent = buildQuickAddActivityIntent(
                context = context,
                presetTitle = foodPreset.titleFa,
                presetAmountToman = foodPreset.defaultAmountToman,
                presetCategory = foodPreset.budgetCategory
            )
            views.setOnClickPendingIntent(
                R.id.widget_quick_preset_food,
                PendingIntent.getActivity(
                    context,
                    3002,
                    foodIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 3. Preset 2: Transport / Taxi
            val transportPreset = QuickLogWidgetEngine.QUICK_EXPENSE_PRESETS[1]
            val transportIntent = buildQuickAddActivityIntent(
                context = context,
                presetTitle = transportPreset.titleFa,
                presetAmountToman = transportPreset.defaultAmountToman,
                presetCategory = transportPreset.budgetCategory
            )
            views.setOnClickPendingIntent(
                R.id.widget_quick_preset_transport,
                PendingIntent.getActivity(
                    context,
                    3003,
                    transportIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 4. Preset 3: Utilities / Bills
            val billsPreset = QuickLogWidgetEngine.QUICK_EXPENSE_PRESETS[3]
            val billsIntent = buildQuickAddActivityIntent(
                context = context,
                presetTitle = billsPreset.titleFa,
                presetAmountToman = billsPreset.defaultAmountToman,
                presetCategory = billsPreset.budgetCategory
            )
            views.setOnClickPendingIntent(
                R.id.widget_quick_preset_bills,
                PendingIntent.getActivity(
                    context,
                    3004,
                    billsIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            return views
        }
    }
}

class TarazinoQuickAddButtonWidgetWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val manager = AppWidgetManager.getInstance(applicationContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(
                    applicationContext,
                    TarazinoQuickAddExpenseButtonWidgetProvider::class.java
                )
            )
            if (ids.isNotEmpty()) {
                TarazinoQuickAddExpenseButtonWidgetProvider.updateWidgetsFromDatabase(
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
