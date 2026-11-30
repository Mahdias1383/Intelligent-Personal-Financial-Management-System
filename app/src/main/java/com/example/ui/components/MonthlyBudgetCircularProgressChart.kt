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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryIconKey
import com.example.domain.BudgetCategoryStatus
import com.example.domain.MonthlyBudgetSummaryReport
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CircularChartViewMode(val labelFa: String) {
    RADIAL_GAUGE("گیج حلقه‌ای کل بودجه"),
    CATEGORY_DONUT_RING("تفکیک حلقه‌ای دسته‌ها")
}

data class CircularBudgetSlice(
    val id: Long,
    val nameFa: String,
    val iconKey: BudgetCategoryIconKey,
    val spentToman: Long,
    val limitToman: Long,
    val shareOfLimitFraction: Float,
    val shareOfSpentFraction: Float,
    val utilizationPercent: Int,
    val colorHex: Long,
    val status: BudgetCategoryStatus
)

data class MonthlyBudgetCircularChartModel(
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val totalSpentToman: Long,
    val totalLimitToman: Long,
    val remainingBudgetToman: Long,
    val overspentToman: Long,
    val utilizationPercent: Int,
    val clampedProgressFraction: Float,
    val overspendFraction: Float,
    val overallStatus: BudgetCategoryStatus,
    val slices: List<CircularBudgetSlice>,
    val hasConfiguredCategories: Boolean
)

/**
 * Pure domain calculation engine for the Circular Budget Progress Chart.
 * Computes exact sweep angles, utilization ratios, category slices, and threshold flags
 * for visualizing current month's total spending against a set monthly budget limit.
 */
object MonthlyBudgetCircularChartEngine {

    fun buildChartModel(
        report: MonthlyBudgetSummaryReport,
        fallbackMonthlyBudgetLimitToman: Long = 0L,
        fallbackSpentToman: Long = 0L
    ): MonthlyBudgetCircularChartModel {
        val hasCategories = report.allItems.isNotEmpty()
        val effectiveLimit = if (hasCategories) {
            report.totalLimitToman.coerceAtLeast(1L)
        } else {
            fallbackMonthlyBudgetLimitToman.coerceAtLeast(0L)
        }
        val effectiveSpent = if (hasCategories) {
            report.totalSpentToman.coerceAtLeast(0L)
        } else {
            fallbackSpentToman.coerceAtLeast(0L)
        }

        val remaining = (effectiveLimit - effectiveSpent).coerceAtLeast(0L)
        val overspent = (effectiveSpent - effectiveLimit).coerceAtLeast(0L)
        val utilizationPct = if (effectiveLimit > 0L) {
            ((effectiveSpent.toDouble() / effectiveLimit.toDouble()) * 100.0).roundToInt()
        } else {
            0
        }
        val clampedProgress = if (effectiveLimit > 0L) {
            (effectiveSpent.toFloat() / effectiveLimit.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val overspendFrac = if (effectiveLimit > 0L && effectiveSpent > effectiveLimit) {
            ((effectiveSpent - effectiveLimit).toFloat() / effectiveLimit.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val status = when {
            effectiveLimit <= 0L -> BudgetCategoryStatus.HEALTHY
            effectiveSpent > effectiveLimit -> BudgetCategoryStatus.OVER_BUDGET
            utilizationPct >= 80 -> BudgetCategoryStatus.WARNING
            else -> BudgetCategoryStatus.HEALTHY
        }

        val totalSpentDenominator = effectiveSpent.coerceAtLeast(1L).toFloat()
        val totalLimitDenominator = effectiveLimit.coerceAtLeast(1L).toFloat()

        val slices = report.allItems.map { item ->
            CircularBudgetSlice(
                id = item.entity.id,
                nameFa = item.entity.name,
                iconKey = item.entity.iconKeyEnum,
                spentToman = item.entity.actualSpentToman,
                limitToman = item.entity.monthlyLimitToman,
                shareOfLimitFraction = (item.entity.actualSpentToman.toFloat() / totalLimitDenominator).coerceIn(0f, 1f),
                shareOfSpentFraction = (item.entity.actualSpentToman.toFloat() / totalSpentDenominator).coerceIn(0f, 1f),
                utilizationPercent = item.utilizationPercent,
                colorHex = item.entity.colorHex,
                status = item.status
            )
        }

        return MonthlyBudgetCircularChartModel(
            yearMonthJalali = report.yearMonthJalali,
            monthTitleFa = report.monthTitleFa,
            totalSpentToman = effectiveSpent,
            totalLimitToman = effectiveLimit,
            remainingBudgetToman = remaining,
            overspentToman = overspent,
            utilizationPercent = utilizationPct,
            clampedProgressFraction = clampedProgress,
            overspendFraction = overspendFrac,
            overallStatus = status,
            slices = slices,
            hasConfiguredCategories = hasCategories
        )
    }
}

/**
 * Interactive Recharts-style Circular Progress & Radial Gauge Chart Card.
 * Visualizes the current month's total spending against the set monthly budget limit with:
 * - Animated radial progress gauge (with 80% warning tick, 100% limit cap, and inner category ring)
 * - Switchable mode between Radial Gauge (گیج حلقه‌ای کل بودجه) and Category Donut Ring (تفکیک حلقه‌ای دسته‌ها)
 * - Tap-to-inspect category slice tooltip & real-time remaining vs overspent status telemetry.
 */
@Composable
fun MonthlyBudgetCircularProgressChartCard(
    report: MonthlyBudgetSummaryReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    fallbackMonthlyBudgetLimitToman: Long = 0L,
    fallbackSpentToman: Long = 0L,
    onCreateStarterTemplates: (() -> Unit)? = null,
    onOpenBudgetTracker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val model = remember(report, fallbackMonthlyBudgetLimitToman, fallbackSpentToman) {
        MonthlyBudgetCircularChartEngine.buildChartModel(
            report = report,
            fallbackMonthlyBudgetLimitToman = fallbackMonthlyBudgetLimitToman,
            fallbackSpentToman = fallbackSpentToman
        )
    }

    var viewMode by remember { mutableStateOf(CircularChartViewMode.RADIAL_GAUGE) }
    var selectedSliceId by remember { mutableStateOf<Long?>(null) }

    val selectedSlice = remember(model.slices, selectedSliceId) {
        model.slices.firstOrNull { it.id == selectedSliceId }
    }

    val animatedProgress = rememberSpringFloatAnimatable(
        targetValue = model.clampedProgressFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val animatedOverspend = rememberSpringFloatAnimatable(
        targetValue = model.overspendFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val statusColor = when (model.overallStatus) {
        BudgetCategoryStatus.OVER_BUDGET -> ext.danger
        BudgetCategoryStatus.WARNING -> ext.warning
        BudgetCategoryStatus.HEALTHY -> ext.positive
    }

    val statusLabelFa = when (model.overallStatus) {
        BudgetCategoryStatus.OVER_BUDGET -> "عبور از سقف بودجه"
        BudgetCategoryStatus.WARNING -> "در آستانه سقف (۸۰٪+)"
        BudgetCategoryStatus.HEALTHY -> "در محدوده امن بودجه"
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = statusColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_budget_circular_progress_chart_card")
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.DonutLarge,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "نمودار دایره‌ای مصرف بودجه (${model.monthTitleFa})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "مقایسه کل هزینه‌های ماه جاری با سقف بودجه تعیین‌شده",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TarazinoStatusPill(
                    text = "${PersianCurrencyEngine.toPersianDigits(model.utilizationPercent.toString())}٪ مصرف",
                    accentColor = statusColor
                )
            }

            // 2. View Mode Switcher Chips (Radial Gauge vs Category Donut Ring)
            if (model.slices.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularChartViewMode.entries.forEach { mode ->
                        val isSelected = viewMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewMode = mode },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (mode == CircularChartViewMode.RADIAL_GAUGE) {
                                        Icons.Default.Speed
                                    } else {
                                        Icons.Default.PieChart
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = mode.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = statusColor.copy(alpha = 0.18f),
                                selectedLabelColor = statusColor,
                                selectedLeadingIconColor = statusColor
                            ),
                            modifier = Modifier.testTag("circular_chart_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // 3. Interactive Recharts-Style Circular Progress Canvas + Center Telemetry
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp)
                    .testTag("monthly_budget_circular_canvas_box")
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                val secondaryTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                val warningColor = ext.warning
                val dangerColor = ext.danger
                val positiveColor = ext.positive

                Canvas(
                    modifier = Modifier
                        .size(226.dp)
                        .pointerInput(model.slices, viewMode) {
                            detectTapGestures { tapOffset ->
                                if (model.slices.isEmpty()) return@detectTapGestures
                                val centerX = size.width / 2f
                                val centerY = size.height / 2f
                                val dx = tapOffset.x - centerX
                                val dy = tapOffset.y - centerY
                                val dist = hypot(dx, dy)
                                val outerR = minOf(size.width, size.height).toFloat() / 2f
                                if (dist < outerR * 0.42f || dist > outerR * 1.05f) {
                                    selectedSliceId = null
                                    return@detectTapGestures
                                }
                                // Calculate angle from top (-90 deg = 0..360 clockwise)
                                var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                if (angleDeg < 0f) angleDeg += 360f

                                var cumulativeAngle = 0f
                                val totalDenominator = if (viewMode == CircularChartViewMode.CATEGORY_DONUT_RING) {
                                    maxOf(model.totalLimitToman, model.totalSpentToman, 1L).toFloat()
                                } else {
                                    model.totalSpentToman.coerceAtLeast(1L).toFloat()
                                }
                                var hitId: Long? = null
                                for (slice in model.slices) {
                                    val sweep = (slice.spentToman.toFloat() / totalDenominator) * 360f
                                    if (angleDeg >= cumulativeAngle && angleDeg <= cumulativeAngle + sweep) {
                                        hitId = slice.id
                                        break
                                    }
                                    cumulativeAngle += sweep
                                }
                                selectedSliceId = if (selectedSliceId == hitId) null else hitId
                            }
                        }
                        .testTag("monthly_budget_circular_progress_canvas")
                ) {
                    val minDim = size.minDimension
                    val outerStrokeWidth = 22.dp.toPx()
                    val innerStrokeWidth = 11.dp.toPx()
                    val outerDiameter = minDim - outerStrokeWidth - 8.dp.toPx()
                    val outerTopLeft = Offset(
                        (size.width - outerDiameter) / 2f,
                        (size.height - outerDiameter) / 2f
                    )
                    val outerArcSize = Size(outerDiameter, outerDiameter)

                    if (viewMode == CircularChartViewMode.RADIAL_GAUGE) {
                        // Recharts RadialBarChart 270-degree Gauge Style (starts at 135 deg, sweeps 270 deg)
                        val startAngle = 135f
                        val fullSweep = 270f

                        // Outer Background Budget Limit Track (100% Limit)
                        drawArc(
                            color = trackColor,
                            startAngle = startAngle,
                            sweepAngle = fullSweep,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerArcSize,
                            style = Stroke(width = outerStrokeWidth, cap = StrokeCap.Round)
                        )

                        // Active Spending Progress Arc
                        val activeSweep = (fullSweep * animatedProgress).coerceIn(0f, fullSweep)
                        if (activeSweep > 0.5f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        positiveColor,
                                        statusColor,
                                        statusColor
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f)
                                ),
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = outerTopLeft,
                                size = outerArcSize,
                                style = Stroke(width = outerStrokeWidth, cap = StrokeCap.Round)
                            )
                        }

                        // Overspend Highlight Arc if spending exceeds 100% of monthly limit
                        if (animatedOverspend > 0.01f) {
                            val overSweep = (fullSweep * animatedOverspend).coerceIn(4f, 90f)
                            drawArc(
                                color = dangerColor.copy(alpha = 0.92f),
                                startAngle = startAngle + fullSweep - overSweep,
                                sweepAngle = overSweep,
                                useCenter = false,
                                topLeft = outerTopLeft,
                                size = outerArcSize,
                                style = Stroke(width = outerStrokeWidth + 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // 80% Warning Threshold Tick Marker on Outer Gauge
                        val warningAngleRad = ((startAngle + fullSweep * 0.80f) * PI / 180.0)
                        val outerRadius = outerDiameter / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val tickInner = outerRadius - outerStrokeWidth * 0.65f
                        val tickOuter = outerRadius + outerStrokeWidth * 0.65f
                        drawLine(
                            color = warningColor,
                            start = Offset(
                                center.x + (tickInner * cos(warningAngleRad)).toFloat(),
                                center.y + (tickInner * sin(warningAngleRad)).toFloat()
                            ),
                            end = Offset(
                                center.x + (tickOuter * cos(warningAngleRad)).toFloat(),
                                center.y + (tickOuter * sin(warningAngleRad)).toFloat()
                            ),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Concentric Inner Ring: Category Share Breakdown
                        val innerGap = 18.dp.toPx()
                        val innerDiameter = outerDiameter - (outerStrokeWidth + innerStrokeWidth) - innerGap
                        val innerTopLeft = Offset(
                            (size.width - innerDiameter) / 2f,
                            (size.height - innerDiameter) / 2f
                        )
                        val innerArcSize = Size(innerDiameter, innerDiameter)

                        drawArc(
                            color = secondaryTrackColor,
                            startAngle = startAngle,
                            sweepAngle = fullSweep,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = innerArcSize,
                            style = Stroke(width = innerStrokeWidth, cap = StrokeCap.Round)
                        )

                        if (model.slices.isNotEmpty() && model.totalSpentToman > 0L) {
                            var currentStart = startAngle
                            val totalCategorySweep = activeSweep.coerceAtLeast(12f)
                            val gapDeg = if (model.slices.size > 1) 2.2f else 0f
                            for (slice in model.slices) {
                                if (slice.spentToman <= 0L) continue
                                val rawSweep = slice.shareOfSpentFraction * totalCategorySweep
                                val segSweep = (rawSweep - gapDeg).coerceAtLeast(2f)
                                val isSelected = slice.id == selectedSliceId
                                drawArc(
                                    color = Color(slice.colorHex),
                                    startAngle = currentStart,
                                    sweepAngle = segSweep,
                                    useCenter = false,
                                    topLeft = innerTopLeft,
                                    size = innerArcSize,
                                    style = Stroke(
                                        width = if (isSelected) innerStrokeWidth + 4.dp.toPx() else innerStrokeWidth,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                currentStart += rawSweep
                            }
                        }
                    } else {
                        // 360-degree Recharts Pie/Donut Ring comparing Category Spending vs Remaining Budget Limit
                        val startAngleTop = -90f
                        drawArc(
                            color = trackColor,
                            startAngle = startAngleTop,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerArcSize,
                            style = Stroke(width = outerStrokeWidth, cap = StrokeCap.Butt)
                        )

                        val totalCircleBase = maxOf(model.totalLimitToman, model.totalSpentToman, 1L).toFloat()
                        var runningAngle = startAngleTop
                        val gapDeg = if (model.slices.size > 1) 2f else 0f

                        for (slice in model.slices) {
                            if (slice.spentToman <= 0L) continue
                            val sliceFullSweep = (slice.spentToman.toFloat() / totalCircleBase) * 360f * animatedProgress
                            val visibleSweep = (sliceFullSweep - gapDeg).coerceAtLeast(2f)
                            val isSelected = slice.id == selectedSliceId
                            drawArc(
                                color = Color(slice.colorHex),
                                startAngle = runningAngle,
                                sweepAngle = visibleSweep,
                                useCenter = false,
                                topLeft = outerTopLeft,
                                size = outerArcSize,
                                style = Stroke(
                                    width = if (isSelected) outerStrokeWidth + 5.dp.toPx() else outerStrokeWidth,
                                    cap = StrokeCap.Butt
                                )
                            )
                            runningAngle += sliceFullSweep
                        }
                    }
                }

                // Center Readout inside Circular Progress Chart
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 36.dp)
                ) {
                    if (selectedSlice != null) {
                        val sliceColor = Color(selectedSlice.colorHex)
                        Text(
                            text = selectedSlice.nameFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = sliceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(selectedSlice.utilizationPercent.toString())}٪",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = sliceColor
                        )
                        Text(
                            text = if (privacyMasked) {
                                "••••"
                            } else {
                                PersianCurrencyEngine.formatAmount(selectedSlice.spentToman, currencyUnit)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "از سقف ${
                                if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(selectedSlice.limitToman, currencyUnit)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "مصرف کل ماه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(model.utilizationPercent.toString())}٪",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                            fontWeight = FontWeight.Black,
                            color = statusColor,
                            modifier = Modifier.testTag("circular_chart_center_percent_text")
                        )
                        Text(
                            text = if (privacyMasked) {
                                "••••"
                            } else {
                                PersianCurrencyEngine.formatAmount(model.totalSpentToman, currencyUnit)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "از سقف ${
                                if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(model.totalLimitToman, currencyUnit)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Three-Column Metric Strip: Spent vs Budget Limit vs Remaining/Overspent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularChartKpiTile(
                    labelFa = "هزینه‌شده ماه",
                    valueText = if (privacyMasked) {
                        "••••"
                    } else {
                        PersianCurrencyEngine.formatAmount(model.totalSpentToman, currencyUnit)
                    },
                    accentColor = statusColor,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("circular_chart_kpi_spent")
                )
                CircularChartKpiTile(
                    labelFa = "سقف بودجه ماهانه",
                    valueText = if (privacyMasked) {
                        "••••"
                    } else {
                        PersianCurrencyEngine.formatAmount(model.totalLimitToman, currencyUnit)
                    },
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("circular_chart_kpi_limit")
                )
                CircularChartKpiTile(
                    labelFa = if (model.overspentToman > 0L) "عبور از سقف" else "مانده مجاز",
                    valueText = if (privacyMasked) {
                        "••••"
                    } else if (model.overspentToman > 0L) {
                        PersianCurrencyEngine.formatAmount(model.overspentToman, currencyUnit)
                    } else {
                        PersianCurrencyEngine.formatAmount(model.remainingBudgetToman, currencyUnit)
                    },
                    accentColor = if (model.overspentToman > 0L) ext.danger else ext.positive,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("circular_chart_kpi_remaining")
                )
            }

            // 5. Status Banner + Interactive Category Legend Chips
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusColor.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = when (model.overallStatus) {
                                BudgetCategoryStatus.OVER_BUDGET -> Icons.Default.WarningAmber
                                BudgetCategoryStatus.WARNING -> Icons.Default.WarningAmber
                                BudgetCategoryStatus.HEALTHY -> Icons.Default.CheckCircle
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusLabelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor
                        )
                    }

                    if (onOpenBudgetTracker != null) {
                        Text(
                            text = "مدیریت سقف بودجه ←",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenBudgetTracker() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("circular_chart_open_budget_btn")
                        )
                    }
                }
            }

            // Interactive Category Slices Legend (tap a chip to highlight its arc on the circular chart)
            if (model.slices.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    model.slices.forEach { slice ->
                        val isSelected = slice.id == selectedSliceId
                        val sliceColor = Color(slice.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                sliceColor.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.3.dp else 0.8.dp,
                                color = if (isSelected) sliceColor else sliceColor.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedSliceId = if (isSelected) null else slice.id
                                }
                                .testTag("circular_chart_slice_chip_${slice.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(sliceColor)
                                )
                                Text(
                                    text = slice.nameFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(slice.utilizationPercent.toString())}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = sliceColor
                                )
                            }
                        }
                    }
                }
            } else if (onCreateStarterTemplates != null) {
                OutlinedButton(
                    onClick = onCreateStarterTemplates,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("circular_chart_create_starter_templates_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ایجاد دسته‌های پیشنهادی برای نمایش تفکیک نمودار دایره‌ای",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CircularChartKpiTile(
    labelFa: String,
    valueText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = labelFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
