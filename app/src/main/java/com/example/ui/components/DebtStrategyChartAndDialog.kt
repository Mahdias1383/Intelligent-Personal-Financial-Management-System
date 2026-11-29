package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.CalculatorDebtItem
import com.example.domain.DebtPayoffStrategy
import com.example.domain.DebtStrategyCalculatorEngine
import com.example.domain.DebtStrategyComparisonReport
import com.example.domain.StrategyMonthlyBalancePoint
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive Payoff Trajectory & Total Interest Savings Chart comparing:
 * - Minimum-Only baseline (dashed neutral curve)
 * - Debt Avalanche (primary emerald curve)
 * - Debt Snowball (info cyan curve)
 *
 * Includes touch/drag scrubbing across months and a horizontal total-interest comparison bar section.
 */
@Composable
fun DebtPayoffComparisonChartCard(
    report: DebtStrategyComparisonReport,
    activeStrategy: DebtPayoffStrategy,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val maxMonths = maxOf(
        report.minimumOnlyCurve.lastOrNull()?.monthIndex ?: 1,
        report.avalanche.monthlyCurve.lastOrNull()?.monthIndex ?: 1,
        report.snowball.monthlyCurve.lastOrNull()?.monthIndex ?: 1,
        1
    )
    var scrubMonth by remember(report.debtsCount, report.totalStartingBalanceToman, report.extraMonthlyPaymentToman) {
        mutableIntStateOf((maxMonths / 2).coerceIn(0, maxMonths))
    }

    var chartRevealed by remember(report.debtsCount, activeStrategy) { mutableStateOf(false) }
    LaunchedEffect(report.debtsCount, activeStrategy) { chartRevealed = true }
    val sweepFraction = rememberSpringFloatAnimatable(
        targetValue = if (chartRevealed) 1f else 0f,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val avalancheColor = ext.positive
    val snowballColor = ext.info
    val baselineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val safeScrub = scrubMonth.coerceIn(0, maxMonths)
    val avalancheAtScrub = samplePointAtMonth(report.avalanche.monthlyCurve, safeScrub)
    val snowballAtScrub = samplePointAtMonth(report.snowball.monthlyCurve, safeScrub)
    val baselineAtScrub = samplePointAtMonth(report.minimumOnlyCurve, safeScrub)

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
            TarazinoSectionHeader(
                title = "نمودار کاهش بدهی و صرفه‌جویی سود",
                subtitle = "روی نمودار لمس یا حرکت کنید تا مانده هر ماه را مقایسه نمایید",
                icon = Icons.Default.ShowChart,
                accentColor = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) avalancheColor else snowballColor
            )

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendDot(label = "بهمن", color = avalancheColor)
                ChartLegendDot(label = "گلوله برفی", color = snowballColor)
                ChartLegendDot(label = "فقط حداقل قسط", color = baselineColor)
            }

            // Interactive Scrub Readout Pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                border = BorderStroke(0.85.dp, ext.cardBorderTop.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ماه ${PersianCurrencyEngine.toPersianDigits(safeScrub.toString())} • ${baselineAtScrub.monthLabelFa}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "تفاوت مانده با حالت عادی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ScrubMetricCell(
                            label = "بهمن",
                            value = formatCompactPersianToman(avalancheAtScrub.remainingBalanceToman, privacyMasked),
                            accentColor = avalancheColor
                        )
                        ScrubMetricCell(
                            label = "گلوله برفی",
                            value = formatCompactPersianToman(snowballAtScrub.remainingBalanceToman, privacyMasked),
                            accentColor = snowballColor
                        )
                        ScrubMetricCell(
                            label = "حداقل قسط",
                            value = formatCompactPersianToman(baselineAtScrub.remainingBalanceToman, privacyMasked),
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Multi-Series Balance Payoff Canvas
            val maxBalance = report.totalStartingBalanceToman.coerceAtLeast(1L).toFloat()
            val activeAccent = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) avalancheColor else snowballColor

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .pointerInput(maxMonths) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                scrubMonth = (fraction * maxMonths).roundToInt().coerceIn(0, maxMonths)
                            }
                        }
                    }
                    .pointerInput(maxMonths) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width > 0) {
                                val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                scrubMonth = (fraction * maxMonths).roundToInt().coerceIn(0, maxMonths)
                            }
                        }
                    }
                    .testTag("debt_strategy_payoff_canvas")
            ) {
                val padTop = 10.dp.toPx()
                val padBottom = 10.dp.toPx()
                val plotHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val plotWidth = size.width.coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                // Horizontal grid lines
                for (g in 0..3) {
                    val y = padTop + plotHeight * (g / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(plotWidth, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                fun xForMonth(monthIdx: Int): Float =
                    (monthIdx.toFloat() / maxMonths.toFloat()).coerceIn(0f, 1f) * plotWidth

                fun yForBalance(balanceToman: Long): Float {
                    val ratio = (balanceToman.toFloat() / maxBalance).coerceIn(0f, 1f)
                    return padTop + plotHeight * (1f - ratio)
                }

                fun drawBalanceCurve(
                    points: List<StrategyMonthlyBalancePoint>,
                    color: Color,
                    strokeWidthPx: Float,
                    dashed: Boolean,
                    fillArea: Boolean
                ) {
                    if (points.size < 2) return
                    val linePath = Path()
                    val areaPath = Path()
                    val visibleLimit = (points.size * sweepFraction).roundToInt().coerceIn(2, points.size)

                    var lastX = 0f
                    for (idx in 0 until visibleLimit) {
                        val pt = points[idx]
                        val px = xForMonth(pt.monthIndex)
                        val py = yForBalance(pt.remainingBalanceToman)
                        if (idx == 0) {
                            linePath.moveTo(px, py)
                            areaPath.moveTo(px, padTop + plotHeight)
                            areaPath.lineTo(px, py)
                        } else {
                            linePath.lineTo(px, py)
                            areaPath.lineTo(px, py)
                        }
                        lastX = px
                    }
                    if (fillArea) {
                        areaPath.lineTo(lastX, padTop + plotHeight)
                        areaPath.close()
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.24f), Color.Transparent),
                                startY = padTop,
                                endY = padTop + plotHeight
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

                // 1. Minimum-Only baseline dashed curve
                drawBalanceCurve(
                    points = report.minimumOnlyCurve,
                    color = baselineColor,
                    strokeWidthPx = 2.dp.toPx(),
                    dashed = true,
                    fillArea = false
                )
                // 2. Inactive strategy secondary curve
                if (activeStrategy == DebtPayoffStrategy.AVALANCHE) {
                    drawBalanceCurve(
                        points = report.snowball.monthlyCurve,
                        color = snowballColor.copy(alpha = 0.72f),
                        strokeWidthPx = 2.4.dp.toPx(),
                        dashed = false,
                        fillArea = false
                    )
                    drawBalanceCurve(
                        points = report.avalanche.monthlyCurve,
                        color = avalancheColor,
                        strokeWidthPx = 3.2.dp.toPx(),
                        dashed = false,
                        fillArea = true
                    )
                } else {
                    drawBalanceCurve(
                        points = report.avalanche.monthlyCurve,
                        color = avalancheColor.copy(alpha = 0.72f),
                        strokeWidthPx = 2.4.dp.toPx(),
                        dashed = false,
                        fillArea = false
                    )
                    drawBalanceCurve(
                        points = report.snowball.monthlyCurve,
                        color = snowballColor,
                        strokeWidthPx = 3.2.dp.toPx(),
                        dashed = false,
                        fillArea = true
                    )
                }

                // 3. Vertical Scrub Marker & Highlight Dots
                val scrubX = xForMonth(safeScrub)
                drawLine(
                    color = activeAccent.copy(alpha = 0.55f),
                    start = Offset(scrubX, padTop),
                    end = Offset(scrubX, padTop + plotHeight),
                    strokeWidth = 1.4.dp.toPx()
                )
                drawCircle(
                    color = avalancheColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(scrubX, yForBalance(avalancheAtScrub.remainingBalanceToman))
                )
                drawCircle(
                    color = snowballColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(scrubX, yForBalance(snowballAtScrub.remainingBalanceToman))
                )
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            // Horizontal Total Interest Paid Comparison Bars
            Text(
                text = "مقایسه کل سود پرداختی (تومان)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold
            )

            val maxInterest = maxOf(
                report.minimumOnlyTotalInterestToman,
                report.avalanche.totalInterestPaidToman,
                report.snowball.totalInterestPaidToman,
                1L
            )
            InterestComparisonBarRow(
                label = "فقط حداقل قسط",
                amountToman = report.minimumOnlyTotalInterestToman,
                fraction = (report.minimumOnlyTotalInterestToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                barColor = ext.danger.copy(alpha = 0.75f),
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )
            InterestComparisonBarRow(
                label = "گلوله برفی",
                amountToman = report.snowball.totalInterestPaidToman,
                fraction = (report.snowball.totalInterestPaidToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                barColor = snowballColor,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )
            InterestComparisonBarRow(
                label = "روش بهمن",
                amountToman = report.avalanche.totalInterestPaidToman,
                fraction = (report.avalanche.totalInterestPaidToman.toFloat() / maxInterest.toFloat()).coerceIn(0f, 1f),
                barColor = avalancheColor,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )
        }
    }
}

@Composable
private fun InterestComparisonBarRow(
    label: String,
    amountToman: Long,
    fraction: Float,
    barColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val animController = LocalAnimationController.current
    val animatedFraction = rememberSpringFloatAnimatable(
        targetValue = fraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(amountToman, currencyUnit),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = barColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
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
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ScrubMetricCell(label: String, value: String, accentColor: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun samplePointAtMonth(
    curve: List<StrategyMonthlyBalancePoint>,
    monthIndex: Int
): StrategyMonthlyBalancePoint {
    if (curve.isEmpty()) {
        return StrategyMonthlyBalancePoint(
            monthIndex = monthIndex,
            dateJalali = "",
            monthLabelFa = "",
            remainingBalanceToman = 0L,
            cumulativeInterestToman = 0L,
            paymentThisMonthToman = 0L,
            clearedCount = 0
        )
    }
    val exact = curve.firstOrNull { it.monthIndex == monthIndex }
    if (exact != null) return exact
    val last = curve.last()
    return if (monthIndex >= last.monthIndex) {
        last.copy(monthIndex = monthIndex, remainingBalanceToman = 0L)
    } else {
        curve.first()
    }
}

/**
 * Dialog for adding or editing an individual debt inside the Snowball/Avalanche calculator.
 */
@Composable
fun DebtStrategyItemEditorDialog(
    initialDebt: CalculatorDebtItem?,
    onDismiss: () -> Unit,
    onSave: (
        id: String,
        name: String,
        balanceToman: Long,
        annualInterestRatePercent: Double,
        minimumPaymentToman: Long
    ) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val isEdit = initialDebt != null

    var nameInput by remember(initialDebt) { mutableStateOf(initialDebt?.name.orEmpty()) }
    var balanceInput by remember(initialDebt) {
        mutableStateOf(if (initialDebt != null && initialDebt.balanceToman > 0L) initialDebt.balanceToman.toString() else "")
    }
    var aprInput by remember(initialDebt) {
        mutableStateOf(
            if (initialDebt != null) String.format(Locale.US, "%.1f", initialDebt.annualInterestRatePercent).removeSuffix(".0")
            else "18"
        )
    }
    var minPaymentInput by remember(initialDebt) {
        mutableStateOf(
            if (initialDebt != null && initialDebt.minimumPaymentToman > 0L) initialDebt.minimumPaymentToman.toString() else ""
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedBalance = PersianCurrencyEngine.toEnglishDigits(balanceInput).filter { it.isDigit() }.toLongOrNull() ?: 0L
    val parsedApr = PersianCurrencyEngine.toEnglishDigits(aprInput).replace("٫", ".").replace(",", ".").toDoubleOrNull() ?: -1.0
    val suggestedMin = remember(parsedBalance, parsedApr) {
        if (parsedBalance > 0L && parsedApr >= 0.0) {
            DebtStrategyCalculatorEngine.suggestMinimumPaymentToman(parsedBalance, parsedApr)
        } else {
            0L
        }
    }

    val presets = remember {
        listOf(
            "کارت اعتباری" to "28",
            "وام بانکی" to "23",
            "خرید اقساطی" to "15",
            "قرض‌الحسنه" to "4"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = ext.positive
                )
                Text(
                    text = if (isEdit) "ویرایش بدهی" else "افزودن بدهی به محاسبه‌گر",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "قالب سریع:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (presetName, presetApr) ->
                        FilterChip(
                            selected = nameInput == presetName,
                            onClick = {
                                nameInput = presetName
                                aprInput = presetApr
                                validationError = null
                            },
                            label = { Text(presetName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                                selectedLabelColor = ext.positive
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        validationError = null
                    },
                    label = { Text("عنوان بدهی") },
                    placeholder = { Text("مثلاً: وام خودرو بانک ملت") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_calc_name_input")
                )

                OutlinedTextField(
                    value = balanceInput,
                    onValueChange = { raw ->
                        balanceInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        validationError = null
                    },
                    label = { Text("مانده فعلی بدهی (تومان)") },
                    placeholder = { Text("مثلاً: 25000000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_calc_balance_input")
                )

                OutlinedTextField(
                    value = aprInput,
                    onValueChange = { raw ->
                        val cleaned = PersianCurrencyEngine.toEnglishDigits(raw)
                            .replace("٫", ".")
                            .filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) {
                            aprInput = cleaned
                            validationError = null
                        }
                    },
                    label = { Text("نرخ سود سالانه (درصد)") },
                    placeholder = { Text("مثلاً: 23") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Percent,
                            contentDescription = "درصد سود",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_calc_apr_input")
                )

                OutlinedTextField(
                    value = minPaymentInput,
                    onValueChange = { raw ->
                        minPaymentInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        validationError = null
                    },
                    label = { Text("حداقل قسط ماهانه (تومان)") },
                    placeholder = {
                        Text(
                            if (suggestedMin > 0L) "پیشنهادی: $suggestedMin" else "مثلاً: 2000000"
                        )
                    },
                    supportingText = if (suggestedMin > 0L) {
                        {
                            TextButton(
                                onClick = {
                                    minPaymentInput = suggestedMin.toString()
                                    validationError = null
                                }
                            ) {
                                Text(
                                    text = "استفاده از قسط پیشنهادی (${formatCompactPersianToman(suggestedMin, false)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.positive
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_calc_min_payment_input")
                )

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val balance = PersianCurrencyEngine.toEnglishDigits(balanceInput)
                        .filter { it.isDigit() }
                        .toLongOrNull() ?: 0L
                    val apr = PersianCurrencyEngine.toEnglishDigits(aprInput)
                        .replace("٫", ".")
                        .replace(",", ".")
                        .toDoubleOrNull() ?: -1.0
                    val minPay = PersianCurrencyEngine.toEnglishDigits(minPaymentInput)
                        .filter { it.isDigit() }
                        .toLongOrNull() ?: 0L

                    val validation = DebtStrategyCalculatorEngine.validateDebtInput(
                        name = nameInput,
                        balanceToman = balance,
                        annualInterestRatePercent = apr,
                        minimumPaymentToman = minPay
                    )
                    if (!validation.isValid) {
                        validationError = validation.errorMessageFa
                    } else {
                        val id = initialDebt?.id ?: "manual_${System.currentTimeMillis()}"
                        onSave(id, nameInput.trim(), balance, apr, minPay)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("debt_calc_save_btn")
            ) {
                Text(if (isEdit) "ذخیره تغییرات" else "افزودن بدهی", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("انصراف")
            }
        }
    )
}
