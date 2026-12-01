package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.FirebaseAiBudgetForecastService
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.InstallmentEntity
import com.example.data.MonthlyMilestoneExpenseAggregate
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.domain.AiRemainingMonthBudgetForecastEngine
import com.example.domain.AiRemainingMonthBudgetForecastReport
import com.example.domain.CategoryVelocityForecastItem
import com.example.domain.ConnectivityPrivacyEngine
import com.example.domain.GeminiBudgetForecastUiState
import com.example.domain.OnlineServiceInputsState
import com.example.domain.RemainingMonthForecastVerdict
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * AI-Driven Remaining-Month Budget Forecasting Card.
 * Analyzes historical spending patterns across past months, current daily burn rate,
 * recurring monthly bills, and upcoming installments to predict whether the user will
 * stay within their monthly budget for the remaining days of the current Persian month.
 * Includes interactive trajectory chart, What-If daily burn rate simulator, and live
 * Firebase AI Logic (Gemini) deep forecast analysis.
 */
@Composable
fun AiRemainingMonthBudgetForecastCard(
    budgetCategories: List<BudgetCategoryEntity>,
    recurringBills: List<RecurringBillEntity> = emptyList(),
    historicalMilestoneExpenses: List<MonthlyMilestoneExpenseAggregate> = emptyList(),
    installments: List<InstallmentEntity> = emptyList(),
    obligations: List<ObligationEntity> = emptyList(),
    monthlyIncomeToman: Long = 0L,
    livingExpensePercent: Int = 50,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onlineInputs: OnlineServiceInputsState = ConnectivityPrivacyEngine.defaultOnlineInputs(),
    targetYear: Int? = null,
    targetMonth: Int? = null,
    onOpenBudgetTracker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val coroutineScope = rememberCoroutineScope()
    val aiForecastService = remember { FirebaseAiBudgetForecastService() }

    val forecastReport: AiRemainingMonthBudgetForecastReport = remember(
        budgetCategories,
        recurringBills,
        historicalMilestoneExpenses,
        installments,
        obligations,
        monthlyIncomeToman,
        livingExpensePercent,
        targetYear,
        targetMonth
    ) {
        AiRemainingMonthBudgetForecastEngine.analyzeRemainingMonthForecast(
            budgetCategories = budgetCategories,
            recurringBills = recurringBills,
            historicalMilestoneExpenses = historicalMilestoneExpenses,
            installments = installments,
            obligations = obligations,
            monthlyIncomeToman = monthlyIncomeToman,
            livingExpensePercent = livingExpensePercent,
            todayJalali = JalaliCalendarEngine.todayJalali(),
            targetYear = targetYear,
            targetMonth = targetMonth
        )
    }

    // Interactive What-If daily burn adjustment percentage (-50% to +20%)
    var dailyBurnAdjustmentPercent by remember(forecastReport.yearMonthJalali) {
        mutableFloatStateOf(0f)
    }
    var geminiState by remember(forecastReport.yearMonthJalali) {
        mutableStateOf<GeminiBudgetForecastUiState>(GeminiBudgetForecastUiState.Idle)
    }

    val adjustmentFactor = remember(dailyBurnAdjustmentPercent) {
        (1f + (dailyBurnAdjustmentPercent / 100f)).coerceIn(0.40f, 1.30f)
    }
    val simulatedDailyBurnToman = remember(forecastReport.blendedProjectedDailyBurnRateToman, adjustmentFactor) {
        (forecastReport.blendedProjectedDailyBurnRateToman * adjustmentFactor.toDouble()).roundToLong()
    }
    val simulatedRemainingSpendToman = remember(simulatedDailyBurnToman, forecastReport.remainingDays) {
        simulatedDailyBurnToman * forecastReport.remainingDays.toLong()
    }
    val simulatedEndOfMonthTotalToman = remember(forecastReport.totalSpentSoFarToman, simulatedRemainingSpendToman) {
        forecastReport.totalSpentSoFarToman + simulatedRemainingSpendToman
    }
    val simulatedVarianceToman = remember(forecastReport.monthlyBudgetLimitToman, simulatedEndOfMonthTotalToman) {
        forecastReport.monthlyBudgetLimitToman - simulatedEndOfMonthTotalToman
    }
    val simulatedStaysWithinBudget = simulatedEndOfMonthTotalToman <= forecastReport.monthlyBudgetLimitToman

    val activeVerdictColor = when {
        simulatedStaysWithinBudget && simulatedEndOfMonthTotalToman <= (forecastReport.monthlyBudgetLimitToman * 90 / 100) ->
            ext.positive
        simulatedStaysWithinBudget ->
            ext.warning
        else ->
            ext.danger
    }

    fun triggerGeminiForecast() {
        if (geminiState is GeminiBudgetForecastUiState.Loading) return
        geminiState = GeminiBudgetForecastUiState.Loading
        coroutineScope.launch {
            try {
                val insight = aiForecastService.generateRemainingMonthForecast(
                    report = forecastReport,
                    currencyUnit = currencyUnit,
                    inputs = onlineInputs
                )
                geminiState = GeminiBudgetForecastUiState.Success(insight)
            } catch (ce: TimeoutCancellationException) {
                geminiState = GeminiBudgetForecastUiState.Error(
                    "مهلت پاسخ‌گویی مدل هوش مصنوعی به پایان رسید. لطفاً اتصال اینترنت را بررسی و دوباره تلاش کنید."
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در ارتباط با سرویس پیش‌بینی هوش مصنوعی Gemini."
                geminiState = GeminiBudgetForecastUiState.Error(msg)
            }
        }
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = activeVerdictColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_remaining_month_budget_forecast_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Section Header
            TarazinoSectionHeader(
                title = "پیش‌بینی هوشمند وضعیت بودجه در روزهای باقیمانده",
                subtitle = "${forecastReport.monthTitleFa} • تحلیل الگوی تاریخی و نرخ مصرف روزانه",
                icon = Icons.Default.AutoAwesome,
                accentColor = activeVerdictColor,
                trailing = {
                    TarazinoStatusPill(
                        text = if (simulatedStaysWithinBudget) "در سقف بودجه" else "عبور از سقف",
                        accentColor = activeVerdictColor
                    )
                }
            )

            // 2. Hero Verdict Banner with Probability & Remaining Days Pill
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = activeVerdictColor.copy(alpha = if (ext.isDark) 0.15f else 0.09f),
                border = BorderStroke(1.dp, activeVerdictColor.copy(alpha = 0.38f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_forecast_verdict_banner")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (simulatedStaysWithinBudget) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.WarningAmber
                                },
                                contentDescription = null,
                                tint = activeVerdictColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (abs(dailyBurnAdjustmentPercent) < 0.5f) {
                                    forecastReport.verdict.labelFa
                                } else if (simulatedStaysWithinBudget) {
                                    "با اعمال تغییر روزانه: در محدوده امن بودجه باقی می‌مانید"
                                } else {
                                    "با وجود تغییر اعمال‌شده: همچنان در معرض عبور از سقف بودجه"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeVerdictColor
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = activeVerdictColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "احتمال ماندن: ${
                                    PersianCurrencyEngine.toPersianDigits(
                                        forecastReport.stayWithinBudgetProbabilityPercent.toString()
                                    )
                                }٪",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeVerdictColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = forecastReport.summaryHeadlineFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${
                                PersianCurrencyEngine.toPersianDigits(forecastReport.elapsedDays.toString())
                            } روز سپری‌شده • ${
                                PersianCurrencyEngine.toPersianDigits(forecastReport.remainingDays.toString())
                            } روز باقیمانده از ماه",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        forecastReport.estimatedExhaustionDayOfMonth?.let { exhaustDay ->
                            if (!simulatedStaysWithinBudget) {
                                Text(
                                    text = "تخلیه بودجه: روز ${
                                        PersianCurrencyEngine.toPersianDigits(exhaustDay.toString())
                                    } ماه",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.danger
                                )
                            }
                        }
                    }
                }
            }

            // 3. 2x2 Quantitative Forecast Metrics Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ForecastMetricBox(
                        title = "مصرف ثبت‌شده تا امروز",
                        amountToman = forecastReport.totalSpentSoFarToman,
                        subLabel = "از سقف ${
                            formatCompactPersianToman(
                                forecastReport.monthlyBudgetLimitToman * currencyUnit.multiplierFromToman,
                                privacyMasked
                            )
                        } ${currencyUnit.labelFa}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastMetricBox(
                        title = "پیش‌بینی کل پایان ماه",
                        amountToman = simulatedEndOfMonthTotalToman,
                        subLabel = if (simulatedVarianceToman >= 0L) {
                            "ذخیره پایان ماه: ${
                                formatCompactPersianToman(
                                    simulatedVarianceToman * currencyUnit.multiplierFromToman,
                                    privacyMasked
                                )
                            }"
                        } else {
                            "کسری پایان ماه: ${
                                formatCompactPersianToman(
                                    abs(simulatedVarianceToman) * currencyUnit.multiplierFromToman,
                                    privacyMasked
                                )
                            }"
                        },
                        accentColor = activeVerdictColor,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ForecastMetricBox(
                        title = "نرخ مصرف روزانه فعلی",
                        amountToman = forecastReport.currentDailyBurnRateToman,
                        subLabel = "میانگین تاریخی: ${
                            formatCompactPersianToman(
                                forecastReport.historicalAvgDailyBurnRateToman * currencyUnit.multiplierFromToman,
                                privacyMasked
                            )
                        } / روز",
                        accentColor = ext.info,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastMetricBox(
                        title = "سقف مجاز روزانه باقیمانده",
                        amountToman = forecastReport.safeDailyAllowanceRemainingDaysToman,
                        subLabel = if (forecastReport.requiredDailyReductionToman > 0L) {
                            "نیاز به کاهش: ${
                                formatCompactPersianToman(
                                    forecastReport.requiredDailyReductionToman * currencyUnit.multiplierFromToman,
                                    privacyMasked
                                )
                            } در روز"
                        } else {
                            "حاشیه امن روزانه برقرار است"
                        },
                        accentColor = if (forecastReport.requiredDailyReductionToman > 0L) ext.warning else ext.positive,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Historical Pattern Comparison Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.elevatedSurface.copy(alpha = if (ext.isDark) 0.65f else 0.85f),
                border = BorderStroke(0.8.dp, ext.cardBorderTop),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = ext.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مقایسه با الگوی خرج‌کرد ماه‌های گذشته",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = forecastReport.historicalComparisonInsightFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 5. Remaining-Month Cumulative Trajectory Chart (Day 1 -> Elapsed -> Remaining Days vs Budget Ceiling)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نمودار مسیر مصرف و پیش‌بینی روزهای باقیمانده ماه:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${
                            PersianCurrencyEngine.toPersianDigits(forecastReport.projectedUtilizationPercent.toString())
                        }٪ سقف بودجه",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeVerdictColor
                    )
                }

                RemainingMonthTrajectoryCanvasChart(
                    report = forecastReport,
                    simulatedDailyBurnToman = simulatedDailyBurnToman,
                    verdictColor = activeVerdictColor,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    historicalColor = ext.info,
                    ceilingColor = ext.danger
                )

                // Legend Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrajectoryLegendDot(label = "مصرف واقعی تا امروز", color = MaterialTheme.colorScheme.primary)
                    TrajectoryLegendDot(label = "پیش‌بینی روزهای باقیمانده", color = activeVerdictColor)
                    TrajectoryLegendDot(label = "الگوی تاریخی", color = ext.info)
                    TrajectoryLegendDot(label = "سقف بودجه", color = ext.danger)
                }
            }

            // 6. Interactive What-If Daily Spending Simulator for Remaining Days
            if (forecastReport.remainingDays > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.35f else 0.48f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_forecast_what_if_slider_box")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "شبیه‌ساز تغییر خرج روزانه در روزهای باقیمانده",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val pctInt = dailyBurnAdjustmentPercent.roundToInt()
                            val pctText = when {
                                pctInt > 0 -> "+${PersianCurrencyEngine.toPersianDigits(pctInt.toString())}٪"
                                pctInt < 0 -> "−${PersianCurrencyEngine.toPersianDigits(abs(pctInt).toString())}٪"
                                else -> "روند فعلی (۰٪)"
                            }
                            Text(
                                text = pctText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (pctInt < 0) ext.positive else if (pctInt > 0) ext.warning else MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = dailyBurnAdjustmentPercent,
                            onValueChange = { dailyBurnAdjustmentPercent = it },
                            valueRange = -50f..20f,
                            steps = 13,
                            colors = SliderDefaults.colors(
                                thumbColor = activeVerdictColor,
                                activeTrackColor = activeVerdictColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_forecast_daily_burn_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "خرج روزانه شبیه‌سازی: ${
                                    PersianCurrencyEngine.formatAmount(
                                        simulatedDailyBurnToman,
                                        currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (simulatedVarianceToman >= 0L) {
                                    "مانده امن: +${
                                        PersianCurrencyEngine.formatAmount(
                                            simulatedVarianceToman,
                                            currencyUnit,
                                            privacyMasked = privacyMasked
                                        )
                                    }"
                                } else {
                                    "کسری: −${
                                        PersianCurrencyEngine.formatAmount(
                                            abs(simulatedVarianceToman),
                                            currencyUnit,
                                            privacyMasked = privacyMasked
                                        )
                                    }"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeVerdictColor
                            )
                        }
                    }
                }
            }

            // 7. Category Velocity & Historical Comparison List
            if (forecastReport.categoryVelocityDrivers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "شتاب دسته‌های هزینه نسبت به الگوی تاریخی:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    forecastReport.categoryVelocityDrivers.take(3).forEach { catItem ->
                        CategoryVelocityDriverRow(
                            item = catItem,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // 8. Live Firebase AI Logic (Gemini) Deep Forecast Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "تحلیل عمیق هوش مصنوعی Gemini",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "پیش‌بینی شخصی‌سازی‌شده بر اساس الگوی خرج‌کرد و تعهدات ماه جاری",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { triggerGeminiForecast() },
                        enabled = geminiState !is GeminiBudgetForecastUiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("ai_budget_forecast_generate_btn")
                    ) {
                        if (geminiState is GeminiBudgetForecastUiState.Loading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "در حال تحلیل...",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = if (geminiState is GeminiBudgetForecastUiState.Success) {
                                    Icons.Default.Refresh
                                } else {
                                    Icons.Default.AutoAwesome
                                },
                                contentDescription = "دریافت پیش‌بینی هوش مصنوعی",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (geminiState is GeminiBudgetForecastUiState.Success) {
                                    "بروزرسانی تحلیل AI"
                                } else {
                                    "پیش‌بینی با هوش مصنوعی"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                when (val state = geminiState) {
                    is GeminiBudgetForecastUiState.Idle -> {
                        // Show built-in statistical recommendations while waiting for user to trigger deep Gemini analysis
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "توصیه‌های آماری موتور پیش‌بینی برای ${
                                        PersianCurrencyEngine.toPersianDigits(forecastReport.remainingDays.toString())
                                    } روز باقیمانده:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                forecastReport.actionableRecommendationsFa.forEach { rec ->
                                    Text(
                                        text = "• $rec",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    is GeminiBudgetForecastUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "مدل Gemini در حال بررسی الگوی مخارج ماه‌های گذشته و شتاب خرج روزهای باقیمانده شماست...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is GeminiBudgetForecastUiState.Success -> {
                        val insight = state.insight
                        val aiColor = if (insight.willStayWithinBudget) ext.positive else ext.danger
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = aiColor.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, aiColor.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_budget_forecast_gemini_result_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = insight.verdictHeadlineFa,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = aiColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TarazinoStatusPill(
                                        text = insight.confidenceBadgeFa,
                                        accentColor = aiColor
                                    )
                                }

                                Text(
                                    text = insight.historicalPatternAnalysisFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Text(
                                    text = insight.remainingDaysForecastFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سقف روزانه پیشنهادی Gemini: ${
                                            PersianCurrencyEngine.formatAmount(
                                                insight.recommendedDailyCapToman,
                                                currencyUnit,
                                                privacyMasked = privacyMasked
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = aiColor
                                    )
                                    Text(
                                        text = "کانون ریسک: ${insight.topRiskCategoryFa}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (insight.actionableAdjustmentStepsFa.isNotEmpty()) {
                                    HorizontalDivider(color = aiColor.copy(alpha = 0.25f))
                                    Text(
                                        text = "برنامه اقدام پیشنهادی برای روزهای باقیمانده ماه:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    insight.actionableAdjustmentStepsFa.forEachIndexed { idx, step ->
                                        Text(
                                            text = "${PersianCurrencyEngine.toPersianDigits((idx + 1).toString())}. $step",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is GeminiBudgetForecastUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.danger.copy(alpha = 0.10f),
                            border = BorderStroke(0.8.dp, ext.danger.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.messageFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.danger
                                )
                                forecastReport.actionableRecommendationsFa.forEach { rec ->
                                    Text(
                                        text = "• $rec",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onOpenBudgetTracker != null) {
                OutlinedButton(
                    onClick = onOpenBudgetTracker,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_forecast_open_budget_tracker_btn")
                ) {
                    Text(
                        text = "مدیریت سقف دسته‌های بودجه و ثبت هزینه جدید",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastMetricBox(
    title: String,
    amountToman: Long,
    subLabel: String,
    accentColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.elevatedSurface.copy(alpha = if (ext.isDark) 0.72f else 0.90f),
        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.32f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            FormattedMoneyText(
                amountToman = amountToman,
                unit = currencyUnit,
                privacyMasked = privacyMasked,
                style = MaterialTheme.typography.titleSmall,
                numberColor = accentColor,
                unitColor = accentColor.copy(alpha = 0.8f),
                minFontSize = 10.sp
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RemainingMonthTrajectoryCanvasChart(
    report: AiRemainingMonthBudgetForecastReport,
    simulatedDailyBurnToman: Long,
    verdictColor: Color,
    primaryColor: Color,
    historicalColor: Color,
    ceilingColor: Color
) {
    val points = report.dailyTrajectoryPoints
    if (points.isEmpty()) return

    val simulatedEndTotal = report.totalSpentSoFarToman +
        (simulatedDailyBurnToman * report.remainingDays.toLong())
    val maxYValue = max(
        max(report.monthlyBudgetLimitToman, simulatedEndTotal),
        max(report.projectedEndOfMonthTotalSpendToman, report.historicalAvgMonthlySpendToman)
    ).coerceAtLeast(1L) * 1.12

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            ) {
                val w = size.width
                val h = size.height
                val totalDays = points.size.coerceAtLeast(2)

                fun xForDay(day: Int): Float {
                    val ratio = ((day - 1).toFloat() / (totalDays - 1).toFloat()).coerceIn(0f, 1f)
                    return ratio * w
                }

                fun yForAmount(amount: Long): Float {
                    val ratio = (amount.toDouble() / maxYValue).toFloat().coerceIn(0f, 1f)
                    return h - (ratio * (h - 12.dp.toPx())) - 6.dp.toPx()
                }

                // 1. Draw Horizontal Budget Ceiling Line
                val ceilingY = yForAmount(report.monthlyBudgetLimitToman)
                drawLine(
                    color = ceilingColor.copy(alpha = 0.78f),
                    start = Offset(0f, ceilingY),
                    end = Offset(w, ceilingY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )

                // 2. Draw Historical Average Pace Line
                val histPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xForDay(pt.dayOfMonth)
                    val y = yForAmount(pt.historicalPaceCumulativeToman)
                    if (idx == 0) histPath.moveTo(x, y) else histPath.lineTo(x, y)
                }
                drawPath(
                    path = histPath,
                    color = historicalColor.copy(alpha = 0.55f),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                )

                // 3. Draw Actual Cumulative Spend Curve (Day 1 .. elapsedDays)
                val actualPath = Path()
                var todayOffset = Offset(0f, yForAmount(0L))
                points.filter { it.isElapsedDay }.forEachIndexed { idx, pt ->
                    val x = xForDay(pt.dayOfMonth)
                    val y = yForAmount(pt.actualCumulativeToman ?: 0L)
                    if (idx == 0) actualPath.moveTo(x, y) else actualPath.lineTo(x, y)
                    if (pt.isToday) {
                        todayOffset = Offset(x, y)
                    }
                }
                drawPath(
                    path = actualPath,
                    color = primaryColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // 4. Draw Projected Remaining Days Trajectory Curve (elapsedDays .. totalDaysInMonth)
                if (report.remainingDays > 0) {
                    val projPath = Path()
                    projPath.moveTo(todayOffset.x, todayOffset.y)
                    for (day in (report.elapsedDays + 1)..report.totalDaysInMonth) {
                        val step = day - report.elapsedDays
                        val simCum = report.totalSpentSoFarToman + (simulatedDailyBurnToman * step.toLong())
                        projPath.lineTo(xForDay(day), yForAmount(simCum))
                    }
                    drawPath(
                        path = projPath,
                        color = verdictColor,
                        style = Stroke(
                            width = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                        )
                    )

                    val endOffset = Offset(
                        xForDay(report.totalDaysInMonth),
                        yForAmount(simulatedEndTotal)
                    )
                    drawCircle(
                        color = verdictColor,
                        radius = 4.5.dp.toPx(),
                        center = endOffset
                    )
                }

                // 5. Draw Today Marker Dot
                drawCircle(
                    color = primaryColor.copy(alpha = 0.25f),
                    radius = 8.dp.toPx(),
                    center = todayOffset
                )
                drawCircle(
                    color = primaryColor,
                    radius = 4.5.dp.toPx(),
                    center = todayOffset
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "روز ۱",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "امروز (روز ${PersianCurrencyEngine.toPersianDigits(report.elapsedDays.toString())})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "پایان ماه (روز ${PersianCurrencyEngine.toPersianDigits(report.totalDaysInMonth.toString())})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrajectoryLegendDot(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryVelocityDriverRow(
    item: CategoryVelocityForecastItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val catColor = Color(item.colorHex)
    val statusColor = if (item.isProjectedOverLimit) ext.danger else catColor

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.elevatedSurface.copy(alpha = if (ext.isDark) 0.65f else 0.85f),
        border = BorderStroke(0.75.dp, statusColor.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(catColor.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = budgetCategoryIconVector(item.iconKey),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.categoryNameFa,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val deltaSign = if (item.vsHistoricalDeltaPercent > 0) "+" else ""
                    Text(
                        text = "پیش‌بینی پایان ماه: ${
                            PersianCurrencyEngine.formatAmount(
                                item.projectedEndOfMonthToman,
                                currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        } ($deltaSign${
                            PersianCurrencyEngine.toPersianDigits(item.vsHistoricalDeltaPercent.toString())
                        }٪ نسبت به تاریخچه)",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (item.vsHistoricalDeltaPercent > 5) {
                        Icons.AutoMirrored.Filled.TrendingUp
                    } else {
                        Icons.AutoMirrored.Filled.TrendingDown
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${PersianCurrencyEngine.toPersianDigits(item.projectedUtilizationPercent.toString())}٪",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor
                )
            }
        }
    }
}
