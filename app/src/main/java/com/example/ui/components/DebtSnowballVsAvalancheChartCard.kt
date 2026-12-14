package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.AlignedStrategyMonthPoint
import com.example.domain.DebtComparisonChartMode
import com.example.domain.DebtPayoffStrategy
import com.example.domain.DebtStrategyChartDataEngine
import com.example.domain.DebtStrategyChartDataset
import com.example.domain.DebtStrategyComparisonReport
import com.example.domain.SingleDebtExtraPaymentEngine
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Interactive Multi-Chart Visualization Studio comparing **Debt Snowball** vs. **Debt Avalanche**
 * (plus Minimum-Only baseline) across 3 interactive views:
 * 1. **Area Chart**: Remaining Principal Balance trajectory with touch/drag crosshair & tooltip.
 * 2. **Line Chart**: Cumulative Interest Paid over time illustrating the compounding interest gap.
 * 3. **Grouped Bar Chart**: Direct visual comparison of Total Interest Paid and Months to Debt-Free.
 *
 * Includes interactive toggleable legend pills, head-to-head savings impact cards, and an optional
 * live extra monthly payment slider to inspect strategy sensitivity in real time.
 */
@Composable
fun DebtSnowballVsAvalancheChartCard(
    report: DebtStrategyComparisonReport,
    activeStrategy: DebtPayoffStrategy,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    extraBudgetToman: Long? = null,
    onChangeExtraBudget: ((Long) -> Unit)? = null,
    onOpenFullCalculator: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val dataset = remember(report) {
        DebtStrategyChartDataEngine.buildDataset(report)
    }

    var chartMode by remember { mutableStateOf(DebtComparisonChartMode.BALANCE_AREA) }
    var showAvalanche by remember { mutableStateOf(true) }
    var showSnowball by remember { mutableStateOf(true) }
    var showMinimum by remember { mutableStateOf(true) }
    var showFullStudioModal by remember { mutableStateOf(false) }

    var scrubMonth by remember(dataset.maxMonths, report.debtsCount) {
        mutableIntStateOf((dataset.maxMonths / 2).coerceIn(0, dataset.maxMonths))
    }

    var revealed by remember(chartMode, report.debtsCount) { mutableStateOf(false) }
    LaunchedEffect(chartMode, report.debtsCount) { revealed = true }
    val sweepFraction by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "snowball_avalanche_sweep"
    )

    val avalancheColor = ext.positive
    val snowballColor = ext.info
    val baselineColor = ext.warning
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val safeScrubMonth = scrubMonth.coerceIn(0, dataset.maxMonths)
    val scrubbedPoint = remember(dataset, safeScrubMonth) {
        DebtStrategyChartDataEngine.sampleAtMonth(dataset, safeScrubMonth)
    }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_strategy_comparison_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header with Full-Screen Studio Launcher
            TarazinoSectionHeader(
                title = "مصورسازی تعاملی گلوله برفی در برابر بهمن",
                subtitle = chartMode.subtitleFa,
                icon = Icons.AutoMirrored.Filled.ShowChart,
                accentColor = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) avalancheColor else snowballColor,
                trailing = {
                    FilledTonalButton(
                        onClick = { showFullStudioModal = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("debt_viz_open_studio_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = "نمای تمام‌صفحه نمودار",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "نمای کامل",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )

            // 2. 3-Mode Interactive Chart Switcher (Area / Cumulative Interest / Grouped Bars)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DebtComparisonChartMode.entries.forEach { modeOption ->
                    val isSelected = chartMode == modeOption
                    val modeIcon = when (modeOption) {
                        DebtComparisonChartMode.BALANCE_AREA -> Icons.AutoMirrored.Filled.ShowChart
                        DebtComparisonChartMode.CUMULATIVE_INTEREST -> Icons.Filled.Timeline
                        DebtComparisonChartMode.IMPACT_BARS -> Icons.Filled.BarChart
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { chartMode = modeOption },
                        label = {
                            Text(
                                text = modeOption.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("debt_viz_mode_${modeOption.name.lowercase()}")
                    )
                }
            }

            // 3. Head-to-Head Strategy Impact Summary Tiles (Avalanche vs. Snowball)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StrategyComparisonSummaryTile(
                    title = "روش بهمن (Avalanche)",
                    isRecommended = report.recommendedStrategy == DebtPayoffStrategy.AVALANCHE,
                    debtFreeLabel = report.avalanche.debtFreeMonthLabelFa,
                    monthsLabel = SingleDebtExtraPaymentEngine.formatDurationFa(report.avalanche.monthsToDebtFree),
                    totalInterestLabel = PersianCurrencyEngine.formatCompactAmount(
                        report.avalanche.totalInterestPaidToman,
                        currencyUnit,
                        privacyMasked
                    ),
                    savedBadge = if (report.avalanche.interestSavedVsMinimumOnlyToman > 0L) {
                        "صرفه‌جویی ${PersianCurrencyEngine.formatCompactAmount(report.avalanche.interestSavedVsMinimumOnlyToman, currencyUnit, privacyMasked)}"
                    } else {
                        "مبنای مقایسه"
                    },
                    accentColor = avalancheColor,
                    modifier = Modifier.weight(1f)
                )

                StrategyComparisonSummaryTile(
                    title = "گلوله برفی (Snowball)",
                    isRecommended = report.recommendedStrategy == DebtPayoffStrategy.SNOWBALL,
                    debtFreeLabel = report.snowball.debtFreeMonthLabelFa,
                    monthsLabel = SingleDebtExtraPaymentEngine.formatDurationFa(report.snowball.monthsToDebtFree),
                    totalInterestLabel = PersianCurrencyEngine.formatCompactAmount(
                        report.snowball.totalInterestPaidToman,
                        currencyUnit,
                        privacyMasked
                    ),
                    savedBadge = if (report.snowball.interestSavedVsMinimumOnlyToman > 0L) {
                        "صرفه‌جویی ${PersianCurrencyEngine.formatCompactAmount(report.snowball.interestSavedVsMinimumOnlyToman, currencyUnit, privacyMasked)}"
                    } else {
                        "مبنای مقایسه"
                    },
                    accentColor = snowballColor,
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Interactive Toggleable Series Legend Pills (for Area & Cumulative Interest modes)
            if (chartMode != DebtComparisonChartMode.IMPACT_BARS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InteractiveSeriesLegendPill(
                        label = "روش بهمن",
                        color = avalancheColor,
                        enabled = showAvalanche,
                        onToggle = { if (!showAvalanche || showSnowball || showMinimum) showAvalanche = !showAvalanche },
                        testTagName = "debt_viz_legend_avalanche"
                    )
                    InteractiveSeriesLegendPill(
                        label = "گلوله برفی",
                        color = snowballColor,
                        enabled = showSnowball,
                        onToggle = { if (!showSnowball || showAvalanche || showMinimum) showSnowball = !showSnowball },
                        testTagName = "debt_viz_legend_snowball"
                    )
                    InteractiveSeriesLegendPill(
                        label = "فقط حداقل قسط",
                        color = baselineColor,
                        enabled = showMinimum,
                        onToggle = { if (!showMinimum || showAvalanche || showSnowball) showMinimum = !showMinimum },
                        testTagName = "debt_viz_legend_minimum"
                    )
                }
            }

            // 5. Interactive Chart Viewport (AreaChart / Cumulative Interest LineChart / Grouped BarChart)
            AnimatedContent(
                targetState = chartMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "debt_viz_chart_viewport"
            ) { mode ->
                when (mode) {
                    DebtComparisonChartMode.BALANCE_AREA,
                    DebtComparisonChartMode.CUMULATIVE_INTEREST -> {
                        val isInterestMode = mode == DebtComparisonChartMode.CUMULATIVE_INTEREST
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Interactive Floating Tooltip Readout Card
                            InteractiveChartTooltipCard(
                                point = scrubbedPoint,
                                isInterestMode = isInterestMode,
                                showAvalanche = showAvalanche,
                                showSnowball = showSnowball,
                                showMinimum = showMinimum,
                                avalancheColor = avalancheColor,
                                snowballColor = snowballColor,
                                baselineColor = baselineColor,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )

                            // Interactive Multi-Series Canvas with Debt-Free ReferenceLines, crosshair & active dots
                            InteractiveStrategyLineAreaCanvas(
                                dataset = dataset,
                                avalancheDebtFreeMonth = report.avalanche.monthsToDebtFree,
                                snowballDebtFreeMonth = report.snowball.monthsToDebtFree,
                                isInterestMode = isInterestMode,
                                showAvalanche = showAvalanche,
                                showSnowball = showSnowball,
                                showMinimum = showMinimum,
                                scrubMonth = safeScrubMonth,
                                onScrubMonthChange = { scrubMonth = it },
                                sweepFraction = sweepFraction,
                                avalancheColor = avalancheColor,
                                snowballColor = snowballColor,
                                baselineColor = baselineColor,
                                gridColor = gridColor,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }
                    }

                    DebtComparisonChartMode.IMPACT_BARS -> {
                        GroupedImpactBarChartSection(
                            dataset = dataset,
                            avalancheColor = avalancheColor,
                            snowballColor = snowballColor,
                            baselineColor = baselineColor,
                            sweepFraction = sweepFraction,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }
                }
            }

            // 6. Avalanche vs. Snowball Direct Differential Callout Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = avalancheColor.copy(alpha = 0.10f),
                border = BorderStroke(0.75.dp, avalancheColor.copy(alpha = 0.30f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Savings,
                        contentDescription = null,
                        tint = avalancheColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val gapInterestStr = PersianCurrencyEngine.formatAmount(
                            dataset.avalancheVsSnowballInterestGapToman,
                            currencyUnit,
                            privacyMasked
                        )
                        Text(
                            text = if (report.avalancheInterestAdvantageOverSnowballToman > 0L) {
                                "برتری سود روش بهمن نسبت به گلوله برفی: $gapInterestStr"
                            } else {
                                "در چیدمان فعلی، هر دو روش هزینه سود مشابهی دارند"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = report.recommendationSummaryFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 7. Optional Live Extra Monthly Payment Slider (for standalone Exploration on IntelligenceScreen)
            if (extraBudgetToman != null && onChangeExtraBudget != null) {
                HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))
                val sliderMax = remember(report.totalMinimumPaymentToman) {
                    maxOf(report.totalMinimumPaymentToman * 2L, 15_000_000L).coerceAtMost(100_000_000L)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "شبیه‌سازی بودجه مازاد ماهانه روی نمودار:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "+" + PersianCurrencyEngine.formatAmount(extraBudgetToman, currencyUnit, privacyMasked),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = avalancheColor
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            0L to "بدون مازاد",
                            2_000_000L to "+۲ م",
                            5_000_000L to "+۵ م",
                            10_000_000L to "+۱۰ م",
                            20_000_000L to "+۲۰ م"
                        ).forEach { (presetAmt, labelFa) ->
                            val isSelected = extraBudgetToman == presetAmt
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) avalancheColor.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) avalancheColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onChangeExtraBudget(presetAmt) }
                                    .testTag("debt_viz_extra_preset_$presetAmt")
                            ) {
                                Text(
                                    text = labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) avalancheColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Slider(
                        value = extraBudgetToman.toFloat().coerceIn(0f, sliderMax.toFloat()),
                        onValueChange = { raw ->
                            val snapped = ((raw / 250_000f).roundToLong() * 250_000L).coerceAtLeast(0L)
                            onChangeExtraBudget(snapped)
                        },
                        valueRange = 0f..sliderMax.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = avalancheColor,
                            activeTrackColor = avalancheColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt_viz_extra_payment_slider")
                    )
                }
            }

            // 8. Optional Open Full Calculator Button
            if (onOpenFullCalculator != null) {
                OutlinedButton(
                    onClick = onOpenFullCalculator,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("debt_viz_open_full_calculator_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "باز کردن ماشین‌حساب کامل و ویرایش بدهی‌ها",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showFullStudioModal) {
        DebtSnowballVsAvalancheStudioModal(
            report = report,
            dataset = dataset,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            extraBudgetToman = extraBudgetToman,
            onChangeExtraBudget = onChangeExtraBudget,
            onDismiss = { showFullStudioModal = false }
        )
    }
}

@Composable
private fun StrategyComparisonSummaryTile(
    title: String,
    isRecommended: Boolean,
    debtFreeLabel: String,
    monthsLabel: String,
    totalInterestLabel: String,
    savedBadge: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = if (isRecommended) 0.13f else 0.07f),
        border = BorderStroke(
            width = if (isRecommended) 1.25.dp else 0.75.dp,
            color = accentColor.copy(alpha = if (isRecommended) 0.45f else 0.22f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isRecommended) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "پیشنهاد بهینه",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "$monthsLabel ($debtFreeLabel)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "کل سود: $totalInterestLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = savedBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun InteractiveSeriesLegendPill(
    label: String,
    color: Color,
    enabled: Boolean,
    onToggle: () -> Unit,
    testTagName: String
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onToggle)
            .minimumInteractiveComponentSize()
            .testTag(testTagName),
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
        border = BorderStroke(0.75.dp, if (enabled) color.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (enabled) color else color.copy(alpha = 0.25f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InteractiveChartTooltipCard(
    point: AlignedStrategyMonthPoint,
    isInterestMode: Boolean,
    showAvalanche: Boolean,
    showSnowball: Boolean,
    showMinimum: Boolean,
    avalancheColor: Color,
    snowballColor: Color,
    baselineColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_viz_tooltip_card"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ماه ${PersianCurrencyEngine.toPersianDigits(point.monthIndex.toString())} • ${point.monthLabelFa}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isInterestMode) "سود تجمعی تا این ماه" else "مانده کل بدهی در این ماه",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showAvalanche) {
                    val v = if (isInterestMode) point.avalancheCumulativeInterestToman else point.avalancheBalanceToman
                    TooltipStatColumn(
                        label = "روش بهمن",
                        value = PersianCurrencyEngine.formatCompactAmount(v, currencyUnit, privacyMasked),
                        accent = avalancheColor
                    )
                }
                if (showSnowball) {
                    val v = if (isInterestMode) point.snowballCumulativeInterestToman else point.snowballBalanceToman
                    TooltipStatColumn(
                        label = "گلوله برفی",
                        value = PersianCurrencyEngine.formatCompactAmount(v, currencyUnit, privacyMasked),
                        accent = snowballColor
                    )
                }
                if (showMinimum) {
                    val v = if (isInterestMode) point.minimumOnlyCumulativeInterestToman else point.minimumOnlyBalanceToman
                    TooltipStatColumn(
                        label = "حداقل قسط",
                        value = PersianCurrencyEngine.formatCompactAmount(v, currencyUnit, privacyMasked),
                        accent = baselineColor
                    )
                }
            }

            if (point.avalancheInterestAdvantageOverSnowballAtMonthToman > 0L || point.avalancheClearedCount > 0 || point.snowballClearedCount > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "بدهی بسته‌شده: بهمن ${PersianCurrencyEngine.toPersianDigits(point.avalancheClearedCount.toString())} | گلوله برفی ${PersianCurrencyEngine.toPersianDigits(point.snowballClearedCount.toString())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (point.avalancheInterestAdvantageOverSnowballAtMonthToman > 0L) {
                        val gap = PersianCurrencyEngine.formatCompactAmount(
                            point.avalancheInterestAdvantageOverSnowballAtMonthToman,
                            currencyUnit,
                            privacyMasked
                        )
                        Text(
                            text = "برتری بهمن: $gap",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = avalancheColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TooltipStatColumn(
    label: String,
    value: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
    }
}

@Composable
private fun InteractiveStrategyLineAreaCanvas(
    dataset: DebtStrategyChartDataset,
    avalancheDebtFreeMonth: Int,
    snowballDebtFreeMonth: Int,
    isInterestMode: Boolean,
    showAvalanche: Boolean,
    showSnowball: Boolean,
    showMinimum: Boolean,
    scrubMonth: Int,
    onScrubMonthChange: (Int) -> Unit,
    sweepFraction: Float,
    avalancheColor: Color,
    snowballColor: Color,
    baselineColor: Color,
    gridColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val maxVal = if (isInterestMode) {
        dataset.maxCumulativeInterestToman.coerceAtLeast(1L)
    } else {
        dataset.maxBalanceToman.coerceAtLeast(1L)
    }
    val maxMonths = dataset.maxMonths.coerceAtLeast(1)
    val points = dataset.alignedSeries
    val scrubPoint = DebtStrategyChartDataEngine.sampleAtMonth(dataset, scrubMonth)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Y-axis top scale indicator + touch hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "سقف محور: ${PersianCurrencyEngine.formatCompactAmount(maxVal, currencyUnit, privacyMasked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "برای مقایسه ماهانه روی نمودار بکشید ↔",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .pointerInput(maxMonths) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrubMonthChange((frac * maxMonths).roundToInt().coerceIn(0, maxMonths))
                        }
                    }
                }
                .pointerInput(maxMonths) {
                    detectHorizontalDragGestures { change, _ ->
                        if (size.width > 0) {
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrubMonthChange((frac * maxMonths).roundToInt().coerceIn(0, maxMonths))
                        }
                    }
                }
                .testTag("debt_strategy_payoff_canvas")
        ) {
            val padLeft = 8.dp.toPx()
            val padRight = 8.dp.toPx()
            val padTop = 12.dp.toPx()
            val padBottom = 12.dp.toPx()
            val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

            // 4 horizontal grid bands
            for (g in 0..4) {
                val y = padTop + plotH * (g / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(padLeft, y),
                    end = Offset(padLeft + plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (g == 4) null else dashEffect
                )
            }

            fun xFor(monthIdx: Int): Float =
                padLeft + (monthIdx.toFloat() / maxMonths.toFloat()).coerceIn(0f, 1f) * plotW

            fun yFor(valueToman: Long): Float {
                val ratio = (valueToman.toDouble() / maxVal.toDouble()).toFloat().coerceIn(0f, 1f)
                return padTop + plotH * (1f - ratio)
            }

            fun drawSeries(
                color: Color,
                strokeWidthPx: Float,
                dashed: Boolean,
                fillArea: Boolean,
                selector: (AlignedStrategyMonthPoint) -> Long
            ) {
                if (points.size < 2) return
                val linePath = Path()
                val areaPath = Path()
                val visibleCount = (points.size * sweepFraction).roundToInt().coerceIn(2, points.size)
                val step = (visibleCount / 80).coerceAtLeast(1)
                var lastX = padLeft
                var started = false

                var idx = 0
                while (idx < visibleCount) {
                    val pt = points[idx]
                    val px = xFor(pt.monthIndex)
                    val py = yFor(selector(pt))
                    if (!started) {
                        linePath.moveTo(px, py)
                        areaPath.moveTo(px, padTop + plotH)
                        areaPath.lineTo(px, py)
                        started = true
                    } else {
                        linePath.lineTo(px, py)
                        areaPath.lineTo(px, py)
                    }
                    lastX = px
                    idx += step
                }
                val endPt = points[visibleCount - 1]
                val endX = xFor(endPt.monthIndex)
                val endY = yFor(selector(endPt))
                linePath.lineTo(endX, endY)
                areaPath.lineTo(endX, endY)
                lastX = endX

                if (fillArea) {
                    areaPath.lineTo(lastX, padTop + plotH)
                    areaPath.close()
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.24f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + plotH
                        )
                    )
                }

                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(
                        width = strokeWidthPx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (dashed) dashEffect else null
                    )
                )
            }

            // Draw Minimum-Only (dashed), Snowball (cyan), Avalanche (emerald)
            if (showMinimum) {
                drawSeries(
                    color = baselineColor.copy(alpha = 0.80f),
                    strokeWidthPx = 2.1.dp.toPx(),
                    dashed = true,
                    fillArea = false
                ) { pt -> if (isInterestMode) pt.minimumOnlyCumulativeInterestToman else pt.minimumOnlyBalanceToman }
            }
            if (showSnowball) {
                drawSeries(
                    color = snowballColor,
                    strokeWidthPx = 2.8.dp.toPx(),
                    dashed = false,
                    fillArea = !isInterestMode
                ) { pt -> if (isInterestMode) pt.snowballCumulativeInterestToman else pt.snowballBalanceToman }
            }
            if (showAvalanche) {
                drawSeries(
                    color = avalancheColor,
                    strokeWidthPx = 3.2.dp.toPx(),
                    dashed = false,
                    fillArea = true
                ) { pt -> if (isInterestMode) pt.avalancheCumulativeInterestToman else pt.avalancheBalanceToman }
            }

            // Debt-Free Milestone ReferenceLines (Recharts-style finish markers)
            val finishDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            if (showAvalanche && avalancheDebtFreeMonth in 1..maxMonths) {
                val ax = xFor(avalancheDebtFreeMonth)
                drawLine(
                    color = avalancheColor.copy(alpha = 0.50f),
                    start = Offset(ax, padTop),
                    end = Offset(ax, padTop + plotH),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = finishDash
                )
                drawCircle(color = avalancheColor, radius = 4.dp.toPx(), center = Offset(ax, padTop + 4.dp.toPx()))
            }
            if (showSnowball && snowballDebtFreeMonth in 1..maxMonths && snowballDebtFreeMonth != avalancheDebtFreeMonth) {
                val sx = xFor(snowballDebtFreeMonth)
                drawLine(
                    color = snowballColor.copy(alpha = 0.50f),
                    start = Offset(sx, padTop),
                    end = Offset(sx, padTop + plotH),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = finishDash
                )
                drawCircle(color = snowballColor, radius = 4.dp.toPx(), center = Offset(sx, padTop + 4.dp.toPx()))
            }

            // Crosshair cursor & active dot rings at scrubMonth
            val cx = xFor(scrubMonth)
            drawLine(
                color = avalancheColor.copy(alpha = 0.55f),
                start = Offset(cx, padTop),
                end = Offset(cx, padTop + plotH),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            fun drawActiveDot(valueToman: Long, color: Color) {
                val cy = yFor(valueToman)
                drawCircle(color = color.copy(alpha = 0.24f), radius = 8.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = color, radius = 4.6.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 2.0.dp.toPx(), center = Offset(cx, cy))
            }

            if (showMinimum) {
                drawActiveDot(
                    if (isInterestMode) scrubPoint.minimumOnlyCumulativeInterestToman else scrubPoint.minimumOnlyBalanceToman,
                    baselineColor
                )
            }
            if (showSnowball) {
                drawActiveDot(
                    if (isInterestMode) scrubPoint.snowballCumulativeInterestToman else scrubPoint.snowballBalanceToman,
                    snowballColor
                )
            }
            if (showAvalanche) {
                drawActiveDot(
                    if (isInterestMode) scrubPoint.avalancheCumulativeInterestToman else scrubPoint.avalancheBalanceToman,
                    avalancheColor
                )
            }
        }

        // X-axis tick labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ماه ۰",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "ماه ${PersianCurrencyEngine.toPersianDigits((maxMonths / 2).toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "ماه ${PersianCurrencyEngine.toPersianDigits(maxMonths.toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GroupedImpactBarChartSection(
    dataset: DebtStrategyChartDataset,
    avalancheColor: Color,
    snowballColor: Color,
    baselineColor: Color,
    sweepFraction: Float,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_viz_grouped_bar_chart"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Grouped Vertical Column Chart Canvas: Total Interest vs Months to Debt-Free
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نمودار ستونی: سود کل در برابر زمان تسویه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendSwatch("سود کل", avalancheColor)
                        LegendSwatch("مدت (ماه)", snowballColor)
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val padTop = 10.dp.toPx()
                    val padBottom = 6.dp.toPx()
                    val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val groupCount = dataset.impactBars.size.coerceAtLeast(1)
                    val groupWidth = size.width / groupCount.toFloat()

                    for (g in 0..3) {
                        val y = padTop + plotH * (g / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    dataset.impactBars.forEachIndexed { index, metric ->
                        val groupCenter = groupWidth * index + groupWidth / 2f
                        val barW = (groupWidth * 0.24f).coerceAtMost(32.dp.toPx())
                        val gap = 6.dp.toPx()

                        val strategyTint = when (metric.id) {
                            "avalanche" -> avalancheColor
                            "snowball" -> snowballColor
                            else -> baselineColor
                        }

                        // Bar 1: Total Interest Paid
                        val intH = (metric.interestBarFraction * sweepFraction * plotH).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = strategyTint,
                            topLeft = Offset(groupCenter - barW - gap / 2f, padTop + plotH - intH),
                            size = Size(barW, intH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )

                        // Bar 2: Months to Debt-Free
                        val monH = (metric.monthsBarFraction * sweepFraction * plotH).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = strategyTint.copy(alpha = 0.45f),
                            topLeft = Offset(groupCenter + gap / 2f, padTop + plotH - monH),
                            size = Size(barW, monH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }

                // Group X-axis Labels
                Row(modifier = Modifier.fillMaxWidth()) {
                    dataset.impactBars.forEach { metric ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = metric.shortLabelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(metric.monthsToDebtFree.toString())} ماه",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Exact Numeric Comparison Rows for Total Interest & Time Saved
        dataset.impactBars.forEach { metric ->
            val tint = when (metric.id) {
                "avalanche" -> avalancheColor
                "snowball" -> snowballColor
                else -> baselineColor
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.75.dp, tint.copy(alpha = 0.30f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = metric.labelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = tint
                        )
                        Text(
                            text = "${SingleDebtExtraPaymentEngine.formatDurationFa(metric.monthsToDebtFree)} • ${metric.debtFreeMonthLabelFa}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "کل سود: ${PersianCurrencyEngine.formatAmount(metric.totalInterestToman, currencyUnit, privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (metric.interestSavedVsMinimumToman > 0L || metric.monthsSavedVsMinimum > 0) {
                            Text(
                                text = "-${PersianCurrencyEngine.formatCompactAmount(metric.interestSavedVsMinimumToman, currencyUnit, privacyMasked)} سود • ${PersianCurrencyEngine.toPersianDigits(metric.monthsSavedVsMinimum.toString())} ماه زودتر",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tint
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((metric.interestBarFraction * sweepFraction).coerceIn(0.04f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(tint)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendSwatch(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
