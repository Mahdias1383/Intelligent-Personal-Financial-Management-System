package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.DebtPayoffMilestoneBar
import com.example.domain.VisualDebtPayoffSimulationResult
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale

/**
 * Interactive touch-scrubbable dual-curve Debt Payoff Timeline Canvas comparing
 * Baseline vs. Accelerated total debt trajectories with shaded savings ribbon
 * and exact debt-payoff milestone markers.
 */
@Composable
fun VisualDebtPayoffTimelineChart(
    result: VisualDebtPayoffSimulationResult,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val points = result.monthlyTimeline
    if (points.size < 2) return

    val ext = LocalTarazinoColors.current
    val accelColor = ext.positive
    val baseColor = MaterialTheme.colorScheme.secondary
    val milestoneColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)

    var selectedIdx by remember(points.size, result.acceleratedTotalMonths) {
        mutableIntStateOf(result.acceleratedTotalMonths.coerceIn(0, points.lastIndex))
    }
    LaunchedEffect(points.size) {
        selectedIdx = selectedIdx.coerceIn(0, points.lastIndex)
    }

    val selectedPoint = points.getOrElse(selectedIdx) { points.last() }
    val deltaReduction = (selectedPoint.baselineTotalRemainingToman - selectedPoint.acceleratedTotalRemainingToman)
        .coerceAtLeast(0L)

    val maxBalance = remember(points) {
        points.maxOfOrNull { maxOf(it.baselineTotalRemainingToman, it.acceleratedTotalRemainingToman) }
            ?.coerceAtLeast(1L) ?: 1L
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.48f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("visual_payoff_timeline_chart_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Legend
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
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = null,
                        tint = accelColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "منحنی تعاملی تسویه بدهی‌ها",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendChip(color = baseColor, label = "مسیر عادی")
                    ChartLegendChip(color = accelColor, label = "شتاب‌یافته")
                }
            }

            // Live Scrub Tooltip Readout
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                border = BorderStroke(0.8.dp, accelColor.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visual_payoff_scrub_tooltip")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val monthNumFa = PersianCurrencyEngine.toPersianDigits(selectedPoint.monthIndex.toString())
                        Text(
                            text = "ماه $monthNumFa • ${selectedPoint.monthLabelFa}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val activeFa = PersianCurrencyEngine.toPersianDigits(selectedPoint.activeDebtsRemainingCount.toString())
                        Text(
                            text = if (selectedPoint.activeDebtsRemainingCount == 0) {
                                "آزادی کامل از بدهی"
                            } else {
                                "$activeFa بدهی باقی‌مانده"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedPoint.activeDebtsRemainingCount == 0) accelColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScrubMetricBox(
                            label = "مانده عادی",
                            value = PersianCurrencyEngine.formatCompactAmount(
                                selectedPoint.baselineTotalRemainingToman,
                                currencyUnit,
                                privacyMasked
                            ),
                            color = baseColor,
                            modifier = Modifier.weight(1f)
                        )
                        ScrubMetricBox(
                            label = "مانده شتاب‌یافته",
                            value = PersianCurrencyEngine.formatCompactAmount(
                                selectedPoint.acceleratedTotalRemainingToman,
                                currencyUnit,
                                privacyMasked
                            ),
                            color = accelColor,
                            modifier = Modifier.weight(1f)
                        )
                        ScrubMetricBox(
                            label = "بدهی کمتر تا اینجا",
                            value = PersianCurrencyEngine.formatCompactAmount(
                                deltaReduction,
                                currencyUnit,
                                privacyMasked
                            ),
                            color = milestoneColor,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (selectedPoint.debtsPaidOffThisMonth.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accelColor.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "نقطه عطف تسویه",
                                    tint = accelColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "تسویه کامل در این ماه: ${selectedPoint.debtsPaidOffThisMonth.joinToString("، ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Dual-Curve Trajectory Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIdx = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                            }
                        }
                    }
                    .pointerInput(points.size) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width > 0) {
                                val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIdx = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                            }
                        }
                    }
                    .testTag("visual_payoff_timeline_canvas")
            ) {
                val padX = 12.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 14.dp.toPx()
                val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val maxIndex = (points.size - 1).coerceAtLeast(1)

                fun xAt(i: Int): Float = padX + (i.toFloat() / maxIndex.toFloat()) * plotW
                fun yAt(bal: Long): Float =
                    padTop + plotH - ((bal.toDouble() / maxBalance.toDouble()).toFloat().coerceIn(0f, 1f) * plotH)

                // Horizontal dashed reference lines
                listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                    val y = padTop + plotH * f
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, y),
                        end = Offset(padX + plotW, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Build Baseline path, Accelerated path, and Shaded Savings Ribbon between curves
                val basePath = Path()
                val accelPath = Path()
                val accelFill = Path()
                val savingsRibbon = Path()

                points.forEachIndexed { idx, pt ->
                    val x = xAt(idx)
                    val yb = yAt(pt.baselineTotalRemainingToman)
                    val ya = yAt(pt.acceleratedTotalRemainingToman)
                    if (idx == 0) {
                        basePath.moveTo(x, yb)
                        accelPath.moveTo(x, ya)
                        accelFill.moveTo(x, padTop + plotH)
                        accelFill.lineTo(x, ya)
                        savingsRibbon.moveTo(x, yb)
                    } else {
                        basePath.lineTo(x, yb)
                        accelPath.lineTo(x, ya)
                        accelFill.lineTo(x, ya)
                        savingsRibbon.lineTo(x, yb)
                    }
                }
                accelFill.lineTo(xAt(maxIndex), padTop + plotH)
                accelFill.close()

                for (idx in points.lastIndex downTo 0) {
                    savingsRibbon.lineTo(xAt(idx), yAt(points[idx].acceleratedTotalRemainingToman))
                }
                savingsRibbon.close()

                // Savings delta ribbon between Baseline & Accelerated curves
                drawPath(
                    path = savingsRibbon,
                    color = accelColor.copy(alpha = 0.14f)
                )

                // Gradient fill under Accelerated curve
                drawPath(
                    path = accelFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(accelColor.copy(alpha = 0.25f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )

                // Baseline dashed curve
                drawPath(
                    path = basePath,
                    color = baseColor,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                )

                // Accelerated solid curve
                drawPath(
                    path = accelPath,
                    color = accelColor,
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Milestone dots where individual debts reach zero
                points.forEachIndexed { idx, pt ->
                    if (pt.debtsPaidOffThisMonth.isNotEmpty()) {
                        val mx = xAt(idx)
                        val my = yAt(pt.acceleratedTotalRemainingToman)
                        drawLine(
                            color = milestoneColor.copy(alpha = 0.4f),
                            start = Offset(mx, padTop),
                            end = Offset(mx, padTop + plotH),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 5.dp.toPx(),
                            center = Offset(mx, my)
                        )
                        drawCircle(
                            color = milestoneColor,
                            radius = 3.2.dp.toPx(),
                            center = Offset(mx, my)
                        )
                    }
                }

                // Active scrub vertical guide + dual active dots
                val sx = xAt(selectedIdx)
                val sbY = yAt(selectedPoint.baselineTotalRemainingToman)
                val saY = yAt(selectedPoint.acceleratedTotalRemainingToman)
                drawLine(
                    color = accelColor.copy(alpha = 0.65f),
                    start = Offset(sx, padTop),
                    end = Offset(sx, padTop + plotH),
                    strokeWidth = 1.4.dp.toPx()
                )
                drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(sx, sbY))
                drawCircle(color = baseColor, radius = 3.5.dp.toPx(), center = Offset(sx, sbY))
                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(sx, saY))
                drawCircle(color = accelColor, radius = 4.2.dp.toPx(), center = Offset(sx, saY))
            }

            // Bottom X-axis labels (Start -> Accelerated Freedom -> Baseline Freedom)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = points.first().monthLabelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (result.monthsSaved > 0) {
                    Text(
                        text = "آزادی شتاب‌یافته: ${result.acceleratedDebtFreeLabelFa}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accelColor
                    )
                }
                Text(
                    text = result.baselineDebtFreeLabelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = baseColor
                )
            }
        }
    }
}

/**
 * Visual per-debt Gantt timeline showing each debt's Baseline vs. Accelerated payoff bar,
 * exact months shaved off, payoff order rank, and Shamsi freedom date shift.
 */
@Composable
fun DebtPayoffGanttTimelineSection(
    milestones: List<DebtPayoffMilestoneBar>,
    baselineMaxMonths: Int,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    if (milestones.isEmpty()) return

    val ext = LocalTarazinoColors.current
    val safeScaleMonths = baselineMaxMonths.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("visual_payoff_gantt_timeline_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "تایم‌لاین تسویه تک‌تک بدهی‌ها (مقایسه عادی و شتاب‌یافته)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        milestones.forEach { bar ->
            val baseRatio = (bar.baselinePayoffMonth.toFloat() / safeScaleMonths.toFloat()).coerceIn(0.06f, 1f)
            val accelRatio = (bar.acceleratedPayoffMonth.toFloat() / safeScaleMonths.toFloat()).coerceIn(0.04f, baseRatio)
            val rankFa = PersianCurrencyEngine.toPersianDigits(bar.payoffOrderRank.toString())
            val rateFa = PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.1f", bar.annualInterestRatePercent))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                border = BorderStroke(0.75.dp, ext.cardBorderTop.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payoff_gantt_row_${bar.debtId}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            Surface(
                                shape = CircleShape,
                                color = ext.positive.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "#$rankFa",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.positive,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bar.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "مانده ${PersianCurrencyEngine.formatCompactAmount(bar.startingBalanceToman, currencyUnit, privacyMasked)} • سود $rateFa٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (bar.monthsSavedForDebt > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ext.positive.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "-${PersianCurrencyEngine.toPersianDigits(bar.monthsSavedForDebt.toString())} ماه",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.positive,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Dual-Track Visual Gantt Bar (Outer = Baseline duration, Inner = Accelerated duration)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    ) {
                        // Baseline Span (shows saved time tail in soft secondary)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(baseRatio)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.36f))
                        )
                        // Accelerated Active Payoff Span
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(accelRatio)
                                .clip(CircleShape)
                                .background(ext.positive)
                        )
                    }

                    // Date Shift Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = bar.baselinePayoffDateFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = bar.acceleratedPayoffDateFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.positive
                            )
                        }
                        if (bar.interestSavedForDebtToman > 0L) {
                            Text(
                                text = "صرفه‌جویی: ${PersianCurrencyEngine.formatCompactAmount(bar.interestSavedForDebtToman, currencyUnit, privacyMasked)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ScrubMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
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
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
