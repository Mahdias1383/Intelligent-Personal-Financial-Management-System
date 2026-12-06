package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import com.example.domain.BudgetCoachMode
import com.example.domain.BudgetCoachStatus
import com.example.domain.BudgetCoachTip
import com.example.domain.CategoryDailyLimitSuggestion
import com.example.domain.ProactiveBudgetCoachEngine
import com.example.domain.ProactiveBudgetCoachReport
import com.example.domain.SpendingVelocityTrend
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Proactive Budget Coach Card powered by [ProactiveBudgetCoachEngine].
 *
 * Analyzes rolling 30-day spending behavior and presents concrete, data-driven daily spending
 * limits for the remaining days of the current Shamsi month so the user hits their savings goal.
 * Includes coaching strictness selector, live "What-If" daily allowance simulator slider,
 * per-category daily spending caps, and actionable coaching playbook.
 */
@Composable
fun ProactiveBudgetCoachCard(
    budgetCategories: List<BudgetCategoryEntity>,
    obligations: List<ObligationEntity> = emptyList(),
    installments: List<InstallmentEntity> = emptyList(),
    counterparties: List<CounterpartyEntity> = emptyList(),
    recurringBills: List<RecurringBillEntity> = emptyList(),
    events: List<EventEntity> = emptyList(),
    subRecords: List<LedgerSubRecordEntity> = emptyList(),
    savingsGoals: List<SavingsGoalEntity> = emptyList(),
    monthlyIncomeToman: Long = 0L,
    monthlySavingsTargetToman: Long = 0L,
    monthlySavingsSavedToman: Long = 0L,
    fallbackCurrentMonthDebtDueToman: Long = 0L,
    currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    privacyMasked: Boolean = false,
    initiallyExpanded: Boolean = true,
    onOpenBudgetTracker: (() -> Unit)? = null,
    onApplySuggestedCategoryLimits: ((List<CategoryDailyLimitSuggestion>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }

    var selectedMode by remember { mutableStateOf(BudgetCoachMode.BALANCED) }
    var isDetailsExpanded by remember { mutableStateOf(initiallyExpanded) }
    var showWhatIfSimulator by remember { mutableStateOf(false) }

    val report: ProactiveBudgetCoachReport = remember(
        budgetCategories,
        obligations,
        installments,
        counterparties,
        recurringBills,
        events,
        subRecords,
        savingsGoals,
        monthlyIncomeToman,
        monthlySavingsTargetToman,
        monthlySavingsSavedToman,
        fallbackCurrentMonthDebtDueToman,
        selectedMode,
        todayJalali,
        currencyUnit,
        privacyMasked
    ) {
        ProactiveBudgetCoachEngine.analyze(
            budgetCategories = budgetCategories,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            recurringBills = recurringBills,
            events = events,
            subRecords = subRecords,
            savingsGoals = savingsGoals,
            monthlyIncomeToman = monthlyIncomeToman,
            monthlySavingsTargetToman = monthlySavingsTargetToman,
            monthlySavingsSavedToman = monthlySavingsSavedToman,
            fallbackCurrentMonthDebtDueToman = fallbackCurrentMonthDebtDueToman,
            mode = selectedMode,
            todayJalali = todayJalali,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    var whatIfSliderValue by remember(report.mode, report.recommendedDailyVariableLimitToman) {
        mutableFloatStateOf(report.recommendedDailyVariableLimitToman.toFloat())
    }
    LaunchedEffect(report.recommendedDailyVariableLimitToman, report.mode) {
        whatIfSliderValue = report.recommendedDailyVariableLimitToman.toFloat()
    }

    val whatIfSim = remember(report, whatIfSliderValue) {
        ProactiveBudgetCoachEngine.evaluateWhatIfDailyLimit(
            report = report,
            chosenDailyLimitToman = whatIfSliderValue.roundToLong()
        )
    }

    val statusAccent = when (report.status) {
        BudgetCoachStatus.GOAL_ALREADY_ACHIEVED,
        BudgetCoachStatus.ON_TRACK_COMFORTABLE -> ext.positive
        BudgetCoachStatus.MILD_ADJUSTMENT_NEEDED -> ext.warning
        BudgetCoachStatus.STRICT_PACE_REQUIRED,
        BudgetCoachStatus.RECOVERY_PLAN_ACTIVE -> MaterialTheme.colorScheme.error
    }

    val heroGradient = Brush.linearGradient(
        colors = listOf(
            statusAccent.copy(alpha = 0.16f),
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )

    val paceRatioTarget = remember(report.last30DayDailyVariableAvgToman, report.recommendedDailyVariableLimitToman) {
        val denom = maxOf(report.recommendedDailyVariableLimitToman, report.last30DayDailyVariableAvgToman, 1L)
        (report.recommendedDailyVariableLimitToman.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
    }
    val animatedSafeBarRatio by animateFloatAsState(
        targetValue = paceRatioTarget,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "budget_coach_safe_bar"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("proactive_budget_coach_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.28f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Row: Coach Identity + Status Pill + Expand Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(statusAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "مربی هوشمند بودجه روزانه",
                            tint = statusAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مربی پیشگیرانه بودجه (تحلیل ۳۰ روزه)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "سقف خرج روزانه ${report.shamsiMonthNameFa} برای رسیدن به هدف پس‌انداز",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusAccent.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, statusAccent.copy(alpha = 0.32f))
                ) {
                    Text(
                        text = report.status.badgeFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 2. Hero Daily Spending Limit Spotlight
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "سقف پیشنهادی خرج متغیر روزانه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = PersianCurrencyEngine.formatAmount(
                                    report.recommendedDailyVariableLimitToman,
                                    currencyUnit,
                                    privacyMasked
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = statusAccent,
                                modifier = Modifier.testTag("budget_coach_recommended_daily_limit_text")
                            )
                            Text(
                                text = "برای ${PersianCurrencyEngine.toPersianDigits(report.effectiveRemainingDaysForLimit.toString())} روز باقیمانده از ${report.shamsiMonthNameFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Comparison pill: 30-day average vs recommended
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "میانگین روزانه ۳۰ روزه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = PersianCurrencyEngine.formatAmount(
                                        report.last30DayDailyVariableAvgToman,
                                        currencyUnit,
                                        privacyMasked
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (report.dailyTrimNeededToman > 0L) {
                                    Text(
                                        text = "تعدیل لازم: -${PersianCurrencyEngine.toPersianDigits(report.dailyTrimPercent.toString())}٪",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(
                                        text = "زیر سقف مجاز ✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.positive
                                    )
                                }
                            }
                        }
                    }

                    // Visual Pace Comparison Bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedSafeBarRatio.coerceAtLeast(0.05f))
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(statusAccent)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = report.coachHeadlineFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = report.coachSubtitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Coaching Mode Selector Chips (Gentle / Balanced / Accelerated)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BudgetCoachMode.entries.forEach { modeOption ->
                    val isSelected = selectedMode == modeOption
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMode = modeOption },
                        label = {
                            Text(
                                text = modeOption.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("budget_coach_mode_${modeOption.name.lowercase()}")
                    )
                }

                // Toggle interactive What-If Daily Slider
                FilterChip(
                    selected = showWhatIfSimulator,
                    onClick = { showWhatIfSimulator = !showWhatIfSimulator },
                    label = {
                        Text(
                            text = "شبیه‌ساز سقف روزانه",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_coach_whatif_toggle_btn")
                )
            }

            // 4. Interactive "What-If" Daily Spending Limit Simulator
            AnimatedVisibility(
                visible = showWhatIfSimulator,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (whatIfSim.hitsSavingsGoal) ext.positive.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "آزمون سقف روزانه دلخواه:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = PersianCurrencyEngine.formatAmount(
                                    whatIfSim.chosenDailyLimitToman,
                                    currencyUnit,
                                    privacyMasked
                                ) + " / روز",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = whatIfSliderValue.coerceIn(0f, report.sliderMaxDailyLimitToman.toFloat().coerceAtLeast(1f)),
                            onValueChange = { whatIfSliderValue = it },
                            valueRange = 0f..report.sliderMaxDailyLimitToman.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = if (whatIfSim.hitsSavingsGoal) ext.positive else MaterialTheme.colorScheme.error,
                                activeTrackColor = if (whatIfSim.hitsSavingsGoal) ext.positive else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("budget_coach_whatif_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "پس‌انداز پیش‌بینی‌شده پایان ماه",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = PersianCurrencyEngine.formatAmount(
                                        whatIfSim.projectedMonthEndSavingsToman,
                                        currencyUnit,
                                        privacyMasked
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (whatIfSim.hitsSavingsGoal) ext.positive else MaterialTheme.colorScheme.error
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (whatIfSim.hitsSavingsGoal) {
                                    ext.positive.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                }
                            ) {
                                val pctFa = PersianCurrencyEngine.toPersianDigits(whatIfSim.goalAttainmentPercent.toString())
                                Text(
                                    text = if (whatIfSim.hitsSavingsGoal) {
                                        "تحقق $pctFa٪ هدف ✓"
                                    } else {
                                        "کسری ${PersianCurrencyEngine.formatAmount(abs(whatIfSim.deltaVsSavingsGoalToman), currencyUnit, privacyMasked)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (whatIfSim.hitsSavingsGoal) ext.positive else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Rolling 30-Day Telemetry Strip (3 compact KPI cards)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoachMetricTile(
                    label = "کل خرج ۳۰ روزه",
                    value = PersianCurrencyEngine.formatCompactAmount(report.last30DayTotalSpendToman, currencyUnit, privacyMasked),
                    subLabel = "بازه ${PersianCurrencyEngine.toPersianDigits(report.activeAnalysisDaysCount.toString())} روزه",
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                CoachMetricTile(
                    label = "پس‌انداز با مربی",
                    value = PersianCurrencyEngine.formatCompactAmount(report.projectedMonthEndSavingsWithCoachToman, currencyUnit, privacyMasked),
                    subLabel = "در برابر ${PersianCurrencyEngine.formatCompactAmount(report.projectedMonthEndSavingsAtCurrentPaceToman, currencyUnit, privacyMasked)} فعلی",
                    accentColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                val velocityColor = when (report.velocityTrend) {
                    SpendingVelocityTrend.ACCELERATING -> MaterialTheme.colorScheme.error
                    SpendingVelocityTrend.COOLING_DOWN -> ext.positive
                    SpendingVelocityTrend.STEADY -> MaterialTheme.colorScheme.secondary
                }
                val velSign = if (report.velocityChangePercent > 0) "+" else ""
                CoachMetricTile(
                    label = "شتاب مخارج",
                    value = "$velSign${PersianCurrencyEngine.toPersianDigits(report.velocityChangePercent.toString())}٪",
                    subLabel = report.velocityTrend.labelFa,
                    accentColor = velocityColor,
                    modifier = Modifier.weight(1f)
                )
            }

            // 6. Expand/Collapse Toggle for Category Daily Caps & Actionable Playbook
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سقف روزانه دسته‌ها و برنامه اقدام مربی",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = { isDetailsExpanded = !isDetailsExpanded },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_coach_expand_details_btn")
                ) {
                    Text(
                        text = if (isDetailsExpanded) "بستن جزئیات" else "نمایش جزئیات",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isDetailsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isDetailsExpanded) "بستن جزئیات مربی بودجه" else "نمایش جزئیات مربی بودجه",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = isDetailsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 6a. Category Daily Spending Limits Breakdown
                    if (report.categoryDailyLimits.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoGraph,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "سقف روزانه پیشنهادی به تفکیک دسته بودجه",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            report.categoryDailyLimits.take(5).forEach { catSuggestion ->
                                CategoryDailyCapRow(
                                    suggestion = catSuggestion,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    positiveAccent = ext.positive
                                )
                            }

                            if (onApplySuggestedCategoryLimits != null) {
                                Button(
                                    onClick = { onApplySuggestedCategoryLimits(report.categoryDailyLimits) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("budget_coach_apply_category_limits_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Savings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "اعمال خودکار سقف‌های پیشنهادی روی بودجه این ماه",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 6b. Actionable Coaching Tips
                    if (report.actionableTips.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            thickness = 0.75.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lightbulb,
                                    contentDescription = null,
                                    tint = ext.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "توصیه‌های عملیاتی مربی برای ${report.shamsiMonthNameFa}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            report.actionableTips.forEach { tip ->
                                BudgetCoachTipItem(
                                    tip = tip,
                                    positiveAccent = ext.positive,
                                    warningAccent = ext.warning
                                )
                            }
                        }
                    }

                    // 6c. Optional navigation shortcut to Budget Tracker (when shown on Dashboard)
                    if (onOpenBudgetTracker != null) {
                        OutlinedButton(
                            onClick = onOpenBudgetTracker,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("budget_coach_open_budget_tracker_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Insights,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "مدیریت دسته‌های بودجه و اعمال سقف‌های روزانه",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachMetricTile(
    label: String,
    value: String,
    subLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryDailyCapRow(
    suggestion: CategoryDailyLimitSuggestion,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    positiveAccent: Color
) {
    val categoryColor = Color(suggestion.iconKey.colorHex)
    val needsTrim = suggestion.suggestedDailyTrimToman > 0L

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(categoryColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = suggestion.categoryNameFa,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (suggestion.isDiscretionary) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "قابل‌تعدیل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "میانگین ۳۰ روزه: ${PersianCurrencyEngine.formatAmount(suggestion.last30DayDailyAvgToman, currencyUnit, privacyMasked)} / روز",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = PersianCurrencyEngine.formatAmount(
                        suggestion.recommendedDailyLimitToman,
                        currencyUnit,
                        privacyMasked
                    ) + " / روز",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (needsTrim) MaterialTheme.colorScheme.primary else positiveAccent
                )
                Text(
                    text = if (needsTrim) {
                        "کاهش ${PersianCurrencyEngine.formatCompactAmount(suggestion.suggestedDailyTrimToman, currencyUnit, privacyMasked)}"
                    } else {
                        "بدون نیاز به کاهش"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (needsTrim) MaterialTheme.colorScheme.error else positiveAccent
                )
            }
        }
    }
}

@Composable
private fun BudgetCoachTipItem(
    tip: BudgetCoachTip,
    positiveAccent: Color,
    warningAccent: Color
) {
    val accent = if (tip.isPositive) positiveAccent else warningAccent
    val icon = when {
        tip.isPositive -> Icons.Filled.TrendingDown
        tip.id.contains("velocity") -> Icons.Filled.TrendingUp
        tip.id.contains("recovery") -> Icons.Filled.WarningAmber
        else -> Icons.Filled.TrendingFlat
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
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
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tip.titleFa,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = tip.impactBadgeFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = tip.bodyFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
