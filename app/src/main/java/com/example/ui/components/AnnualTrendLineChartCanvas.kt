package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.AnnualMonthFinancialPoint
import com.example.domain.AnnualTrendChartViewMode
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

/**
 * Interactive bespoke Compose Canvas rendering a 12-month Jalali yearly trend line chart
 * with smooth cubic Bezier curves, translucent area gradients, savings target reference line,
 * dashed future-projection styling, and touch/drag month crosshair inspection.
 */
@Composable
fun AnnualYearlyTrendLineChart(
    points: List<AnnualMonthFinancialPoint>,
    viewMode: AnnualTrendChartViewMode,
    maxScaleToman: Long,
    savingsTargetToman: Long,
    selectedMonthIndex: Int,
    onSelectMonthIndex: (Int) -> Unit,
    animationProgress: Float,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val savingsColor = ext.positive
    val spendingColor = ext.danger
    val wealthGrowthColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val surfaceBg = MaterialTheme.colorScheme.surface
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val safeMax = maxScaleToman.coerceAtLeast(1_000_000L)
    val safeSelectedIdx = selectedMonthIndex.coerceIn(0, (points.size - 1).coerceAtLeast(0))

    val primarySeriesValues: List<Long> = when (viewMode) {
        AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS -> points.map { it.savingsToman }
        AnnualTrendChartViewMode.CUMULATIVE_GROWTH -> points.map { it.cumulativeWealthGrowthToman }
    }
    val secondarySeriesValues: List<Long> = when (viewMode) {
        AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS -> points.map { it.totalSpendingToman }
        AnnualTrendChartViewMode.CUMULATIVE_GROWTH -> points.map { it.cumulativeSavingsToman }
    }
    val primaryLineColor = when (viewMode) {
        AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS -> savingsColor
        AnnualTrendChartViewMode.CUMULATIVE_GROWTH -> wealthGrowthColor
    }
    val secondaryLineColor = when (viewMode) {
        AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS -> spendingColor
        AnnualTrendChartViewMode.CUMULATIVE_GROWTH -> savingsColor
    }

    val yTickValues = listOf(safeMax, safeMax / 2L, 0L)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Chart Legend Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (viewMode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS) {
                AnnualChartLegendDot(label = "پس‌انداز ماهانه", color = savingsColor)
                AnnualChartLegendDot(label = "مخارج ماهانه", color = spendingColor)
                if (savingsTargetToman > 0L) {
                    AnnualChartLegendDot(label = "هدف پس‌انداز", color = wealthGrowthColor, isDashed = true)
                }
            } else {
                AnnualChartLegendDot(label = "رشد تجمعی دارایی (پس‌انداز + تسویه بدهی)", color = wealthGrowthColor)
                AnnualChartLegendDot(label = "پس‌انداز تجمعی", color = savingsColor)
            }
        }

        // LTR Coordinate System for Chronological Farvardin -> Esfand Timeline
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(204.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Y-Axis Compact Labels
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .height(188.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    yTickValues.forEach { tickToman ->
                        val tickLabel = if (privacyMasked) {
                            "•••"
                        } else if (tickToman == 0L) {
                            "۰"
                        } else {
                            PersianCurrencyEngine.formatCompactAmount(
                                amountToman = tickToman,
                                unit = currencyUnit,
                                includeUnit = false,
                                privacyMasked = false
                            )
                        }
                        Text(
                            text = tickLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = axisLabelColor,
                            maxLines = 1,
                            textAlign = TextAlign.End
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Interactive Multi-Series Trend Line Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(196.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("annual_trend_line_canvas")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points.size) {
                                detectTapGestures { offset ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val padX = 12.dp.toPx()
                                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                        val norm = ((offset.x - padX) / usableW).coerceIn(0f, 1f)
                                        val idx = (norm * (points.size - 1)).roundToInt()
                                            .coerceIn(0, points.size - 1)
                                        onSelectMonthIndex(idx)
                                    }
                                }
                            }
                            .pointerInput(points.size) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val padX = 12.dp.toPx()
                                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                        val norm = ((change.position.x - padX) / usableW).coerceIn(0f, 1f)
                                        val idx = (norm * (points.size - 1)).roundToInt()
                                            .coerceIn(0, points.size - 1)
                                        onSelectMonthIndex(idx)
                                    }
                                }
                            }
                    ) {
                        val padLeft = 12.dp.toPx()
                        val padRight = 12.dp.toPx()
                        val padTop = 14.dp.toPx()
                        val padBottom = 14.dp.toPx()
                        val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val baselineY = padTop + chartH

                        // 1. Subtle horizontal gridlines
                        val gridStroke = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        for (g in 0..2) {
                            val y = padTop + (chartH * g / 2f)
                            drawLine(
                                color = gridColor,
                                start = Offset(padLeft, y),
                                end = Offset(size.width - padRight, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = if (g == 2) null else gridStroke
                            )
                        }

                        if (points.isEmpty()) return@Canvas

                        val stepX = if (points.size > 1) chartW / (points.size - 1).toFloat() else 0f
                        val clampedProgress = animationProgress.coerceIn(0.05f, 1f)

                        fun mapOffsets(values: List<Long>): List<Offset> {
                            return values.mapIndexed { idx, v ->
                                val x = padLeft + idx * stepX
                                val ratio = (v.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f) * clampedProgress
                                val y = baselineY - (ratio * chartH)
                                Offset(x, y)
                            }
                        }

                        val primaryOffsets = mapOffsets(primarySeriesValues)
                        val secondaryOffsets = mapOffsets(secondarySeriesValues)

                        // 2. Savings Target dashed reference line (in Monthly mode)
                        if (viewMode == AnnualTrendChartViewMode.MONTHLY_SPENDING_VS_SAVINGS && savingsTargetToman > 0L) {
                            val targetRatio = (savingsTargetToman.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
                            val targetY = baselineY - (targetRatio * chartH)
                            drawLine(
                                color = wealthGrowthColor.copy(alpha = 0.72f),
                                start = Offset(padLeft, targetY),
                                end = Offset(size.width - padRight, targetY),
                                strokeWidth = 1.3.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        // 3. Draw Secondary Series Area + Smooth Spline (Spending or Cumulative Savings)
                        val secondarySpline = buildSmoothSplinePath(secondaryOffsets)
                        val secondaryArea = Path().apply {
                            addPath(secondarySpline)
                            lineTo(secondaryOffsets.last().x, baselineY)
                            lineTo(secondaryOffsets.first().x, baselineY)
                            close()
                        }
                        drawPath(
                            path = secondaryArea,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    secondaryLineColor.copy(alpha = 0.22f),
                                    secondaryLineColor.copy(alpha = 0.02f)
                                ),
                                startY = padTop,
                                endY = baselineY
                            )
                        )
                        drawPath(
                            path = secondarySpline,
                            color = secondaryLineColor.copy(alpha = 0.88f),
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // 4. Draw Primary Series Area + Luminous Smooth Spline (Savings or Cumulative Wealth Growth)
                        val primarySpline = buildSmoothSplinePath(primaryOffsets)
                        val primaryArea = Path().apply {
                            addPath(primarySpline)
                            lineTo(primaryOffsets.last().x, baselineY)
                            lineTo(primaryOffsets.first().x, baselineY)
                            close()
                        }
                        drawPath(
                            path = primaryArea,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primaryLineColor.copy(alpha = 0.30f),
                                    primaryLineColor.copy(alpha = 0.02f)
                                ),
                                startY = padTop,
                                endY = baselineY
                            )
                        )

                        // Draw actual vs projected distinction on primary curve
                        val firstProjectedIdx = points.indexOfFirst { it.isFutureProjected }
                        if (firstProjectedIdx in 1 until primaryOffsets.size) {
                            val actualPath = buildSmoothSplinePath(primaryOffsets.subList(0, firstProjectedIdx + 1))
                            val projectedPath = buildSmoothSplinePath(primaryOffsets.subList(firstProjectedIdx - 1, primaryOffsets.size))
                            drawPath(
                                path = actualPath,
                                color = primaryLineColor,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            drawPath(
                                path = projectedPath,
                                color = primaryLineColor.copy(alpha = 0.72f),
                                style = Stroke(
                                    width = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                )
                            )
                        } else {
                            drawPath(
                                path = primarySpline,
                                color = primaryLineColor,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // 5. Selected Month Crosshair & Highlight Nodes
                        val focusX = primaryOffsets[safeSelectedIdx].x
                        drawLine(
                            color = primaryLineColor.copy(alpha = 0.45f),
                            start = Offset(focusX, padTop),
                            end = Offset(focusX, baselineY),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                        )

                        // Data dots along both series
                        primaryOffsets.forEachIndexed { idx, ptOffset ->
                            val isSelected = idx == safeSelectedIdx
                            val isProjected = points[idx].isFutureProjected
                            val dotRadius = if (isSelected) 6.dp.toPx() else 3.dp.toPx()
                            if (isSelected) {
                                drawCircle(
                                    color = primaryLineColor.copy(alpha = 0.24f),
                                    radius = 12.dp.toPx(),
                                    center = ptOffset
                                )
                            }
                            drawCircle(
                                color = if (isProjected) surfaceBg else primaryLineColor,
                                radius = dotRadius,
                                center = ptOffset
                            )
                            if (isProjected || isSelected) {
                                drawCircle(
                                    color = primaryLineColor,
                                    radius = dotRadius,
                                    center = ptOffset,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }

                        val focusSecondary = secondaryOffsets[safeSelectedIdx]
                        drawCircle(
                            color = secondaryLineColor.copy(alpha = 0.24f),
                            radius = 9.5.dp.toPx(),
                            center = focusSecondary
                        )
                        drawCircle(
                            color = secondaryLineColor,
                            radius = 4.8.dp.toPx(),
                            center = focusSecondary
                        )
                        drawCircle(
                            color = surfaceBg,
                            radius = 2.dp.toPx(),
                            center = focusSecondary
                        )
                    }
                }
            }

            // Interactive 12-Month X-Axis Labels (Farvardin -> Esfand)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == safeSelectedIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isSelected) primaryLineColor.copy(alpha = 0.16f) else Color.Transparent
                            )
                            .clickable { onSelectMonthIndex(idx) }
                            .padding(vertical = 3.dp)
                            .testTag("annual_chart_xaxis_m${pt.month}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pt.shortMonthFa,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isSelected) 9.5.sp else 8.5.sp
                            ),
                            fontWeight = if (isSelected || pt.isCurrentMonth) FontWeight.ExtraBold else FontWeight.Medium,
                            color = when {
                                isSelected -> primaryLineColor
                                pt.isCurrentMonth -> MaterialTheme.colorScheme.primary
                                else -> axisLabelColor
                            },
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnualChartLegendDot(
    label: String,
    color: Color,
    isDashed: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isDashed) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun buildSmoothSplinePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val midX = (p0.x + p1.x) / 2f
        path.cubicTo(
            x1 = midX, y1 = p0.y,
            x2 = midX, y2 = p1.y,
            x3 = p1.x, y3 = p1.y
        )
    }
    return path
}
