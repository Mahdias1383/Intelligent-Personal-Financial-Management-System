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
import com.example.data.SavingsGoalEntity
import com.example.data.TarazinoDatabase
import com.example.work.TarazinoWorkConstraints
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Risk classification for a recurring monthly savings goal based on the user's current
 * deposit pace versus the elapsed fraction of the current Shamsi (Jalali) month.
 */
enum class SavingsPaceRiskLevel(
    val badgeFa: String,
    val colorHex: Long,
    val isOnTrackToMiss: Boolean,
    val isCritical: Boolean
) {
    GOAL_ACHIEVED(
        badgeFa = "هدف ماه محقق شد",
        colorHex = 0xFF2EA87E,
        isOnTrackToMiss = false,
        isCritical = false
    ),
    EARLY_MONTH_GRACE(
        badgeFa = "آغاز ماه شمسی",
        colorHex = 0xFF4DA3B8,
        isOnTrackToMiss = false,
        isCritical = false
    ),
    ON_TRACK(
        badgeFa = "همگام با برنامه",
        colorHex = 0xFF35B8AB,
        isOnTrackToMiss = false,
        isCritical = false
    ),
    AT_RISK_BEHIND_PACE(
        badgeFa = "عقب از سرعت هدف",
        colorHex = 0xFFDAB978,
        isOnTrackToMiss = true,
        isCritical = false
    ),
    CRITICAL_LIKELY_TO_MISS(
        badgeFa = "خطر از دست رفتن هدف",
        colorHex = 0xFFD96B6B,
        isOnTrackToMiss = true,
        isCritical = true
    )
}

/**
 * Input descriptor for any recurring monthly savings goal (either the primary monthly
 * savings goal in user preferences or an individual custom SavingsGoalEntity with a
 * positive recurring monthly contribution target).
 */
data class RecurringMonthlySavingsGoalInput(
    val goalKey: String,
    val titleFa: String,
    val monthlyTargetToman: Long,
    val depositedThisMonthToman: Long,
    val isPrimaryMonthlyGoal: Boolean = false
)

/**
 * Detailed pace projection and catch-up recommendation for a single recurring monthly
 * savings goal.
 */
data class SavingsGoalPaceAssessment(
    val goalKey: String,
    val titleFa: String,
    val isPrimaryMonthlyGoal: Boolean,
    val monthlyTargetToman: Long,
    val depositedThisMonthToman: Long,
    val remainingToTargetToman: Long,
    val expectedDepositedByTodayToman: Long,
    val currentDailyPaceToman: Long,
    val targetDailyPaceToman: Long,
    val projectedMonthEndToman: Long,
    val projectedShortfallToman: Long,
    val requiredCatchUpDailyToman: Long,
    val actualProgressPercent: Int,
    val expectedProgressByTodayPercent: Int,
    val paceDeficitPercent: Int,
    val daysElapsedInMonth: Int,
    val daysRemainingInMonth: Int,
    val monthLengthDays: Int,
    val riskLevel: SavingsPaceRiskLevel,
    val isOnTrackToBeMissed: Boolean,
    val summaryLineFa: String
)

/**
 * Aggregated evaluation result across all recurring monthly savings goals for the active
 * Shamsi month, including formatted Persian notification copy and deduplication signature.
 */
data class MonthlySavingsPaceEvaluationSummary(
    val todayJalali: String,
    val yearMonthJalali: String,
    val shamsiMonthNameFa: String,
    val daysElapsedInMonth: Int,
    val daysRemainingInMonth: Int,
    val monthLengthDays: Int,
    val minDayOfMonthToAlert: Int,
    val paceLagTolerancePercent: Int,
    val assessments: List<SavingsGoalPaceAssessment>,
    val atRiskAssessments: List<SavingsGoalPaceAssessment>,
    val criticalAssessments: List<SavingsGoalPaceAssessment>,
    val totalMonthlyTargetToman: Long,
    val totalDepositedThisMonthToman: Long,
    val totalProjectedShortfallToman: Long,
    val shouldNotify: Boolean,
    val hasCriticalRisk: Boolean,
    val alertSignature: String,
    val notificationTitleFa: String,
    val notificationShortTextFa: String,
    val expandedLinesFa: List<String>
)

/**
 * Pure Kotlin domain evaluator (zero Android framework dependencies for fast JVM unit tests)
 * that analyzes deposit pace for recurring monthly savings goals and determines when a goal
 * is on track to be missed before the end of the Shamsi month.
 */
object MonthlySavingsPaceNotificationEvaluator {

    const val DEFAULT_PACE_LAG_TOLERANCE_PERCENT = 15
    const val DEFAULT_MIN_DAY_OF_MONTH_TO_ALERT = 5
    const val CRITICAL_PACE_DEFICIT_PERCENT = 40
    const val LATE_MONTH_URGENCY_DAYS_REMAINING = 5

    val SUPPORTED_TOLERANCE_PERCENTS: List<Int> = listOf(10, 15, 20, 25)
    val SUPPORTED_START_DAYS: List<Int> = listOf(3, 5, 10, 15)

    private const val LEDGER_HEADER_PREFIX = "YEAR_MONTH="

    fun extractYearMonthJalali(dateJalali: String): String {
        val parsed = JalaliCalendarEngine.parseJalali(dateJalali)
        val mm = parsed.month.toString().padStart(2, '0')
        return "${parsed.year}/$mm"
    }

    /**
     * Pure Kotlin serializer for per-Shamsi-month custom goal deposits.
     * Avoids `org.json` so JVM unit tests run without Android runtime stubs.
     */
    fun serializeMonthlyDepositLedger(
        yearMonthJalali: String,
        depositsByGoalId: Map<Long, Long>
    ): String {
        val sb = StringBuilder()
        sb.append(LEDGER_HEADER_PREFIX).append(yearMonthJalali.trim())
        depositsByGoalId.entries
            .sortedBy { it.key }
            .forEach { (goalId, amount) ->
                if (goalId > 0L && amount > 0L) {
                    sb.append('\n').append(goalId).append('|').append(amount)
                }
            }
        return sb.toString()
    }

    /**
     * Restores the per-goal monthly deposit ledger for [currentYearMonthJalali].
     * Automatically resets to an empty map whenever a new Shamsi month begins.
     */
    fun deserializeMonthlyDepositLedger(
        raw: String?,
        currentYearMonthJalali: String
    ): Map<Long, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return emptyMap()
        val header = lines.first()
        if (!header.startsWith(LEDGER_HEADER_PREFIX)) return emptyMap()
        val storedYearMonth = header.removePrefix(LEDGER_HEADER_PREFIX).trim()
        if (storedYearMonth != currentYearMonthJalali.trim()) {
            return emptyMap()
        }
        val result = linkedMapOf<Long, Long>()
        lines.drop(1).forEach { line ->
            val sep = line.indexOf('|')
            if (sep > 0 && sep < line.lastIndex) {
                val goalId = line.substring(0, sep).toLongOrNull()
                val amount = line.substring(sep + 1).toLongOrNull()
                if (goalId != null && goalId > 0L && amount != null && amount > 0L) {
                    result[goalId] = amount
                }
            }
        }
        return result
    }

    fun evaluateSingleGoalPace(
        goal: RecurringMonthlySavingsGoalInput,
        minDayOfMonthToAlert: Int = DEFAULT_MIN_DAY_OF_MONTH_TO_ALERT,
        paceLagTolerancePercent: Int = DEFAULT_PACE_LAG_TOLERANCE_PERCENT,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): SavingsGoalPaceAssessment {
        val parsed = JalaliCalendarEngine.parseJalali(todayJalali)
        val monthLengthDays = JalaliCalendarEngine.getJalaliMonthLength(parsed.year, parsed.month).coerceIn(29, 31)
        val daysElapsed = parsed.day.coerceIn(1, monthLengthDays)
        val daysRemaining = (monthLengthDays - daysElapsed).coerceAtLeast(0)

        val safeTolerance = paceLagTolerancePercent.coerceIn(5, 50)
        val safeMinDay = minDayOfMonthToAlert.coerceIn(1, 25)
        val safeTarget = goal.monthlyTargetToman.coerceAtLeast(1L)
        val safeDeposited = goal.depositedThisMonthToman.coerceAtLeast(0L)
        val remaining = (safeTarget - safeDeposited).coerceAtLeast(0L)

        val actualPct = ((safeDeposited.toDouble() * 100.0) / safeTarget.toDouble())
            .roundToInt()
            .coerceIn(0, 999)
        val expectedProgressPct = ((daysElapsed.toDouble() / monthLengthDays.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        val expectedDepositedByToday = ((safeTarget.toDouble() * daysElapsed.toDouble()) / monthLengthDays.toDouble())
            .roundToLong()

        val exactDailyPace = safeDeposited.toDouble() / daysElapsed.toDouble()
        val currentDailyPace = exactDailyPace.roundToLong()
        val targetDailyPace = ceil(safeTarget.toDouble() / monthLengthDays.toDouble()).toLong()
        val projectedMonthEnd = (exactDailyPace * monthLengthDays.toDouble()).roundToLong()
        val projectedShortfall = (safeTarget - projectedMonthEnd).coerceAtLeast(0L)

        val paceDeficitPct = ((projectedShortfall.toDouble() / safeTarget.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val requiredCatchUpDaily = when {
            remaining <= 0L -> 0L
            daysRemaining > 0 -> ceil(remaining.toDouble() / daysRemaining.toDouble()).toLong()
            else -> remaining
        }

        val riskLevel = when {
            safeDeposited >= safeTarget -> SavingsPaceRiskLevel.GOAL_ACHIEVED
            daysElapsed < safeMinDay -> SavingsPaceRiskLevel.EARLY_MONTH_GRACE
            paceDeficitPct >= CRITICAL_PACE_DEFICIT_PERCENT -> SavingsPaceRiskLevel.CRITICAL_LIKELY_TO_MISS
            daysRemaining <= LATE_MONTH_URGENCY_DAYS_REMAINING && paceDeficitPct >= safeTolerance -> {
                SavingsPaceRiskLevel.CRITICAL_LIKELY_TO_MISS
            }
            daysRemaining == 0 && remaining > 0L -> SavingsPaceRiskLevel.CRITICAL_LIKELY_TO_MISS
            paceDeficitPct >= safeTolerance -> SavingsPaceRiskLevel.AT_RISK_BEHIND_PACE
            else -> SavingsPaceRiskLevel.ON_TRACK
        }

        val projectedFmt = PersianCurrencyEngine.formatAmount(
            amountToman = projectedMonthEnd,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val shortfallFmt = PersianCurrencyEngine.formatAmount(
            amountToman = projectedShortfall,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val catchUpFmt = PersianCurrencyEngine.formatAmount(
            amountToman = requiredCatchUpDaily,
            unit = currencyUnit,
            includeUnit = true,
            privacyMasked = privacyMasked
        )
        val deficitFa = PersianCurrencyEngine.toPersianDigits(paceDeficitPct.toString())
        val actualFa = PersianCurrencyEngine.toPersianDigits(actualPct.toString())
        val expectedFa = PersianCurrencyEngine.toPersianDigits(expectedProgressPct.toString())
        val remDaysFa = PersianCurrencyEngine.toPersianDigits(daysRemaining.toString())

        val summaryLineFa = when (riskLevel) {
            SavingsPaceRiskLevel.GOAL_ACHIEVED ->
                "«${goal.titleFa}»: هدف ماهانه به طور کامل محقق شد ($actualFa٪)."
            SavingsPaceRiskLevel.EARLY_MONTH_GRACE ->
                "«${goal.titleFa}»: در روزهای ابتدایی ماه هستیم؛ پایش سرعت واریز از روز ${PersianCurrencyEngine.toPersianDigits(safeMinDay.toString())} فعال می‌شود."
            SavingsPaceRiskLevel.ON_TRACK ->
                "«${goal.titleFa}»: پیشرفت $actualFa٪ (الگوی امروز $expectedFa٪) — با روند فعلی به هدف ماه می‌رسید."
            SavingsPaceRiskLevel.AT_RISK_BEHIND_PACE ->
                "«${goal.titleFa}»: عقب‌تر از سرعت هدف ($deficitFa٪ کسری پیش‌بینی‌شده، حدود $shortfallFmt) — برای جبران در $remDaysFa روز باقی‌مانده روزی $catchUpFmt واریز کنید."
            SavingsPaceRiskLevel.CRITICAL_LIKELY_TO_MISS ->
                "«${goal.titleFa}»: خطر جدی از دست رفتن هدف! برآورد پایان ماه $projectedFmt (کسری $shortfallFmt) — نیاز به واریز روزانه $catchUpFmt."
        }

        return SavingsGoalPaceAssessment(
            goalKey = goal.goalKey,
            titleFa = goal.titleFa.trim().ifBlank { "هدف پس‌انداز ماهانه" },
            isPrimaryMonthlyGoal = goal.isPrimaryMonthlyGoal,
            monthlyTargetToman = safeTarget,
            depositedThisMonthToman = safeDeposited,
            remainingToTargetToman = remaining,
            expectedDepositedByTodayToman = expectedDepositedByToday,
            currentDailyPaceToman = currentDailyPace,
            targetDailyPaceToman = targetDailyPace,
            projectedMonthEndToman = projectedMonthEnd,
            projectedShortfallToman = projectedShortfall,
            requiredCatchUpDailyToman = requiredCatchUpDaily,
            actualProgressPercent = actualPct,
            expectedProgressByTodayPercent = expectedProgressPct,
            paceDeficitPercent = paceDeficitPct,
            daysElapsedInMonth = daysElapsed,
            daysRemainingInMonth = daysRemaining,
            monthLengthDays = monthLengthDays,
            riskLevel = riskLevel,
            isOnTrackToBeMissed = riskLevel.isOnTrackToMiss,
            summaryLineFa = summaryLineFa
        )
    }

    fun evaluateRecurringGoalsPace(
        goals: List<RecurringMonthlySavingsGoalInput>,
        minDayOfMonthToAlert: Int = DEFAULT_MIN_DAY_OF_MONTH_TO_ALERT,
        paceLagTolerancePercent: Int = DEFAULT_PACE_LAG_TOLERANCE_PERCENT,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        privacyMasked: Boolean = false
    ): MonthlySavingsPaceEvaluationSummary {
        val parsed = JalaliCalendarEngine.parseJalali(todayJalali)
        val monthLengthDays = JalaliCalendarEngine.getJalaliMonthLength(parsed.year, parsed.month).coerceIn(29, 31)
        val daysElapsed = parsed.day.coerceIn(1, monthLengthDays)
        val daysRemaining = (monthLengthDays - daysElapsed).coerceAtLeast(0)
        val yearMonthJalali = extractYearMonthJalali(todayJalali)
        val shamsiMonthNameFa = JalaliCalendarEngine.getMonthName(parsed.month)

        val validGoals = goals.filter { it.monthlyTargetToman > 0L }
        val assessments = validGoals.map { goal ->
            evaluateSingleGoalPace(
                goal = goal,
                minDayOfMonthToAlert = minDayOfMonthToAlert,
                paceLagTolerancePercent = paceLagTolerancePercent,
                todayJalali = todayJalali,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )
        }

        val atRisk = assessments
            .filter { it.isOnTrackToBeMissed }
            .sortedByDescending { it.paceDeficitPercent }
        val critical = atRisk.filter { it.riskLevel.isCritical }
        val totalTarget = assessments.sumOf { it.monthlyTargetToman }
        val totalDeposited = assessments.sumOf { it.depositedThisMonthToman }
        val totalProjectedShortfall = atRisk.sumOf { it.projectedShortfallToman }
        val shouldNotify = atRisk.isNotEmpty()
        val hasCriticalRisk = critical.isNotEmpty()

        val alertSignature = atRisk.joinToString(separator = ";") {
            "${it.goalKey}:${it.riskLevel.name}"
        }

        val notificationTitleFa: String
        val notificationShortTextFa: String
        val expandedLinesFa = mutableListOf<String>()

        if (atRisk.isNotEmpty()) {
            val primaryAtRisk = atRisk.first()
            val shortfallFmt = PersianCurrencyEngine.formatAmount(
                amountToman = primaryAtRisk.projectedShortfallToman,
                unit = currencyUnit,
                includeUnit = true,
                privacyMasked = privacyMasked
            )
            val catchUpFmt = PersianCurrencyEngine.formatAmount(
                amountToman = primaryAtRisk.requiredCatchUpDailyToman,
                unit = currencyUnit,
                includeUnit = true,
                privacyMasked = privacyMasked
            )
            val atRiskCountFa = PersianCurrencyEngine.toPersianDigits(atRisk.size.toString())

            notificationTitleFa = when {
                atRisk.size == 1 && hasCriticalRisk ->
                    "هشدار فوری: خطر از دست رفتن هدف «${primaryAtRisk.titleFa}»"
                atRisk.size == 1 ->
                    "هشدار سرعت واریز: عقب‌ماندگی از هدف «${primaryAtRisk.titleFa}»"
                hasCriticalRisk ->
                    "هشدار فوری: $atRiskCountFa هدف پس‌انداز ماهانه در معرض از دست رفتن"
                else ->
                    "هشدار سرعت پس‌انداز: $atRiskCountFa هدف ماهانه عقب‌تر از برنامه"
            }

            notificationShortTextFa = if (atRisk.size == 1) {
                "با روند فعلی، پایان $shamsiMonthNameFa حدود $shortfallFmt کسری خواهید داشت؛ برای جبران روزی $catchUpFmt واریز کنید."
            } else {
                val totalShortfallFmt = PersianCurrencyEngine.formatAmount(
                    amountToman = totalProjectedShortfall,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                )
                "مجموع کسری پیش‌بینی‌شده پایان $shamsiMonthNameFa: $totalShortfallFmt در $atRiskCountFa هدف پس‌انداز ماهانه."
            }

            atRisk.forEach { assessment ->
                expandedLinesFa.add("• ${assessment.summaryLineFa}")
            }
            expandedLinesFa.add(
                "روز ${PersianCurrencyEngine.toPersianDigits(daysElapsed.toString())} از ${PersianCurrencyEngine.toPersianDigits(monthLengthDays.toString())} $shamsiMonthNameFa (${PersianCurrencyEngine.toPersianDigits(daysRemaining.toString())} روز تا پایان ماه)"
            )
        } else if (assessments.isEmpty()) {
            notificationTitleFa = "پایش سرعت پس‌انداز ماهانه ($shamsiMonthNameFa)"
            notificationShortTextFa = "هنوز هدف پس‌انداز ماهانه فعالی تعریف نشده است."
            expandedLinesFa.add("برای دریافت هشدار هوشمند عقب‌ماندگی، یک هدف پس‌انداز ماهانه با مبلغ هدف مشخص ثبت کنید.")
        } else if (assessments.all { it.riskLevel == SavingsPaceRiskLevel.GOAL_ACHIEVED }) {
            notificationTitleFa = "عالی! تمام اهداف پس‌انداز $shamsiMonthNameFa محقق شد"
            notificationShortTextFa = "تمام اهداف پس‌انداز ماهانه شما پیش از پایان ماه تکمیل شده‌اند."
            assessments.forEach { expandedLinesFa.add("• ${it.summaryLineFa}") }
        } else {
            notificationTitleFa = "سرعت پس‌انداز $shamsiMonthNameFa روی برنامه است"
            notificationShortTextFa = "بر اساس سرعت واریز فعلی، تمام اهداف پس‌انداز ماهانه شما در مسیر تحقق هستند."
            assessments.forEach { expandedLinesFa.add("• ${it.summaryLineFa}") }
        }

        return MonthlySavingsPaceEvaluationSummary(
            todayJalali = todayJalali,
            yearMonthJalali = yearMonthJalali,
            shamsiMonthNameFa = shamsiMonthNameFa,
            daysElapsedInMonth = daysElapsed,
            daysRemainingInMonth = daysRemaining,
            monthLengthDays = monthLengthDays,
            minDayOfMonthToAlert = minDayOfMonthToAlert.coerceIn(1, 25),
            paceLagTolerancePercent = paceLagTolerancePercent.coerceIn(5, 50),
            assessments = assessments,
            atRiskAssessments = atRisk,
            criticalAssessments = critical,
            totalMonthlyTargetToman = totalTarget,
            totalDepositedThisMonthToman = totalDeposited,
            totalProjectedShortfallToman = totalProjectedShortfall,
            shouldNotify = shouldNotify,
            hasCriticalRisk = hasCriticalRisk,
            alertSignature = alertSignature,
            notificationTitleFa = notificationTitleFa,
            notificationShortTextFa = notificationShortTextFa,
            expandedLinesFa = expandedLinesFa
        )
    }
}

/**
 * Manages preferences, monthly custom-goal deposit tracking, Android notification channel,
 * daily deduplication guard, and WorkManager scheduling for recurring monthly savings pace alerts.
 */
object MonthlySavingsPaceNotificationManager {

    const val PREFS_NAME = "tarazino_prefs_v1"
    const val CHANNEL_ID = "tarazino_savings_pace_miss_alerts"
    private const val CHANNEL_NAME_FA = "هشدار عقب‌ماندگی هدف پس‌انداز ماهانه"
    private const val CHANNEL_DESC_FA =
        "اعلان هوشمند هنگامی که بر اساس سرعت واریز فعلی، هدف پس‌انداز ماهانه در معرض از دست رفتن باشد"

    const val NOTIFICATION_ID_SAVINGS_PACE_RISK = 140304

    const val PERIODIC_WORK_NAME = "tarazino_savings_pace_periodic_worker"
    const val IMMEDIATE_WORK_NAME = "tarazino_savings_pace_immediate_worker"
    const val WORK_KEY_FORCE_NOTIFY = "force_savings_pace_notify"

    private const val KEY_PACE_ALERT_ENABLED = "savings_pace_miss_alert_enabled_v1"
    private const val KEY_PACE_LAG_TOLERANCE_PERCENT = "savings_pace_lag_tolerance_pct_v1"
    private const val KEY_MIN_DAY_OF_MONTH_TO_ALERT = "savings_pace_min_day_of_month_v1"
    private const val KEY_CUSTOM_GOAL_MONTHLY_DEPOSITS = "savings_pace_custom_monthly_deposits_v1"
    private const val KEY_LAST_NOTIFIED_JALALI_DATE = "savings_pace_last_notified_date_v1"
    private const val KEY_LAST_NOTIFIED_SIGNATURE = "savings_pace_last_notified_sig_v1"

    fun isPaceAlertEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PACE_ALERT_ENABLED, true)
    }

    fun setPaceAlertEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PACE_ALERT_ENABLED, enabled).apply()
        if (enabled) {
            ensureChannelAndSchedulePeriodicWork(context)
        } else {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }
    }

    fun getPaceLagTolerancePercent(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(
            KEY_PACE_LAG_TOLERANCE_PERCENT,
            MonthlySavingsPaceNotificationEvaluator.DEFAULT_PACE_LAG_TOLERANCE_PERCENT
        ).coerceIn(5, 50)
    }

    fun setPaceLagTolerancePercent(context: Context, percent: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_PACE_LAG_TOLERANCE_PERCENT, percent.coerceIn(5, 50))
            .apply()
    }

    fun getMinDayOfMonthToAlert(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(
            KEY_MIN_DAY_OF_MONTH_TO_ALERT,
            MonthlySavingsPaceNotificationEvaluator.DEFAULT_MIN_DAY_OF_MONTH_TO_ALERT
        ).coerceIn(1, 25)
    }

    fun setMinDayOfMonthToAlert(context: Context, dayOfMonth: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_MIN_DAY_OF_MONTH_TO_ALERT, dayOfMonth.coerceIn(1, 25))
            .apply()
    }

    /**
     * Records a deposit toward a custom [SavingsGoalEntity] for the current Shamsi month so
     * its recurring monthly contribution pace can be evaluated accurately.
     */
    fun recordCustomGoalMonthlyDeposit(
        context: Context,
        goalId: Long,
        deltaToman: Long,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ) {
        if (goalId <= 0L || deltaToman <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val yearMonth = MonthlySavingsPaceNotificationEvaluator.extractYearMonthJalali(todayJalali)
        val currentMap = MonthlySavingsPaceNotificationEvaluator.deserializeMonthlyDepositLedger(
            raw = prefs.getString(KEY_CUSTOM_GOAL_MONTHLY_DEPOSITS, null),
            currentYearMonthJalali = yearMonth
        ).toMutableMap()
        val updated = (currentMap[goalId] ?: 0L) + deltaToman
        currentMap[goalId] = updated.coerceAtLeast(0L)
        val serialized = MonthlySavingsPaceNotificationEvaluator.serializeMonthlyDepositLedger(
            yearMonthJalali = yearMonth,
            depositsByGoalId = currentMap
        )
        prefs.edit().putString(KEY_CUSTOM_GOAL_MONTHLY_DEPOSITS, serialized).apply()
    }

    fun getCustomGoalMonthlyDepositsMap(
        context: Context,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): Map<Long, Long> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val yearMonth = MonthlySavingsPaceNotificationEvaluator.extractYearMonthJalali(todayJalali)
        return MonthlySavingsPaceNotificationEvaluator.deserializeMonthlyDepositLedger(
            raw = prefs.getString(KEY_CUSTOM_GOAL_MONTHLY_DEPOSITS, null),
            currentYearMonthJalali = yearMonth
        )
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

    fun buildPeriodicWorkRequest(): PeriodicWorkRequest {
        return PeriodicWorkRequestBuilder<MonthlySavingsPaceNotificationWorker>(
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
        return OneTimeWorkRequestBuilder<MonthlySavingsPaceNotificationWorker>()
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
            if (!isPaceAlertEnabled(context)) {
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

    fun enqueueBackgroundPaceCheck(
        context: Context,
        forceEvenIfOnTrack: Boolean = false
    ) {
        runCatching {
            ensureNotificationChannel(context)
            if (!forceEvenIfOnTrack && !isPaceAlertEnabled(context)) return
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildImmediateWorkRequest(forceNotify = forceEvenIfOnTrack)
            )
        }
    }

    /**
     * Evaluates both the primary recurring monthly savings goal (from SharedPreferences) and
     * all active custom savings goals with a positive recurring monthly target.
     */
    fun evaluateFromLocalState(
        context: Context,
        customSavingsGoals: List<SavingsGoalEntity>,
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): MonthlySavingsPaceEvaluationSummary {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val primaryTitle = prefs.getString("monthly_savings_goal_title", "پس‌انداز و ذخیره طلایی ماه")
            ?.ifBlank { "پس‌انداز و ذخیره طلایی ماه" }
            ?: "پس‌انداز و ذخیره طلایی ماه"
        val primaryTarget = prefs.getLong("monthly_savings_target_toman", 0L)
        val primarySaved = prefs.getLong("monthly_savings_saved_toman", 0L)

        val currencyName = prefs.getString("currency_unit", CurrencyUnit.TOMAN.name)
            ?: CurrencyUnit.TOMAN.name
        val currencyUnit = runCatching { CurrencyUnit.valueOf(currencyName) }
            .getOrDefault(CurrencyUnit.TOMAN)
        val privacyMasked = prefs.getBoolean("privacy_mask_enabled", false)

        val customDepositsMap = getCustomGoalMonthlyDepositsMap(context, todayJalali)
        val inputs = mutableListOf<RecurringMonthlySavingsGoalInput>()

        if (primaryTarget > 0L) {
            inputs.add(
                RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = primaryTitle,
                    monthlyTargetToman = primaryTarget,
                    depositedThisMonthToman = primarySaved,
                    isPrimaryMonthlyGoal = true
                )
            )
        }

        customSavingsGoals
            .filter { it.monthlyContributionTargetToman > 0L && it.savedAmountToman < it.targetAmountToman }
            .forEach { goal ->
                val remainingOverall = (goal.targetAmountToman - goal.savedAmountToman).coerceAtLeast(0L)
                val effectiveMonthlyTarget = minOf(goal.monthlyContributionTargetToman, remainingOverall)
                if (effectiveMonthlyTarget > 0L) {
                    inputs.add(
                        RecurringMonthlySavingsGoalInput(
                            goalKey = "custom_goal_${goal.id}",
                            titleFa = goal.title,
                            monthlyTargetToman = effectiveMonthlyTarget,
                            depositedThisMonthToman = customDepositsMap[goal.id] ?: 0L,
                            isPrimaryMonthlyGoal = false
                        )
                    )
                }
            }

        return MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = inputs,
            minDayOfMonthToAlert = getMinDayOfMonthToAlert(context),
            paceLagTolerancePercent = getPaceLagTolerancePercent(context),
            todayJalali = todayJalali,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    private fun shouldSkipDuplicateToday(
        context: Context,
        summary: MonthlySavingsPaceEvaluationSummary
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastDate = prefs.getString(KEY_LAST_NOTIFIED_JALALI_DATE, null)
        val lastSig = prefs.getString(KEY_LAST_NOTIFIED_SIGNATURE, null)
        return lastDate == summary.todayJalali && lastSig == summary.alertSignature
    }

    private fun markNotifiedToday(
        context: Context,
        summary: MonthlySavingsPaceEvaluationSummary
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_NOTIFIED_JALALI_DATE, summary.todayJalali)
            .putString(KEY_LAST_NOTIFIED_SIGNATURE, summary.alertSignature)
            .apply()
    }

    fun evaluateAndNotifyIfOnTrackToMiss(
        context: Context,
        customSavingsGoals: List<SavingsGoalEntity>,
        forceEvenIfOnTrack: Boolean = false
    ): Boolean {
        ensureNotificationChannel(context)
        if (!forceEvenIfOnTrack && !isPaceAlertEnabled(context)) {
            return false
        }
        val summary = evaluateFromLocalState(
            context = context,
            customSavingsGoals = customSavingsGoals
        )
        return postPaceRiskNotification(
            context = context,
            summary = summary,
            forceEvenIfOnTrack = forceEvenIfOnTrack
        )
    }

    fun postPaceRiskNotification(
        context: Context,
        summary: MonthlySavingsPaceEvaluationSummary,
        forceEvenIfOnTrack: Boolean = false
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false
        if (!summary.shouldNotify && !forceEvenIfOnTrack) return false
        if (!forceEvenIfOnTrack && shouldSkipDuplicateToday(context, summary)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_SAVINGS_PACE_RISK,
            launchIntent,
            pendingFlags
        )

        val bigText = if (summary.expandedLinesFa.isNotEmpty()) {
            summary.expandedLinesFa.joinToString(separator = "\n")
        } else {
            summary.notificationShortTextFa
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(summary.notificationTitleFa)
            .setContentText(summary.notificationShortTextFa)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(summary.notificationTitleFa)
                    .bigText(bigText)
                    .setSummaryText("پایش سرعت پس‌انداز • ${summary.shamsiMonthNameFa}")
            )
            .setPriority(
                if (summary.hasCriticalRisk) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        return try {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID_SAVINGS_PACE_RISK,
                builder.build()
            )
            if (summary.shouldNotify) {
                markNotifiedToday(context, summary)
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

/**
 * Jetpack WorkManager background worker dedicated to evaluating recurring monthly savings
 * deposit pace and notifying the user when any goal is on track to be missed.
 */
class MonthlySavingsPaceNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val forceNotify = inputData.getBoolean(
                MonthlySavingsPaceNotificationManager.WORK_KEY_FORCE_NOTIFY,
                false
            )
            if (forceNotify || MonthlySavingsPaceNotificationManager.isPaceAlertEnabled(applicationContext)) {
                val customGoals = TarazinoDatabase
                    .getInstance(applicationContext)
                    .tarazinoDao()
                    .getAllSavingsGoalsOnce()
                MonthlySavingsPaceNotificationManager.evaluateAndNotifyIfOnTrackToMiss(
                    context = applicationContext,
                    customSavingsGoals = customGoals,
                    forceEvenIfOnTrack = forceNotify
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount >= 2) Result.failure() else Result.retry()
        }
    }
}
