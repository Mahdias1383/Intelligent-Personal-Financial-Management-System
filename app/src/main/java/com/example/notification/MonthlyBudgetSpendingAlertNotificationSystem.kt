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
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.TarazinoDatabase
import com.example.work.TarazinoWorkConstraints
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Represents the 3 automated monthly spending threshold tiers (50%, 80%, and 100%)
 * evaluated against the user's current month budget data.
 */
enum class BudgetSpendingMilestoneTier(
    val thresholdPercent: Int,
    val badgeFa: String,
    val headlineFa: String,
    val colorHex: Long,
    val isAlert: Boolean
) {
    NONE(
        thresholdPercent = 0,
        badgeFa = "منطقه امن (زیر ۵۰٪)",
        headlineFa = "مصرف بودجه ماهانه در محدوده کاملاً امن قرار دارد",
        colorHex = 0xFF4DA3B8,
        isAlert = false
    ),
    TIER_50_HALFWAY(
        thresholdPercent = 50,
        badgeFa = "آستانه ۵۰٪ بودجه",
        headlineFa = "رسیدن به ۵۰٪ سقف بودجه ماهانه (نیمه بودجه)",
        colorHex = 0xFF35B8AB,
        isAlert = true
    ),
    TIER_80_WARNING(
        thresholdPercent = 80,
        badgeFa = "هشدار ۸۰٪ بودجه",
        headlineFa = "هشدار: مصرف ۸۰٪ از سقف هزینه ماهانه",
        colorHex = 0xFFDAB978,
        isAlert = true
    ),
    TIER_100_LIMIT_REACHED(
        thresholdPercent = 100,
        badgeFa = "سقف ۱۰۰٪ بودجه",
        headlineFa = "هشدار فوری: رسیدن به ۱۰۰٪ سقف هزینه ماهانه",
        colorHex = 0xFFD96B6B,
        isAlert = true
    )
}

data class BudgetMilestoneCheckpoint(
    val tier: BudgetSpendingMilestoneTier,
    val thresholdPercent: Int,
    val thresholdAmountToman: Long,
    val isReached: Boolean,
    val remainingToReachToman: Long,
    val isNotificationEnabled: Boolean
)

data class CategorySpendingMilestoneAlert(
    val categoryId: Long,
    val categoryNameFa: String,
    val spentToman: Long,
    val limitToman: Long,
    val utilizationPercent: Int,
    val tier: BudgetSpendingMilestoneTier
)

data class MonthlyBudgetSpendingAlertEvaluation(
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val totalSpendingToman: Long,
    val monthlySpendingLimitToman: Long,
    val remainingBudgetToman: Long,
    val overspentToman: Long,
    val utilizationPercent: Int,
    val highestReachedTier: BudgetSpendingMilestoneTier,
    val isHighestTierNotificationEnabled: Boolean,
    val checkpoints: List<BudgetMilestoneCheckpoint>,
    val categoryAlerts: List<CategorySpendingMilestoneAlert>,
    val nextMilestoneTier: BudgetSpendingMilestoneTier?,
    val amountToNextMilestoneToman: Long,
    val notificationTitleFa: String,
    val notificationShortTextFa: String,
    val expandedLinesFa: List<String>
) {
    val shouldNotify: Boolean
        get() = highestReachedTier.isAlert && isHighestTierNotificationEnabled
}

/**
 * Pure domain evaluator that inspects the current month's budget categories and spending data
 * to trigger automated notifications at 50%, 80%, and 100% of the set monthly spending limit.
 */
object MonthlyBudgetSpendingAlertEvaluator {

    val MILESTONE_TIERS = listOf(
        BudgetSpendingMilestoneTier.TIER_50_HALFWAY,
        BudgetSpendingMilestoneTier.TIER_80_WARNING,
        BudgetSpendingMilestoneTier.TIER_100_LIMIT_REACHED
    )

    fun resolveTierForPercentage(utilizationPercent: Int): BudgetSpendingMilestoneTier {
        return when {
            utilizationPercent >= 100 -> BudgetSpendingMilestoneTier.TIER_100_LIMIT_REACHED
            utilizationPercent >= 80 -> BudgetSpendingMilestoneTier.TIER_80_WARNING
            utilizationPercent >= 50 -> BudgetSpendingMilestoneTier.TIER_50_HALFWAY
            else -> BudgetSpendingMilestoneTier.NONE
        }
    }

    fun evaluateCurrentMonthBudget(
        year: Int,
        month: Int,
        categories: List<BudgetCategoryEntity>,
        fallbackMonthlyLimitToman: Long = 0L,
        fallbackMonthlySpentToman: Long = 0L,
        enable50PercentAlert: Boolean = true,
        enable80PercentAlert: Boolean = true,
        enable100PercentAlert: Boolean = true,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): MonthlyBudgetSpendingAlertEvaluation {
        val yearMonthKey = JalaliCalendarEngine.formatMonthPrefix(year, month)
        val monthNameFa = JalaliCalendarEngine.getMonthName(month)
        val monthTitleFa = "$monthNameFa ${PersianCurrencyEngine.toPersianDigits(year.toString())}"

        val monthCategories = categories.filter { it.yearMonthJalali == yearMonthKey }
        val totalLimitToman = if (monthCategories.isNotEmpty()) {
            monthCategories.sumOf { it.monthlyLimitToman.coerceAtLeast(0L) }
        } else {
            fallbackMonthlyLimitToman.coerceAtLeast(0L)
        }
        val totalSpentToman = if (monthCategories.isNotEmpty()) {
            monthCategories.sumOf { it.actualSpentToman.coerceAtLeast(0L) }
        } else {
            fallbackMonthlySpentToman.coerceAtLeast(0L)
        }

        val remainingBudgetToman = (totalLimitToman - totalSpentToman).coerceAtLeast(0L)
        val overspentToman = (totalSpentToman - totalLimitToman).coerceAtLeast(0L)

        val utilizationPercent = if (totalLimitToman > 0L) {
            ((totalSpentToman.toDouble() / totalLimitToman.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
        } else {
            0
        }

        val highestTier = if (totalLimitToman > 0L) {
            resolveTierForPercentage(utilizationPercent)
        } else {
            BudgetSpendingMilestoneTier.NONE
        }

        fun isTierEnabled(tier: BudgetSpendingMilestoneTier): Boolean {
            return when (tier) {
                BudgetSpendingMilestoneTier.TIER_50_HALFWAY -> enable50PercentAlert
                BudgetSpendingMilestoneTier.TIER_80_WARNING -> enable80PercentAlert
                BudgetSpendingMilestoneTier.TIER_100_LIMIT_REACHED -> enable100PercentAlert
                BudgetSpendingMilestoneTier.NONE -> false
            }
        }

        val checkpoints = MILESTONE_TIERS.map { tier ->
            val thresholdAmount = (totalLimitToman * tier.thresholdPercent) / 100L
            val reached = totalLimitToman > 0L && utilizationPercent >= tier.thresholdPercent
            val remToReach = (thresholdAmount - totalSpentToman).coerceAtLeast(0L)
            BudgetMilestoneCheckpoint(
                tier = tier,
                thresholdPercent = tier.thresholdPercent,
                thresholdAmountToman = thresholdAmount,
                isReached = reached,
                remainingToReachToman = remToReach,
                isNotificationEnabled = isTierEnabled(tier)
            )
        }

        val nextCheckpoint = checkpoints.firstOrNull { !it.isReached }

        val categoryAlerts = monthCategories.mapNotNull { cat ->
            val catLimit = cat.monthlyLimitToman.coerceAtLeast(1L)
            val catSpent = cat.actualSpentToman.coerceAtLeast(0L)
            val catPct = ((catSpent.toDouble() / catLimit.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
            val catTier = resolveTierForPercentage(catPct)
            if (!catTier.isAlert) return@mapNotNull null
            CategorySpendingMilestoneAlert(
                categoryId = cat.id,
                categoryNameFa = cat.name,
                spentToman = catSpent,
                limitToman = catLimit,
                utilizationPercent = catPct,
                tier = catTier
            )
        }.sortedWith(
            compareByDescending<CategorySpendingMilestoneAlert> { it.utilizationPercent }
                .thenByDescending { it.spentToman }
        )

        val formattedSpent = PersianCurrencyEngine.formatAmount(
            amountToman = totalSpentToman,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val formattedLimit = PersianCurrencyEngine.formatAmount(
            amountToman = totalLimitToman,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val pctFa = PersianCurrencyEngine.toPersianDigits(utilizationPercent.toString())

        val (notifTitle, notifShort) = when (highestTier) {
            BudgetSpendingMilestoneTier.TIER_100_LIMIT_REACHED -> {
                val tail = if (overspentToman > 0L) {
                    val overFmt = PersianCurrencyEngine.formatAmount(
                        amountToman = overspentToman,
                        unit = currencyUnit,
                        includeUnit = true,
                        privacyMasked = privacyMasked
                    )
                    "عبور از سقف بودجه به میزان $overFmt!"
                } else {
                    "سقف بودجه این ماه به طور کامل پر شده است."
                }
                "هشدار ۱۰۰٪ سقف بودجه $monthNameFa ($pctFa٪ مصرف)" to
                    "مجموع هزینه ماهانه ($formattedSpent) به ۱۰۰٪ سقف تعیین‌شده ($formattedLimit) رسید. $tail"
            }

            BudgetSpendingMilestoneTier.TIER_80_WARNING -> {
                val remFmt = PersianCurrencyEngine.formatAmount(
                    amountToman = remainingBudgetToman,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                "هشدار ۸۰٪ بودجه $monthNameFa ($pctFa٪ مصرف)" to
                    "هزینه ماهانه شما ($formattedSpent) از مرز ۸۰٪ سقف بودجه ($formattedLimit) عبور کرد. مانده مجاز تا سقف ۱۰۰٪: $remFmt"
            }

            BudgetSpendingMilestoneTier.TIER_50_HALFWAY -> {
                val remFmt = PersianCurrencyEngine.formatAmount(
                    amountToman = remainingBudgetToman,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                "اطلاع‌رسانی ۵۰٪ بودجه $monthNameFa ($pctFa٪ مصرف)" to
                    "نیمی از بودجه ماهانه ($formattedSpent از $formattedLimit) مصرف شده است. ظرفیت باقیمانده ماه: $remFmt"
            }

            BudgetSpendingMilestoneTier.NONE -> {
                val to50Fmt = PersianCurrencyEngine.formatAmount(
                    amountToman = nextCheckpoint?.remainingToReachToman ?: 0L,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                "وضعیت امن بودجه $monthNameFa ($pctFa٪ مصرف)" to
                    "مصرف فعلی ($formattedSpent از $formattedLimit) زیر آستانه ۵۰٪ است. تا مرز ۵۰٪ بودجه: $to50Fmt"
            }
        }

        val expandedLines = buildList {
            add("• وضعیت کل بودجه $monthTitleFa: $formattedSpent از $formattedLimit ($pctFa٪)")
            checkpoints.forEach { cp ->
                val cpAmtFmt = PersianCurrencyEngine.formatAmount(
                    amountToman = cp.thresholdAmountToman,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                val statusLabel = if (cp.isReached) "✓ عبور کرده" else "مانده: ${
                    PersianCurrencyEngine.formatAmount(
                        amountToman = cp.remainingToReachToman,
                        unit = currencyUnit,
                        includeUnit = true,
                        privacyMasked = privacyMasked
                    )
                }"
                add(
                    "• مرز ${PersianCurrencyEngine.toPersianDigits(cp.thresholdPercent.toString())}٪ ($cpAmtFmt): $statusLabel"
                )
            }
            categoryAlerts.take(3).forEach { catAlert ->
                val catPctFa = PersianCurrencyEngine.toPersianDigits(catAlert.utilizationPercent.toString())
                add("• دسته «${catAlert.categoryNameFa}»: $catPctFa٪ (${catAlert.tier.badgeFa})")
            }
        }

        return MonthlyBudgetSpendingAlertEvaluation(
            yearMonthJalali = yearMonthKey,
            monthTitleFa = monthTitleFa,
            totalSpendingToman = totalSpentToman,
            monthlySpendingLimitToman = totalLimitToman,
            remainingBudgetToman = remainingBudgetToman,
            overspentToman = overspentToman,
            utilizationPercent = utilizationPercent,
            highestReachedTier = highestTier,
            isHighestTierNotificationEnabled = isTierEnabled(highestTier),
            checkpoints = checkpoints,
            categoryAlerts = categoryAlerts,
            nextMilestoneTier = nextCheckpoint?.tier,
            amountToNextMilestoneToman = nextCheckpoint?.remainingToReachToman ?: 0L,
            notificationTitleFa = notifTitle,
            notificationShortTextFa = notifShort,
            expandedLinesFa = expandedLines
        )
    }
}

/**
 * Automated Android notification manager & WorkManager coordinator that monitors
 * the current month's budget data and alerts users when they reach 50%, 80%, and 100%
 * of their set monthly spending limit.
 */
object MonthlyBudgetSpendingAlertNotificationManager {

    const val CHANNEL_ID = "tarazino_monthly_budget_50_80_100_alerts"
    const val CHANNEL_NAME_FA = "هشدار خودکار ۵۰٪، ۸۰٪ و ۱۰۰٪ سقف بودجه ماهانه"
    const val CHANNEL_DESC_FA =
        "اعلان هوشمند هنگام رسیدن مجموع هزینه‌های ماه جاری به ۵۰٪، ۸۰٪ و ۱۰۰٪ سقف بودجه تعیین‌شده"
    const val PERIODIC_WORK_NAME = "tarazino_monthly_budget_50_80_100_periodic_worker"
    const val IMMEDIATE_WORK_NAME = "tarazino_monthly_budget_50_80_100_immediate_worker"
    const val NOTIFICATION_ID_BUDGET_MILESTONE = 140305
    internal const val WORK_KEY_FORCE_NOTIFY = "budget_milestone_force_notify"

    private const val PREFS_NAME = "tarazino_prefs_v1"
    private const val KEY_AUTO_ENABLED = "monthly_budget_milestone_auto_alerts_enabled"
    private const val KEY_ALERT_50_ENABLED = "monthly_budget_alert_50_enabled"
    private const val KEY_ALERT_80_ENABLED = "monthly_budget_alert_80_enabled"
    private const val KEY_ALERT_100_ENABLED = "monthly_budget_alert_100_enabled"
    private const val KEY_LAST_NOTIFIED_TIER_PREFIX = "monthly_budget_last_notified_tier_"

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

    fun isAutoBudgetAlertEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_ENABLED, true)
    }

    fun setAutoBudgetAlertEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
        if (enabled) {
            ensureChannelAndSchedulePeriodicWork(context)
        } else {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }
    }

    fun isTierAlertEnabled(context: Context, tierThresholdPercent: Int): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return when (tierThresholdPercent) {
            50 -> prefs.getBoolean(KEY_ALERT_50_ENABLED, true)
            80 -> prefs.getBoolean(KEY_ALERT_80_ENABLED, true)
            100 -> prefs.getBoolean(KEY_ALERT_100_ENABLED, true)
            else -> false
        }
    }

    fun setTierAlertEnabled(context: Context, tierThresholdPercent: Int, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = when (tierThresholdPercent) {
            50 -> KEY_ALERT_50_ENABLED
            80 -> KEY_ALERT_80_ENABLED
            100 -> KEY_ALERT_100_ENABLED
            else -> return
        }
        prefs.edit().putBoolean(key, enabled).apply()
    }

    fun getLastNotifiedTierPercentForMonth(context: Context, yearMonthJalali: String): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("$KEY_LAST_NOTIFIED_TIER_PREFIX$yearMonthJalali", 0)
    }

    fun setLastNotifiedTierPercentForMonth(
        context: Context,
        yearMonthJalali: String,
        tierThresholdPercent: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("$KEY_LAST_NOTIFIED_TIER_PREFIX$yearMonthJalali", tierThresholdPercent)
            .apply()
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

    fun buildPeriodicWorkRequest(): PeriodicWorkRequest {
        return PeriodicWorkRequestBuilder<MonthlyBudgetSpendingAlertWorker>(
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

    fun buildImmediateWorkRequest(forceNotify: Boolean = false): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<MonthlyBudgetSpendingAlertWorker>()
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
            if (!isAutoBudgetAlertEnabled(context)) {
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

    fun enqueueImmediateBudgetAlertCheck(context: Context, forceNotify: Boolean = false) {
        runCatching {
            ensureNotificationChannel(context)
            if (!forceNotify && !isAutoBudgetAlertEnabled(context)) return
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildImmediateWorkRequest(forceNotify = forceNotify)
            )
        }
    }

    suspend fun evaluateCurrentMonthFromDatabase(
        context: Context,
        targetYearMonthJalali: String? = null
    ): MonthlyBudgetSpendingAlertEvaluation {
        val db = TarazinoDatabase.getInstance(context)
        val dao = db.tarazinoDao()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val todayParsed = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
        val (year, month) = if (!targetYearMonthJalali.isNullOrBlank() && targetYearMonthJalali.length >= 7) {
            val parts = targetYearMonthJalali.split("/")
            val y = parts.getOrNull(0)?.toIntOrNull() ?: todayParsed.year
            val m = parts.getOrNull(1)?.toIntOrNull() ?: todayParsed.month
            y to m
        } else {
            todayParsed.year to todayParsed.month
        }

        val allCategories = dao.getAllBudgetCategoriesOnce()
        val recurringBills = dao.getAllRecurringBillsOnce()
        val activeAutoDeductBillsToman = recurringBills
            .filter { it.isActive && it.autoDeductFromBudget }
            .sumOf { it.monthlyEquivalentToman }

        val monthlyIncome = prefs.getLong("monthly_income_toman", 0L)
        val livingPercent = prefs.getInt("living_expense_percent", 50).coerceIn(20, 80)
        val fallbackLimit = if (monthlyIncome > 0L) (monthlyIncome * livingPercent) / 100L else 0L

        val currencyName = prefs.getString("currency_unit", CurrencyUnit.TOMAN.name) ?: CurrencyUnit.TOMAN.name
        val currencyUnit = runCatching { CurrencyUnit.valueOf(currencyName) }.getOrDefault(CurrencyUnit.TOMAN)
        val privacyMasked = prefs.getBoolean("privacy_mask_enabled", false)

        return MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = year,
            month = month,
            categories = allCategories,
            fallbackMonthlyLimitToman = fallbackLimit,
            fallbackMonthlySpentToman = activeAutoDeductBillsToman,
            enable50PercentAlert = isTierAlertEnabled(context, 50),
            enable80PercentAlert = isTierAlertEnabled(context, 80),
            enable100PercentAlert = isTierAlertEnabled(context, 100),
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    /**
     * Evaluates the current month's budget data and automatically posts a notification
     * when the user reaches or escalates to 50%, 80%, or 100% of their monthly spending limit.
     * Also resets the tracked tier down if the user increases their budget limit or reduces spending.
     */
    suspend fun evaluateAndNotifyOnBudgetChange(
        context: Context,
        targetYearMonthJalali: String? = null,
        forceNotify: Boolean = false
    ): MonthlyBudgetSpendingAlertEvaluation {
        ensureNotificationChannel(context)
        val evaluation = evaluateCurrentMonthFromDatabase(context, targetYearMonthJalali)
        val lastNotifiedTierPct = getLastNotifiedTierPercentForMonth(context, evaluation.yearMonthJalali)
        val currentTierPct = evaluation.highestReachedTier.thresholdPercent

        // If user lowered spending or raised their budget limit below the previously notified tier,
        // update the watermark so crossing the threshold again in the future will re-alert.
        if (currentTierPct < lastNotifiedTierPct) {
            setLastNotifiedTierPercentForMonth(context, evaluation.yearMonthJalali, currentTierPct)
        }

        val shouldDispatch = if (forceNotify) {
            true
        } else {
            isAutoBudgetAlertEnabled(context) &&
                evaluation.shouldNotify &&
                currentTierPct > lastNotifiedTierPct
        }

        if (shouldDispatch) {
            val posted = postBudgetMilestoneNotification(
                context = context,
                evaluation = evaluation,
                forceEvenIfBelow50 = forceNotify
            )
            if (posted && currentTierPct > 0) {
                setLastNotifiedTierPercentForMonth(context, evaluation.yearMonthJalali, currentTierPct)
            }
        }
        return evaluation
    }

    fun postBudgetMilestoneNotification(
        context: Context,
        evaluation: MonthlyBudgetSpendingAlertEvaluation,
        forceEvenIfBelow50: Boolean = false
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false
        if (!evaluation.shouldNotify && !forceEvenIfBelow50) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BUDGET_MILESTONE,
            launchIntent,
            pendingFlags
        )

        val bigText = if (evaluation.expandedLinesFa.isNotEmpty()) {
            buildString {
                appendLine(evaluation.notificationShortTextFa)
                evaluation.expandedLinesFa.forEach { line ->
                    appendLine(line)
                }
            }.trim()
        } else {
            evaluation.notificationShortTextFa
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(evaluation.notificationTitleFa)
            .setContentText(evaluation.notificationShortTextFa)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(evaluation.notificationTitleFa)
                    .bigText(bigText)
                    .setSummaryText("پایش خودکار بودجه • ${evaluation.monthTitleFa}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return try {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID_BUDGET_MILESTONE,
                builder.build()
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

/**
 * WorkManager background worker that evaluates the current month's Room budget categories
 * and posts 50% / 80% / 100% spending limit notifications.
 */
class MonthlyBudgetSpendingAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val forceNotify = inputData.getBoolean(
                MonthlyBudgetSpendingAlertNotificationManager.WORK_KEY_FORCE_NOTIFY,
                false
            )
            MonthlyBudgetSpendingAlertNotificationManager.evaluateAndNotifyOnBudgetChange(
                context = applicationContext,
                forceNotify = forceNotify
            )
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}
