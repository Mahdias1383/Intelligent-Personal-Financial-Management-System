package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.CalculatorDebtItem
import com.example.domain.DebtPayoffStrategy
import com.example.domain.DebtStrategyCalculatorEngine
import com.example.domain.DebtStrategyComparisonReport
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Detailed visualization model for a single debt in the Debt Snowball payoff sequence.
 */
data class SnowballPayoffStepVisual(
    val rank: Int,
    val debt: CalculatorDebtItem,
    val attackStartMonthIndex: Int,
    val payoffMonthIndex: Int,
    val baselinePayoffMonthIndex: Int,
    val monthsAcceleratedForThisDebt: Int,
    val payoffDateJalali: String,
    val payoffMonthLabelFa: String,
    val baseMinimumPaymentToman: Long,
    val rolledOverFromPreviousDebtsToman: Long,
    val extraBoosterToman: Long,
    val totalSnowballAttackPowerToman: Long,
    val snowballGrowthMultiplier: Float,
    val shareOfInitialDebtFraction: Float,
    val totalInterestPaidToman: Long
)

/**
 * Full visualization model for the Debt Snowball Payoff Order & Rollover Cascade tool.
 */
data class DebtSnowballVisualizationModel(
    val strategy: DebtPayoffStrategy,
    val totalDebtsCount: Int,
    val totalStartingBalanceToman: Long,
    val totalBaseMinimumPaymentToman: Long,
    val extraMonthlyBoosterToman: Long,
    val peakSnowballMonthlyPowerToman: Long,
    val snowballMonthsToDebtFree: Int,
    val baselineMonthsToDebtFree: Int,
    val totalMonthsSaved: Int,
    val totalInterestSavedToman: Long,
    val debtFreeDateJalali: String,
    val debtFreeMonthLabelFa: String,
    val maxTimelineAxisMonths: Int,
    val steps: List<SnowballPayoffStepVisual>
)

/**
 * Pure domain calculation engine that builds the step-by-step Debt Snowball payoff order,
 * attack start/finish windows, and cumulative payment rollover cascade for visualization.
 */
object DebtSnowballVisualizationEngine {

    fun buildSnowballVisualizationModel(
        report: DebtStrategyComparisonReport,
        strategy: DebtPayoffStrategy = DebtPayoffStrategy.SNOWBALL
    ): DebtSnowballVisualizationModel {
        val projection = if (strategy == DebtPayoffStrategy.SNOWBALL) {
            report.snowball
        } else {
            report.avalanche
        }

        val orderedMilestones = projection.milestones.sortedBy { it.rank }
        val totalBalanceDenom = report.totalStartingBalanceToman.coerceAtLeast(1L).toFloat()

        var cumulativeRolledOverMinPayments = 0L
        var previousPayoffMonth = 0

        val steps = orderedMilestones.mapIndexed { index, milestone ->
            val debt = milestone.debt
            val baseMin = debt.minimumPaymentToman.coerceAtLeast(1L)
            val attackStart = if (index == 0) {
                0
            } else {
                previousPayoffMonth.coerceAtMost((milestone.payoffMonthIndex - 1).coerceAtLeast(0))
            }

            // Estimate standalone baseline months if only paying minimum payment on this single debt
            val monthlyRate = (debt.annualInterestRatePercent.coerceAtLeast(0.0) / 100.0) / 12.0
            val estimatedBaselineMonths = estimateStandaloneBaselineMonths(
                balanceToman = debt.balanceToman,
                monthlyRate = monthlyRate,
                minimumPaymentToman = baseMin
            ).coerceAtLeast(milestone.payoffMonthIndex)

            val monthsSavedForDebt = (estimatedBaselineMonths - milestone.payoffMonthIndex).coerceAtLeast(0)
            val totalAttackPower = baseMin + cumulativeRolledOverMinPayments + report.extraMonthlyPaymentToman
            val multiplier = (totalAttackPower.toFloat() / baseMin.toFloat()).coerceAtLeast(1f)

            val visualStep = SnowballPayoffStepVisual(
                rank = milestone.rank,
                debt = debt,
                attackStartMonthIndex = attackStart,
                payoffMonthIndex = milestone.payoffMonthIndex.coerceAtLeast(1),
                baselinePayoffMonthIndex = estimatedBaselineMonths,
                monthsAcceleratedForThisDebt = monthsSavedForDebt,
                payoffDateJalali = milestone.payoffDateJalali,
                payoffMonthLabelFa = milestone.payoffMonthLabelFa,
                baseMinimumPaymentToman = debt.minimumPaymentToman,
                rolledOverFromPreviousDebtsToman = cumulativeRolledOverMinPayments,
                extraBoosterToman = report.extraMonthlyPaymentToman,
                totalSnowballAttackPowerToman = totalAttackPower,
                snowballGrowthMultiplier = multiplier,
                shareOfInitialDebtFraction = (debt.balanceToman.toFloat() / totalBalanceDenom).coerceIn(0.02f, 1f),
                totalInterestPaidToman = milestone.totalInterestPaidToman
            )

            cumulativeRolledOverMinPayments += debt.minimumPaymentToman
            previousPayoffMonth = milestone.payoffMonthIndex
            visualStep
        }

        val maxBaselineInSteps = steps.maxOfOrNull { it.baselinePayoffMonthIndex } ?: projection.monthsToDebtFree
        val maxAxisMonths = maxOf(
            projection.monthsToDebtFree,
            report.minimumOnlyMonths,
            maxBaselineInSteps,
            1
        )

        val peakPower = report.totalMinimumPaymentToman + report.extraMonthlyPaymentToman

        return DebtSnowballVisualizationModel(
            strategy = strategy,
            totalDebtsCount = report.debtsCount,
            totalStartingBalanceToman = report.totalStartingBalanceToman,
            totalBaseMinimumPaymentToman = report.totalMinimumPaymentToman,
            extraMonthlyBoosterToman = report.extraMonthlyPaymentToman,
            peakSnowballMonthlyPowerToman = peakPower,
            snowballMonthsToDebtFree = projection.monthsToDebtFree,
            baselineMonthsToDebtFree = report.minimumOnlyMonths,
            totalMonthsSaved = projection.monthsSavedVsMinimumOnly,
            totalInterestSavedToman = projection.interestSavedVsMinimumOnlyToman,
            debtFreeDateJalali = projection.debtFreeDateJalali,
            debtFreeMonthLabelFa = projection.debtFreeMonthLabelFa,
            maxTimelineAxisMonths = maxAxisMonths,
            steps = steps
        )
    }

    private fun estimateStandaloneBaselineMonths(
        balanceToman: Long,
        monthlyRate: Double,
        minimumPaymentToman: Long
    ): Int {
        if (balanceToman <= 0L) return 1
        if (monthlyRate <= 0.00001) {
            return ceil(balanceToman.toDouble() / minimumPaymentToman.coerceAtLeast(1L).toDouble())
                .toInt()
                .coerceIn(1, DebtStrategyCalculatorEngine.MAX_SIMULATION_MONTHS)
        }
        var bal = balanceToman.toDouble()
        var months = 0
        val minPay = minimumPaymentToman.toDouble()
        while (bal > 0.5 && months < DebtStrategyCalculatorEngine.MAX_SIMULATION_MONTHS) {
            months++
            val interest = bal * monthlyRate
            val effectivePay = maxOf(minPay, interest + 10_000.0)
            bal = (bal + interest - effectivePay).coerceAtLeast(0.0)
        }
        return months.coerceAtLeast(1)
    }
}

/**
 * Interactive **Debt Snowball Payoff Order & Rollover Cascade Visualization Tool**.
 *
 * Shows users the exact payoff order for multiple debts to accelerate debt-free progress:
 * 1. **Gantt / Waterfall Payoff Order Timeline Canvas:** Visualizes each debt in ranked payoff order,
 *    distinguishing its minimum-payment holding phase, active snowball attack phase, and shaved-off baseline months,
 *    with cascading arrows showing where freed payments roll over into the next debt.
 * 2. **Compounding Snowball Power Breakdown Bar:** Visualizes how the monthly attack power grows at each step
 *    (`قسط پایه` + `سرریز اقساط تسویه‌شده قبلی` + `بودجه مازاد ماهانه`).
 * 3. **Step-by-Step Ranked Payoff Order Cards:** Interactive sequence cards from smallest balance (Step 1) to final debt-free milestone.
 */
@Composable
fun DebtSnowballPayoffOrderVisualizationCard(
    report: DebtStrategyComparisonReport,
    activeStrategy: DebtPayoffStrategy = DebtPayoffStrategy.SNOWBALL,
    onSelectStrategy: ((DebtPayoffStrategy) -> Unit)? = null,
    onOpenFullCalculator: (() -> Unit)? = null,
    priorityConfig: com.example.domain.DebtPriorityConfig = com.example.domain.DebtPriorityConfig(),
    onOpenPriorityConfig: (() -> Unit)? = null,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val model = remember(report, activeStrategy) {
        DebtSnowballVisualizationEngine.buildSnowballVisualizationModel(
            report = report,
            strategy = activeStrategy
        )
    }

    var selectedStepIndex by remember(model.steps.size, activeStrategy) {
        mutableIntStateOf(0)
    }
    val safeSelectedIndex = selectedStepIndex.coerceIn(0, (model.steps.size - 1).coerceAtLeast(0))
    val focusedStep = model.steps.getOrNull(safeSelectedIndex)

    val sweepProgress = rememberSpringFloatAnimatable(
        targetValue = 1f,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val primaryAccent = if (activeStrategy == DebtPayoffStrategy.SNOWBALL) ext.info else ext.positive

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = primaryAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_snowball_payoff_order_visualization_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Row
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
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(primaryAccent.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.AcUnit,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "نقشه تصویری گلوله برفی و ترتیب تسویه بدهی‌ها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "حذف مرحله‌به‌مرحله بدهی‌ها از کوچک‌ترین مانده و سرریز اقساط به بدهی بعدی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (model.totalMonthsSaved > 0) {
                    TarazinoStatusPill(
                        text = "${PersianCurrencyEngine.toPersianDigits(model.totalMonthsSaved.toString())} ماه سریع‌تر",
                        accentColor = ext.positive
                    )
                }
            }

            // Active Automated Debt Priority Rule Bar + Configure Button
            if (onOpenPriorityConfig != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = primaryAccent.copy(alpha = 0.10f),
                    border = BorderStroke(0.9.dp, primaryAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPriorityConfig() }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("snowball_viz_open_priority_config_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = com.example.domain.DebtPriorityRulesEngine.activeRuleSummaryBadgeFa(priorityConfig),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TarazinoStatusPill(
                            text = "تنظیم قوانین",
                            accentColor = primaryAccent
                        )
                    }
                }
            }

            // Optional Strategy Mode Switcher Chips (Snowball vs Avalanche Order)
            if (onSelectStrategy != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeStrategy == DebtPayoffStrategy.SNOWBALL,
                        onClick = { onSelectStrategy(DebtPayoffStrategy.SNOWBALL) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "ترتیب گلوله برفی (کمترین مانده)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (activeStrategy == DebtPayoffStrategy.SNOWBALL) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.info.copy(alpha = 0.20f),
                            selectedLabelColor = ext.info,
                            selectedLeadingIconColor = ext.info
                        ),
                        modifier = Modifier.testTag("snowball_viz_mode_snowball")
                    )

                    FilterChip(
                        selected = activeStrategy == DebtPayoffStrategy.AVALANCHE,
                        onClick = { onSelectStrategy(DebtPayoffStrategy.AVALANCHE) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "ترتیب بهمن (بیشترین نرخ سود)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.positive.copy(alpha = 0.20f),
                            selectedLabelColor = ext.positive,
                            selectedLeadingIconColor = ext.positive
                        ),
                        modifier = Modifier.testTag("snowball_viz_mode_avalanche")
                    )
                }
            }

            if (model.steps.isNotEmpty()) {
                // 2. Interactive Waterfall / Gantt Payoff Order Timeline Canvas
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.24f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "خط زمانی آبشاری تسویه (لمس هر ردیف برای جزئیات سرریز)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "آزادی کامل: ${model.debtFreeMonthLabelFa}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                        }

                        // Legend for the 3 bar zones
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimelineLegendDot(
                                color = primaryAccent,
                                labelFa = "فاز حمله متمرکز گلوله‌برفی"
                            )
                            TimelineLegendDot(
                                color = primaryAccent.copy(alpha = 0.35f),
                                labelFa = "پرداخت حداقل قسط (قبل از نوبت)"
                            )
                            TimelineLegendDot(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                labelFa = "زمان حذف‌شده نسبت به حالت عادی"
                            )
                        }

                        val rowHeightDp = 42.dp
                        val chartHeightDp = (rowHeightDp * model.steps.size).coerceIn(84.dp, 280.dp)
                        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        val savedGhostColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                        val positiveColor = ext.positive

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chartHeightDp)
                                .pointerInput(model.steps) {
                                    detectTapGestures { offset ->
                                        if (model.steps.isEmpty() || size.height <= 0) return@detectTapGestures
                                        val rowH = size.height.toFloat() / model.steps.size.toFloat()
                                        val tappedIdx = (offset.y / rowH).toInt().coerceIn(0, model.steps.lastIndex)
                                        selectedStepIndex = tappedIdx
                                    }
                                }
                                .testTag("debt_snowball_payoff_order_canvas")
                        ) {
                            val stepCount = model.steps.size
                            if (stepCount == 0) return@Canvas
                            val rowH = size.height / stepCount.toFloat()
                            val maxMonths = model.maxTimelineAxisMonths.coerceAtLeast(1).toFloat()
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)

                            // Vertical timeline grid lines (25%, 50%, 75%, 100%)
                            for (q in 1..4) {
                                val x = size.width * (q / 4f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }

                            model.steps.forEachIndexed { idx, step ->
                                val isSelected = idx == safeSelectedIndex
                                val rowTop = idx * rowH
                                val barHeight = (rowH * 0.46f).coerceIn(12.dp.toPx(), 20.dp.toPx())
                                val barTop = rowTop + (rowH - barHeight) / 2f
                                val cornerR = CornerRadius(barHeight / 2f, barHeight / 2f)

                                if (isSelected) {
                                    drawRoundRect(
                                        color = primaryAccent.copy(alpha = 0.11f),
                                        topLeft = Offset(0f, rowTop + 2.dp.toPx()),
                                        size = Size(size.width, rowH - 4.dp.toPx()),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                }

                                val baselineEndRatio = (step.baselinePayoffMonthIndex.toFloat() / maxMonths).coerceIn(0.06f, 1f)
                                val attackStartRatio = (step.attackStartMonthIndex.toFloat() / maxMonths).coerceIn(0f, 0.95f)
                                val payoffEndRatio = (step.payoffMonthIndex.toFloat() / maxMonths).coerceIn(attackStartRatio + 0.04f, 1f)

                                val baselineWidth = size.width * baselineEndRatio * sweepProgress
                                val attackStartX = size.width * attackStartRatio * sweepProgress
                                val payoffEndX = size.width * payoffEndRatio * sweepProgress

                                // 1. Baseline Ghost Track (shows how long the debt would have lasted without Snowball)
                                if (baselineWidth > payoffEndX + 4.dp.toPx()) {
                                    drawRoundRect(
                                        color = savedGhostColor,
                                        topLeft = Offset(0f, barTop),
                                        size = Size(baselineWidth, barHeight),
                                        cornerRadius = cornerR
                                    )
                                    drawRoundRect(
                                        color = positiveColor.copy(alpha = 0.45f),
                                        topLeft = Offset(0f, barTop),
                                        size = Size(baselineWidth, barHeight),
                                        cornerRadius = cornerR,
                                        style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
                                    )
                                }

                                // 2. Minimum-payment holding phase before Snowball focus arrives (0 -> attackStartX)
                                if (attackStartX > 2.dp.toPx()) {
                                    drawRoundRect(
                                        color = primaryAccent.copy(alpha = 0.32f),
                                        topLeft = Offset(0f, barTop),
                                        size = Size(payoffEndX, barHeight),
                                        cornerRadius = cornerR
                                    )
                                }

                                // 3. Active Focused Snowball Attack Phase (attackStartX -> payoffEndX)
                                val activeAttackWidth = (payoffEndX - attackStartX).coerceAtLeast(10.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            primaryAccent,
                                            if (isSelected) positiveColor else primaryAccent.copy(alpha = 0.85f)
                                        ),
                                        startX = attackStartX,
                                        endX = attackStartX + activeAttackWidth
                                    ),
                                    topLeft = Offset(attackStartX, barTop),
                                    size = Size(activeAttackWidth, barHeight),
                                    cornerRadius = cornerR
                                )

                                // 4. Completion Milestone Dot at payoffEndX
                                val dotCenter = Offset(
                                    payoffEndX.coerceIn(8.dp.toPx(), size.width - 8.dp.toPx()),
                                    barTop + barHeight / 2f
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = if (isSelected) 5.dp.toPx() else 3.8.dp.toPx(),
                                    center = dotCenter
                                )

                                // 5. Cascading Rollover Connector Line to Next Debt's Attack Phase
                                if (idx < model.steps.lastIndex) {
                                    val nextRowTop = (idx + 1) * rowH
                                    val nextBarTop = nextRowTop + (rowH - barHeight) / 2f
                                    drawLine(
                                        color = positiveColor.copy(alpha = 0.75f),
                                        start = Offset(dotCenter.x, barTop + barHeight),
                                        end = Offset(dotCenter.x, nextBarTop),
                                        strokeWidth = 2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }

                        // Bottom Timeline Axis Labels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "شروع (ماه ۱)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "ماه ${PersianCurrencyEngine.toPersianDigits((model.maxTimelineAxisMonths / 2).coerceAtLeast(1).toString())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "سقف عادی: ماه ${PersianCurrencyEngine.toPersianDigits(model.baselineMonthsToDebtFree.toString())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 3. Focused Step Compounding Snowball Power Breakdown Box
                focusedStep?.let { step ->
                    SnowballStepRolloverBreakdownBox(
                        step = step,
                        primaryAccent = primaryAccent,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked
                    )
                }

                // 4. Ranked Payoff Order Sequence List (Tap any card to focus on the timeline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_snowball_payoff_order_steps_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ترتیب گام‌به‌گام حذف بدهی‌ها (${PersianCurrencyEngine.toPersianDigits(model.steps.size.toString())} گام تا آزادی کامل)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    model.steps.forEachIndexed { idx, step ->
                        val isSelected = idx == safeSelectedIndex
                        SnowballRankedOrderStepRow(
                            step = step,
                            isSelected = isSelected,
                            primaryAccent = primaryAccent,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onClick = { selectedStepIndex = idx }
                        )
                    }
                }
            }

            if (onOpenFullCalculator != null) {
                OutlinedButton(
                    onClick = onOpenFullCalculator,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snowball_viz_open_full_calculator_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ورود و ویرایش چند بدهی در ماشین‌حساب گلوله برفی",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineLegendDot(
    color: Color,
    labelFa: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = labelFa,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SnowballStepRolloverBreakdownBox(
    step: SnowballPayoffStepVisual,
    primaryAccent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val totalPower = step.totalSnowballAttackPowerToman.coerceAtLeast(1L).toFloat()
    val baseFrac = (step.baseMinimumPaymentToman.toFloat() / totalPower).coerceIn(0.08f, 1f)
    val rolloverFrac = (step.rolledOverFromPreviousDebtsToman.toFloat() / totalPower).coerceIn(0f, 1f)
    val extraFrac = (step.extraBoosterToman.toFloat() / totalPower).coerceIn(0f, 1f)

    val multiplierFormatted = PersianCurrencyEngine.toPersianDigits(
        String.format(Locale.US, "%.1f", step.snowballGrowthMultiplier)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = primaryAccent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("snowball_focused_step_breakdown_box")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(primaryAccent)
                    ) {
                        Text(
                            text = PersianCurrencyEngine.toPersianDigits(step.rank.toString()),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "گام ${PersianCurrencyEngine.toPersianDigits(step.rank.toString())}: ${step.debt.name}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "حمله متمرکز از ماه ${
                                PersianCurrencyEngine.toPersianDigits((step.attackStartMonthIndex + 1).toString())
                            } تا تسویه کامل در ماه ${
                                PersianCurrencyEngine.toPersianDigits(step.payoffMonthIndex.toString())
                            } (${step.payoffMonthLabelFa})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TarazinoStatusPill(
                    text = "قدرت ${multiplierFormatted}×",
                    accentColor = ext.positive
                )
            }

            // Stacked 3-Segment Snowball Attack Power Bar
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(baseFrac.coerceAtLeast(0.05f))
                            .fillMaxHeight()
                            .background(primaryAccent)
                    )
                    if (rolloverFrac > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(rolloverFrac)
                                .fillMaxHeight()
                                .background(ext.positive)
                        )
                    }
                    if (extraFrac > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(extraFrac)
                                .fillMaxHeight()
                                .background(ext.warning)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "قسط پایه: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(step.baseMinimumPaymentToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "سرریز قبلی: +${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(step.rolledOverFromPreviousDebtsToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.positive,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "کل حمله ماهانه: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(step.totalSnowballAttackPowerToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SnowballRankedOrderStepRow(
    step: SnowballPayoffStepVisual,
    isSelected: Boolean,
    primaryAccent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalTarazinoColors.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            primaryAccent.copy(alpha = 0.13f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.50f)
        },
        border = BorderStroke(
            width = if (isSelected) 1.3.dp else 0.8.dp,
            color = if (isSelected) primaryAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("snowball_payoff_order_step_${step.rank}")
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
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) primaryAccent else primaryAccent.copy(alpha = 0.18f))
                ) {
                    Text(
                        text = PersianCurrencyEngine.toPersianDigits(step.rank.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = if (isSelected) Color.White else primaryAccent
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = step.debt.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (step.rank == 1) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ext.positive.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "هدف اول",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.positive,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "مانده: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(step.debt.balanceToman, currencyUnit)
                        } • قدرت پرداخت: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(step.totalSnowballAttackPowerToman, currencyUnit)
                        }/ماه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "تسویه در ماه ${PersianCurrencyEngine.toPersianDigits(step.payoffMonthIndex.toString())}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryAccent
                )
                Text(
                    text = if (step.monthsAcceleratedForThisDebt > 0) {
                        "${PersianCurrencyEngine.toPersianDigits(step.monthsAcceleratedForThisDebt.toString())} ماه زودتر"
                    } else {
                        step.payoffMonthLabelFa
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (step.monthsAcceleratedForThisDebt > 0) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
