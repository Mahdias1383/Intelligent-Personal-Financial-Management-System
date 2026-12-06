package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.AnnualFinancialDashboardEngine
import com.example.domain.AnnualFinancialDashboardReport
import com.example.domain.AnnualGrowthVerdict
import com.example.domain.AnnualMonthFinancialPoint
import com.example.domain.AnnualQuarterSummary
import com.example.domain.AnnualTrendChartViewMode
import com.example.domain.MonthSavingConsistencyStatus
import com.example.ui.TarazinoUiState
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs

/**
 * Full Annual Financial Dashboard view aggregating 12 Jalali months of spending and savings
 * into an interactive yearly trend line, cumulative wealth growth curve, 12-month saving
 * consistency matrix, streak telemetry, and Persian quarterly performance breakdown.
 */
@Composable
fun AnnualDashboardSection(
    uiState: TarazinoUiState,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenBudgetTracker: () -> Unit,
    onOpenNewObligationWizard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }
    val todayParsed = remember(todayJalali) { JalaliCalendarEngine.parseJalali(todayJalali) }

    var selectedYear by remember { mutableIntStateOf(todayParsed.year) }
    var chartViewMode by remember { mutableStateOf(AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) }
    var includeProjectedMonths by remember { mutableStateOf(true) }

    val report: AnnualFinancialDashboardReport = remember(
        selectedYear,
        includeProjectedMonths,
        uiState.budgetCategories,
        uiState.obligations,
        uiState.installments,
        uiState.counterparties,
        uiState.recurringBills,
        uiState.events,
        uiState.savingsGoals,
        uiState.preferences.monthlyIncomeToman,
        uiState.preferences.monthlySavingsTargetToman,
        uiState.preferences.monthlySavingsSavedToman,
        todayJalali
    ) {
        AnnualFinancialDashboardEngine.buildAnnualReport(
            selectedYear = selectedYear,
            budgetCategories = uiState.budgetCategories,
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            recurringBills = uiState.recurringBills,
            events = uiState.events,
            savingsGoals = uiState.savingsGoals,
            monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
            monthlySavingsTargetToman = uiState.preferences.monthlySavingsTargetToman,
            currentMonthRecordedSavingsToman = uiState.preferences.monthlySavingsSavedToman,
            includeProjectedMonths = includeProjectedMonths,
            todayJalali = todayJalali
        )
    }

    val defaultFocusIdx = remember(report.selectedYear, report.monthlyPoints) {
        report.monthlyPoints.indexOfFirst { it.isCurrentMonth }
            .takeIf { it >= 0 }
            ?: report.monthlyPoints.indexOfLast { it.hasRecordedActivity }
                .takeIf { it >= 0 }
            ?: 0
    }
    var selectedMonthIdx by remember(report.selectedYear) {
        mutableIntStateOf(defaultFocusIdx.coerceIn(0, 11))
    }
    val focusedMonth = report.monthlyPoints.getOrNull(selectedMonthIdx.coerceIn(0, 11))

    var animateChart by remember(selectedYear, chartViewMode, includeProjectedMonths) {
        mutableStateOf(false)
    }
    LaunchedEffect(selectedYear, chartViewMode, includeProjectedMonths) {
        animateChart = true
    }
    val chartSweep = rememberSpringFloatAnimatable(
        targetValue = if (animateChart) 1f else 0f,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val consistencyRingProgress = rememberSpringFloatAnimatable(
        targetValue = (report.savingConsistencyScorePercent / 100f).coerceIn(0f, 1f),
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val yearIdx = report.availableYears.indexOf(selectedYear)
    val canStepPrevYear = yearIdx > 0
    val canStepNextYear = yearIdx in 0 until (report.availableYears.size - 1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("annual_dashboard_section"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =========================================================================
        // 1. HERO ANNUAL GROWTH & SAVING CONSISTENCY CARD WITH YEAR STEPPER
        // =========================================================================
        AnnualHeroGrowthCard(
            report = report,
            consistencyRingProgress = consistencyRingProgress,
            canStepPrevYear = canStepPrevYear,
            canStepNextYear = canStepNextYear,
            onStepPrevYear = {
                if (canStepPrevYear) selectedYear = report.availableYears[yearIdx - 1]
            },
            onStepNextYear = {
                if (canStepNextYear) selectedYear = report.availableYears[yearIdx + 1]
            },
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )

        // =========================================================================
        // 2. EMPTY STATE OR INTERACTIVE YEARLY TREND LINE + INSPECTOR
        // =========================================================================
        if (!report.hasAnyRecordedData) {
            AnnualEmptyStateCard(
                selectedYear = selectedYear,
                onOpenBudgetTracker = onOpenBudgetTracker,
                onOpenNewObligationWizard = onOpenNewObligationWizard
            )
        } else {
            TarazinoGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("annual_trend_line_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TarazinoSectionHeader(
                        title = "خط روند سالانه مخارج و پس‌انداز",
                        subtitle = "لمس یا کشیدن روی نمودار برای بررسی دقیق هر ماه از فروردین تا اسفند",
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        accentColor = ext.positive
                    )

                    // Chart Perspective Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnnualTrendChartViewMode.entries.forEach { mode ->
                            val isSelected = chartViewMode == mode
                            val accent = if (mode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) {
                                ext.positive
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { chartViewMode = mode }
                                    .testTag(
                                        if (mode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) {
                                            "annual_mode_monthly_btn"
                                        } else {
                                            "annual_mode_cumulative_btn"
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (mode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) {
                                            Icons.Default.Timeline
                                        } else {
                                            Icons.AutoMirrored.Filled.TrendingUp
                                        },
                                        contentDescription = mode.labelFa,
                                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = mode.labelFa,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Projected Future Months Toggle Chip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (includeProjectedMonths) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (includeProjectedMonths) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { includeProjectedMonths = !includeProjectedMonths }
                                .testTag("annual_toggle_projected_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "نمایش پیش‌بینی ماه‌های آتی",
                                    tint = if (includeProjectedMonths) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (includeProjectedMonths) {
                                        "کل سال (واقعی + پیش‌بینی آتی)"
                                    } else {
                                        "فقط ماه‌های ثبت‌شده"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (includeProjectedMonths) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (report.halfYearSavingsGrowthPercent != 0) {
                            val growthPositive = report.halfYearSavingsGrowthPercent > 0
                            val growthColor = if (growthPositive) ext.positive else ext.warning
                            val sign = if (growthPositive) "+" else "-"
                            Text(
                                text = "نیمه دوم $sign${PersianCurrencyEngine.toPersianDigits(abs(report.halfYearSavingsGrowthPercent).toString())}٪",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = growthColor
                            )
                        }
                    }

                    // Bespoke 12-Month Yearly Trend Line Chart Canvas
                    AnnualYearlyTrendLineChart(
                        points = report.monthlyPoints,
                        viewMode = chartViewMode,
                        maxScaleToman = if (chartViewMode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) {
                            report.maxMonthlySeriesValueToman
                        } else {
                            report.maxCumulativeValueToman
                        },
                        savingsTargetToman = report.effectiveMonthlySavingsTargetToman,
                        selectedMonthIndex = selectedMonthIdx,
                        onSelectMonthIndex = { selectedMonthIdx = it },
                        animationProgress = chartSweep,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked
                    )

                    // Live Selected Month Detail Callout
                    if (focusedMonth != null) {
                        SelectedMonthInspectorCallout(
                            point = focusedMonth,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }
                }
            }

            // =========================================================================
            // 3. 12-MONTH SAVING CONSISTENCY MATRIX & STREAK TELEMETRY
            // =========================================================================
            SavingConsistencyMatrixCard(
                report = report,
                selectedMonthIdx = selectedMonthIdx,
                onSelectMonthIdx = { selectedMonthIdx = it }
            )

            // =========================================================================
            // 4. 4-SEASON QUARTERLY BREAKDOWN (بهار، تابستان، پاییز، زمستان)
            // =========================================================================
            AnnualQuarterlyBreakdownCard(
                quarters = report.quarterlySummaries,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )
        }

        // =========================================================================
        // 5. ACTIONABLE FOOTER SHORTCUTS
        // =========================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenBudgetTracker,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("annual_open_budget_tracker_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = "مدیریت بودجه و پس‌انداز",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "بودجه و اهداف پس‌انداز",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onOpenNewObligationWizard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("annual_add_expense_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = "ثبت تعهد یا هزینه",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ثبت هزینه / تعهد",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnnualHeroGrowthCard(
    report: AnnualFinancialDashboardReport,
    consistencyRingProgress: Float,
    canStepPrevYear: Boolean,
    canStepNextYear: Boolean,
    onStepPrevYear: () -> Unit,
    onStepNextYear: () -> Unit,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val verdictColor = when (report.verdict) {
        AnnualGrowthVerdict.STRONG_GROWTH -> ext.positive
        AnnualGrowthVerdict.STEADY_GROWTH -> MaterialTheme.colorScheme.primary
        AnnualGrowthVerdict.NEEDS_DISCIPLINE -> ext.warning
        AnnualGrowthVerdict.DEFICIT_WARNING -> ext.danger
        AnnualGrowthVerdict.NO_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    TarazinoGlassCard(
        cornerRadius = 28.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("annual_hero_growth_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Year Selector Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "داشبورد رشد مالی سالانه",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تحلیل ۱۲ ماهه مخارج، پس‌انداز و ثبات مالی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Jalali Year Stepper Pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            IconButton(
                                onClick = onStepPrevYear,
                                enabled = canStepPrevYear,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("annual_year_prev_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "سال قبل",
                                    tint = if (canStepPrevYear) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                            Text(
                                text = PersianCurrencyEngine.toPersianDigits(report.selectedYear.toString()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .testTag("annual_selected_year_label")
                            )
                            IconButton(
                                onClick = onStepNextYear,
                                enabled = canStepNextYear,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("annual_year_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "سال بعد",
                                    tint = if (canStepNextYear) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }

                // Consistency Ring Gauge + Primary Annual Figures
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Animated Saving Consistency Ring
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val ringTrack = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        Canvas(modifier = Modifier.size(92.dp)) {
                            val strokeW = 9.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            drawArc(
                                color = ringTrack,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(verdictColor.copy(alpha = 0.7f), verdictColor)
                                ),
                                startAngle = -90f,
                                sweepAngle = (consistencyRingProgress * 360f).coerceIn(0f, 360f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(report.savingConsistencyScorePercent.toString())}٪",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = verdictColor
                            )
                            Text(
                                text = "ثبات پس‌انداز",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Key Annual Wealth Metrics
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = verdictColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, verdictColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = report.verdict.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = verdictColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "رشد خالص دارایی سال (پس‌انداز + تسویه بدهی)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FormattedMoneyText(
                                amountToman = report.totalAnnualWealthGrowthToman,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                numberColor = ext.positive
                            )
                        }

                        Text(
                            text = "نرخ میانگین پس‌انداز: ${PersianCurrencyEngine.toPersianDigits(report.averageSavingRatePercent.toString())}٪  •  موجودی اهداف: ${
                                PersianCurrencyEngine.formatCompactAmount(report.totalCustomSavingsGoalsBalanceToman, currencyUnit, includeUnit = true, privacyMasked = privacyMasked)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3-Column Annual Totals Summary Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnnualMetricMiniTile(
                        title = "کل پس‌انداز سال",
                        valueText = PersianCurrencyEngine.formatCompactAmount(report.totalAnnualSavingsToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                        subtitle = "میانگین: ${PersianCurrencyEngine.formatCompactAmount(report.averageMonthlySavingsToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked)}",
                        accent = ext.positive,
                        modifier = Modifier.weight(1f)
                    )
                    AnnualMetricMiniTile(
                        title = "کل مخارج سال",
                        valueText = PersianCurrencyEngine.formatCompactAmount(report.totalAnnualSpendingToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                        subtitle = "میانگین: ${PersianCurrencyEngine.formatCompactAmount(report.averageMonthlySpendingToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked)}",
                        accent = ext.danger,
                        modifier = Modifier.weight(1f)
                    )
                    AnnualMetricMiniTile(
                        title = "تسویه اصل بدهی",
                        valueText = PersianCurrencyEngine.formatCompactAmount(report.totalAnnualDebtPaidToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                        subtitle = "${PersianCurrencyEngine.toPersianDigits(report.consistentMonthsCount.toString())} ماه منظم",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Executive Insight Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, verdictColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.insightSummaryFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnualMetricMiniTile(
    title: String,
    valueText: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.26f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedMonthInspectorCallout(
    point: AnnualMonthFinancialPoint,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val statusColor = consistencyStatusColor(point.consistencyStatus)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("annual_selected_month_callout")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = point.monthNameFa,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${point.monthNameFa} ${PersianCurrencyEngine.toPersianDigits(point.year.toString())}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (point.isCurrentMonth) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "ماه جاری",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = point.consistencyStatus.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InspectorStatCell(
                    label = "مخارج ماه",
                    value = PersianCurrencyEngine.formatCompactAmount(point.totalSpendingToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                    color = ext.danger,
                    modifier = Modifier.weight(1f)
                )
                InspectorStatCell(
                    label = "پس‌انداز ماه",
                    value = PersianCurrencyEngine.formatCompactAmount(point.savingsToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                    color = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                InspectorStatCell(
                    label = "پس‌انداز تجمعی",
                    value = PersianCurrencyEngine.formatCompactAmount(point.cumulativeSavingsToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                InspectorStatCell(
                    label = "نرخ پس‌انداز",
                    value = "${PersianCurrencyEngine.toPersianDigits(point.savingRatePercent.toString())}٪",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
    }
}

@Composable
private fun InspectorStatCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SavingConsistencyMatrixCard(
    report: AnnualFinancialDashboardReport,
    selectedMonthIdx: Int,
    onSelectMonthIdx: (Int) -> Unit
) {
    val ext = LocalTarazinoColors.current

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("annual_saving_consistency_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "ماتریس ثبات پس‌انداز ۱۲ ماهه",
                subtitle = "ردیابی نظم ماهانه و رشته متوالی تحقق اهداف پس‌انداز",
                icon = Icons.Default.Savings,
                accentColor = MaterialTheme.colorScheme.secondary
            )

            // Streak Telemetry Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StreakBadgePill(
                    icon = Icons.Default.LocalFireDepartment,
                    title = "رشته متوالی فعلی",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.currentSavingStreakMonths.toString())} ماه",
                    accent = ext.warning,
                    modifier = Modifier.weight(1f)
                )
                StreakBadgePill(
                    icon = Icons.Default.AutoAwesome,
                    title = "بهترین رکورد ثبات",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.bestSavingStreakMonths.toString())} ماه",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StreakBadgePill(
                    icon = Icons.Default.CheckCircle,
                    title = "ماه‌های موفق",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.consistentMonthsCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(report.evaluatedMonthsCount.coerceAtLeast(1).toString())}",
                    accent = ext.positive,
                    modifier = Modifier.weight(1f)
                )
            }

            // 4 x 3 Interactive Jalali Month Consistency Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.monthlyPoints.chunked(4).forEach { rowPoints ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPoints.forEach { pt ->
                            val idx = pt.month - 1
                            val isSelected = idx == selectedMonthIdx
                            val statusColor = consistencyStatusColor(pt.consistencyStatus)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    statusColor.copy(alpha = 0.24f)
                                } else {
                                    statusColor.copy(alpha = 0.10f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 0.85.dp,
                                    color = if (isSelected) statusColor else statusColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectMonthIdx(idx) }
                                    .testTag("annual_consistency_cell_m${pt.month}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = pt.monthNameFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected || pt.isCurrentMonth) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(statusColor)
                                        )
                                        Text(
                                            text = if (pt.savingRatePercent > 0) {
                                                "${PersianCurrencyEngine.toPersianDigits(pt.savingRatePercent.toString())}٪"
                                            } else {
                                                pt.consistencyStatus.shortBadgeFa
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakBadgePill(
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(0.85.dp, accent.copy(alpha = 0.32f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AnnualQuarterlyBreakdownCard(
    quarters: List<AnnualQuarterSummary>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val maxQuarterAmount = quarters.maxOfOrNull { maxOf(it.totalSpendingToman, it.totalSavingsToman) }
        ?.coerceAtLeast(1L) ?: 1L

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("annual_quarterly_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "مقایسه فصلی مخارج و پس‌انداز",
                subtitle = "عملکرد مالی در بهار، تابستان، پاییز و زمستان",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                accentColor = MaterialTheme.colorScheme.primary
            )

            quarters.forEachIndexed { idx, q ->
                val spendingRatio = (q.totalSpendingToman.toFloat() / maxQuarterAmount.toFloat()).coerceIn(0f, 1f)
                val savingsRatio = (q.totalSavingsToman.toFloat() / maxQuarterAmount.toFloat()).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier.fillMaxWidth(),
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
                            Text(
                                text = q.titleFa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "(${q.monthsRangeFa})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "نرخ پس‌انداز ${PersianCurrencyEngine.toPersianDigits(q.savingRatePercent.toString())}٪",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (q.savingRatePercent >= 15) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Dual horizontal proportional bars: Savings (top) & Spending (bottom)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        QuarterComparisonBarRow(
                            label = "پس‌انداز",
                            amountText = PersianCurrencyEngine.formatCompactAmount(q.totalSavingsToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                            ratio = savingsRatio,
                            barColor = ext.positive
                        )
                        QuarterComparisonBarRow(
                            label = "مخارج",
                            amountText = PersianCurrencyEngine.formatCompactAmount(q.totalSpendingToman, currencyUnit, includeUnit = false, privacyMasked = privacyMasked),
                            ratio = spendingRatio,
                            barColor = ext.danger
                        )
                    }
                }
                if (idx < quarters.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun QuarterComparisonBarRow(
    label: String,
    amountText: String,
    ratio: Float,
    barColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(44.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceAtLeast(if (ratio > 0f) 0.04f else 0f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Text(
            text = amountText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = barColor,
            textAlign = TextAlign.End,
            modifier = Modifier.width(68.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AnnualEmptyStateCard(
    selectedYear: Int,
    onOpenBudgetTracker: () -> Unit,
    onOpenNewObligationWizard: () -> Unit
) {
    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("annual_empty_state_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = "بدون داده سالانه",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "هنوز داده‌ای برای سال ${PersianCurrencyEngine.toPersianDigits(selectedYear.toString())} ثبت نشده است",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "با ثبت بودجه ماهانه، هزینه‌ها یا اقساط در این سال، خط روند رشد مالی و ماتریس ثبات پس‌انداز به‌صورت خودکار ترسیم می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Button(
                    onClick = onOpenBudgetTracker,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("تنظیم بودجه ماهانه", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenNewObligationWizard,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("ثبت هزینه جدید", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun consistencyStatusColor(status: MonthSavingConsistencyStatus): Color {
    val ext = LocalTarazinoColors.current
    return when (status) {
        MonthSavingConsistencyStatus.EXCEEDED_TARGET -> ext.positive
        MonthSavingConsistencyStatus.ON_TARGET -> MaterialTheme.colorScheme.primary
        MonthSavingConsistencyStatus.PARTIAL_SAVING -> ext.warning
        MonthSavingConsistencyStatus.OVERSPENT -> ext.danger
        MonthSavingConsistencyStatus.UPCOMING_PROJECTED -> MaterialTheme.colorScheme.secondary
        MonthSavingConsistencyStatus.NO_DATA -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
}
