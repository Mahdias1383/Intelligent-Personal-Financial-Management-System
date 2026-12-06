package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.SingleDebtExtraPaymentReport
import com.example.ui.theme.LocalTarazinoColors

/**
 * Dual-curve amortization comparison Canvas plotting remaining debt principal over time:
 * - Baseline (Minimum Payment Only) in dashed muted warning/amber stroke
 * - Accelerated (Minimum + Extra Fixed Monthly Payment) in solid vibrant emerald stroke with shaded fill
 *
 * Uses DrawScope dimensions dynamically without hardcoded pixel assumptions.
 */
@Composable
fun SingleDebtExtraPaymentChartCanvas(
    report: SingleDebtExtraPaymentReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val baselineColor = ext.warning
    val acceleratedColor = ext.positive
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val startBalance = report.input.principalBalanceToman.coerceAtLeast(1L)
    val baselineSchedule = report.baseline.schedule
    val acceleratedSchedule = report.accelerated.schedule

    if (baselineSchedule.isEmpty() && acceleratedSchedule.isEmpty()) return

    val maxMonths = maxOf(
        baselineSchedule.size,
        acceleratedSchedule.size,
        1
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header & Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "نمودار کاهش مانده بدهی در طول زمان",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "اصل بدهی: ${PersianCurrencyEngine.formatCompactAmount(startBalance, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendPill(
                    dotColor = acceleratedColor,
                    label = "با پرداخت مازاد (${report.accelerated.payoffMonthLabelFa})"
                )
                LegendPill(
                    dotColor = baselineColor,
                    label = if (report.baseline.isNegativeAmortization) {
                        "حداقل قسط (بدون تسویه)"
                    } else {
                        "حداقل قسط (${report.baseline.payoffMonthLabelFa})"
                    }
                )
            }

            // Dual-curve Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                ) {
                    val padLeft = 10.dp.toPx()
                    val padRight = 10.dp.toPx()
                    val padTop = 12.dp.toPx()
                    val padBottom = 14.dp.toPx()
                    val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                    val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    // Horizontal subtle grid lines (0%, 25%, 50%, 75%, 100%)
                    for (step in 0..4) {
                        val y = padTop + plotH * (step / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(padLeft, y),
                            end = Offset(padLeft + plotW, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    fun xForMonth(month: Int): Float {
                        return padLeft + (month.toFloat() / maxMonths.toFloat()).coerceIn(0f, 1f) * plotW
                    }

                    fun yForBalance(bal: Long): Float {
                        val frac = (bal.toDouble() / startBalance.toDouble()).toFloat().coerceIn(0f, 1f)
                        return padTop + plotH * (1f - frac)
                    }

                    // 1. Baseline curve (dashed stroke)
                    if (baselineSchedule.isNotEmpty()) {
                        val basePath = Path().apply {
                            moveTo(xForMonth(0), yForBalance(startBalance))
                            val stepStride = (baselineSchedule.size / 60).coerceAtLeast(1)
                            for (i in baselineSchedule.indices step stepStride) {
                                val row = baselineSchedule[i]
                                lineTo(xForMonth(row.monthIndex), yForBalance(row.endingBalanceToman))
                            }
                            val last = baselineSchedule.last()
                            lineTo(xForMonth(last.monthIndex), yForBalance(last.endingBalanceToman))
                        }
                        drawPath(
                            path = basePath,
                            color = baselineColor.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )
                    }

                    // 2. Accelerated curve (solid gradient area + bold emerald line)
                    if (acceleratedSchedule.isNotEmpty()) {
                        val accelPath = Path()
                        val accelFillPath = Path()
                        val startX = xForMonth(0)
                        val startY = yForBalance(startBalance)
                        val bottomY = padTop + plotH

                        accelPath.moveTo(startX, startY)
                        accelFillPath.moveTo(startX, bottomY)
                        accelFillPath.lineTo(startX, startY)

                        val stepStride = (acceleratedSchedule.size / 60).coerceAtLeast(1)
                        for (i in acceleratedSchedule.indices step stepStride) {
                            val row = acceleratedSchedule[i]
                            val rx = xForMonth(row.monthIndex)
                            val ry = yForBalance(row.endingBalanceToman)
                            accelPath.lineTo(rx, ry)
                            accelFillPath.lineTo(rx, ry)
                        }
                        val lastAccel = acceleratedSchedule.last()
                        val endX = xForMonth(lastAccel.monthIndex)
                        val endY = yForBalance(lastAccel.endingBalanceToman)
                        accelPath.lineTo(endX, endY)
                        accelFillPath.lineTo(endX, endY)
                        accelFillPath.lineTo(endX, bottomY)
                        accelFillPath.close()

                        drawPath(
                            path = accelFillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    acceleratedColor.copy(alpha = 0.28f),
                                    acceleratedColor.copy(alpha = 0.02f)
                                ),
                                startY = padTop,
                                endY = bottomY
                            )
                        )

                        drawPath(
                            path = accelPath,
                            color = acceleratedColor,
                            style = Stroke(
                                width = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Accelerated Payoff Milestone Pin
                        if (!report.accelerated.reachedSimulationCap) {
                            drawLine(
                                color = acceleratedColor.copy(alpha = 0.55f),
                                start = Offset(endX, padTop),
                                end = Offset(endX, bottomY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                            drawCircle(
                                color = acceleratedColor,
                                radius = 5.dp.toPx(),
                                center = Offset(endX, endY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.2.dp.toPx(),
                                center = Offset(endX, endY)
                            )
                        }
                    }
                }
            }

            // X-axis footer labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ماه ۰ (امروز)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (report.monthsSaved > 0 && !report.accelerated.isNegativeAmortization) {
                    Text(
                        text = "تسویه زودتر: ماه ${PersianCurrencyEngine.toPersianDigits(report.accelerated.monthsToPayoff.toString())}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = acceleratedColor
                    )
                }
                Text(
                    text = "ماه ${PersianCurrencyEngine.toPersianDigits(maxMonths.toString())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendPill(
    dotColor: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
