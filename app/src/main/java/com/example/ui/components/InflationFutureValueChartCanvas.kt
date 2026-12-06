package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.InflationFutureValueEngine
import com.example.domain.InflationFutureValueResult
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.max

enum class InflationChartDisplayMode(val labelFa: String) {
    FUTURE_NOMINAL("ارزش اسمی آینده"),
    PURCHASING_POWER("قدرت خرید واقعی")
}

/**
 * Interactive smooth area curve visualizing compound inflation growth (FV) or
 * real purchasing power erosion over the user-selected horizon in Shamsi years.
 */
@Composable
fun InflationFutureValueChartCanvas(
    result: InflationFutureValueResult,
    displayMode: InflationChartDisplayMode,
    selectedYearOffset: Int,
    onSelectYearOffset: (Int) -> Unit,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current
    val schedule = result.yearlySchedule
    if (!result.isValid || schedule.size < 2) return

    val safeSelectedOffset = selectedYearOffset.coerceIn(0, schedule.lastIndex)
    val selectedPoint = schedule[safeSelectedOffset]

    val revealProgress = remember { Animatable(0f) }
    LaunchedEffect(result.presentAmountToman, result.years, result.annualInflationRatePercent, displayMode) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(1f, animationSpec = animController.floatSpringSpec)
    }

    val primaryLineColor = when (displayMode) {
        InflationChartDisplayMode.FUTURE_NOMINAL -> ext.warning
        InflationChartDisplayMode.PURCHASING_POWER -> ext.danger
    }
    val baselineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val maxValue = remember(schedule, displayMode) {
        when (displayMode) {
            InflationChartDisplayMode.FUTURE_NOMINAL ->
                max(result.futureEquivalentToman, result.presentAmountToman).coerceAtLeast(1L)
            InflationChartDisplayMode.PURCHASING_POWER ->
                result.presentAmountToman.coerceAtLeast(1L)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Selected-year live readout pill
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = primaryLineColor.copy(alpha = if (ext.isDark) 0.16f else 0.09f),
            border = BorderStroke(1.dp, primaryLineColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedPoint.yearOffset == 0) {
                            "امروز (سال ${PersianCurrencyEngine.toPersianDigits(selectedPoint.jalaliYear.toString())})"
                        } else {
                            "سال ${PersianCurrencyEngine.toPersianDigits(selectedPoint.jalaliYear.toString())} (پس از ${PersianCurrencyEngine.toPersianDigits(selectedPoint.yearOffset.toString())} سال)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (displayMode == InflationChartDisplayMode.FUTURE_NOMINAL) {
                            "مبلغ معادل مورد نیاز: ${
                                if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(selectedPoint.futureEquivalentToman, currencyUnit)
                            }"
                        } else {
                            "قدرت خرید واقعی پول نقد: ${
                                if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(selectedPoint.purchasingPowerToman, currencyUnit)
                            }"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryLineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = surfaceColor.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = if (displayMode == InflationChartDisplayMode.FUTURE_NOMINAL) {
                            InflationFutureValueEngine.formatMultiplierFa(selectedPoint.cumulativeMultiplier)
                        } else {
                            InflationFutureValueEngine.formatPercentFa(selectedPoint.retainedPurchasingPowerPercent)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryLineColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Responsive Canvas Curve
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.28f else 0.35f))
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .testTag("inflation_trajectory_canvas")
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val padTop = 14.dp.toPx()
                val padBottom = 14.dp.toPx()
                val padHorizontal = 10.dp.toPx()
                val plotW = (w - padHorizontal * 2f).coerceAtLeast(1f)
                val plotH = (h - padTop - padBottom).coerceAtLeast(1f)
                val progress = revealProgress.value.coerceIn(0f, 1f)

                // Horizontal reference grid lines (0%, 33%, 66%, 100%)
                val gridLevels = listOf(0f, 0.33f, 0.66f, 1f)
                gridLevels.forEach { frac ->
                    val y = padTop + plotH * (1f - frac)
                    drawLine(
                        color = gridColor,
                        start = Offset(padHorizontal, y),
                        end = Offset(w - padHorizontal, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Dashed baseline for present value (PV)
                val pvFraction = (result.presentAmountToman.toDouble() / maxValue.toDouble()).toFloat().coerceIn(0f, 1f)
                val pvY = padTop + plotH * (1f - pvFraction)
                drawLine(
                    color = baselineColor.copy(alpha = 0.7f),
                    start = Offset(padHorizontal, pvY),
                    end = Offset(w - padHorizontal, pvY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                // Compute coordinates for all yearly points
                val totalSteps = (schedule.size - 1).coerceAtLeast(1)
                val coords = schedule.mapIndexed { idx, pt ->
                    val x = padHorizontal + (idx.toFloat() / totalSteps.toFloat()) * plotW
                    val rawVal = when (displayMode) {
                        InflationChartDisplayMode.FUTURE_NOMINAL -> pt.futureEquivalentToman.toDouble()
                        InflationChartDisplayMode.PURCHASING_POWER -> pt.purchasingPowerToman.toDouble()
                    }
                    val targetFrac = (rawVal / maxValue.toDouble()).toFloat().coerceIn(0f, 1f)
                    val animatedFrac = pvFraction + (targetFrac - pvFraction) * progress
                    val y = padTop + plotH * (1f - animatedFrac)
                    Offset(x, y)
                }

                // Smooth quadratic bezier curve path
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, padTop + plotH)
                    lineTo(coords.first().x, padTop + plotH)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryLineColor.copy(alpha = 0.34f),
                            primaryLineColor.copy(alpha = 0.03f)
                        ),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )

                drawPath(
                    path = linePath,
                    color = primaryLineColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Draw milestone dots on sparse points & highlighted halo on selected point
                val stepStride = when {
                    schedule.size <= 11 -> 1
                    schedule.size <= 25 -> 2
                    else -> 5
                }
                coords.forEachIndexed { idx, pt ->
                    if (idx == safeSelectedOffset) {
                        // Vertical guide line
                        drawLine(
                            color = primaryLineColor.copy(alpha = 0.40f),
                            start = Offset(pt.x, padTop),
                            end = Offset(pt.x, padTop + plotH),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                        // Outer halo
                        drawCircle(
                            color = primaryLineColor.copy(alpha = 0.24f),
                            radius = 10.dp.toPx(),
                            center = pt
                        )
                        // Crisp ring + fill
                        drawCircle(
                            color = surfaceColor,
                            radius = 6.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = primaryLineColor,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    } else if (idx == 0 || idx == coords.lastIndex || idx % stepStride == 0) {
                        drawCircle(
                            color = primaryLineColor.copy(alpha = 0.85f),
                            radius = 2.8.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }
        }

        // Axis year labels + Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "سال ${PersianCurrencyEngine.toPersianDigits(result.startJalaliYear.toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(baselineColor)
                    )
                    Text(
                        text = "مبلغ پایه امروز",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(primaryLineColor)
                    )
                    Text(
                        text = displayMode.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "سال ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = primaryLineColor
            )
        }

        // Interactive milestone year selector chips
        val selectableOffsets = remember(result.years) {
            val raw = mutableListOf(0)
            val step = when {
                result.years <= 10 -> 1
                result.years <= 20 -> 2
                else -> 5
            }
            var y = step
            while (y < result.years) {
                raw.add(y)
                y += step
            }
            if (raw.last() != result.years) raw.add(result.years)
            raw
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            selectableOffsets.forEach { offset ->
                val isSelected = offset == safeSelectedOffset
                val jalaliYr = result.startJalaliYear + offset
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectYearOffset(offset) },
                    label = {
                        Text(
                            text = if (offset == 0) "امروز" else "سال ${PersianCurrencyEngine.toPersianDigits(jalaliYr.toString())}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryLineColor.copy(alpha = 0.16f),
                        selectedLabelColor = primaryLineColor
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
    }
}
