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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.LoanRepaymentSummary
import com.example.domain.LoanScheduleRow
import com.example.domain.LoanYearlyAmortizationRow
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale

enum class AmortizationViewMode(val labelFa: String) {
    MONTHLY("جدول ماهانه"),
    YEARLY("خلاصه سالانه")
}

/**
 * Interactive Amortization Curve & Monthly Principal/Interest Split chart.
 * Supports tap and horizontal drag scrubbing across all months, highlighting the crossover month
 * where monthly principal paid first exceeds monthly interest paid.
 */
@Composable
fun AmortizationCurveChartCard(
    summary: LoanRepaymentSummary,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    if (!summary.isValid || summary.schedule.isEmpty()) return

    val ext = LocalTarazinoColors.current
    val principalColor = ext.positive
    val interestColor = MaterialTheme.colorScheme.secondary
    val balanceColor = MaterialTheme.colorScheme.primary
    val extraColor = ext.info
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    var selectedIndex by remember(summary.schedule.size) {
        mutableIntStateOf((summary.crossoverMonthNumber?.minus(1) ?: 0).coerceIn(0, summary.schedule.lastIndex))
    }
    LaunchedEffect(summary.schedule.size, summary.crossoverMonthNumber) {
        selectedIndex = selectedIndex.coerceIn(0, summary.schedule.lastIndex)
    }

    val selectedRow = summary.schedule.getOrElse(selectedIndex) { summary.schedule.first() }
    val maxPayment = remember(summary.schedule) {
        summary.schedule.maxOfOrNull { it.monthlyPaymentToman }?.coerceAtLeast(1L) ?: 1L
    }
    val maxBalance = remember(summary.principalAmountToman) {
        summary.principalAmountToman.coerceAtLeast(1L)
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("amortization_curve_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "نمودار تعاملی استهلاک اصل و سود",
                subtitle = "برای مشاهده جزئیات دقیق هر ماه روی نمودار لمس کنید یا بکشید",
                icon = Icons.Default.ShowChart,
                accentColor = balanceColor
            )

            // Live Scrub Tooltip Readout for Selected Month
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amortization_chart_selected_tooltip")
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
                        Text(
                            text = "قسط ${PersianCurrencyEngine.toPersianDigits(selectedRow.monthNumber.toString())} • ${JalaliCalendarEngine.formatJalaliShortText(selectedRow.dueDateJalali)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val pPct = PersianCurrencyEngine.toPersianDigits(
                            String.format(Locale.US, "%.0f", selectedRow.principalPercentOfPayment)
                        )
                        val iPct = PersianCurrencyEngine.toPersianDigits(
                            String.format(Locale.US, "%.0f", selectedRow.interestPercentOfPayment)
                        )
                        Text(
                            text = "اصل $pPct٪ / سود $iPct٪",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = principalColor
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChartStatChip(
                            label = "اصل ماه",
                            value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(
                                selectedRow.principalPartToman + selectedRow.extraPrincipalToman,
                                currencyUnit
                            ),
                            color = principalColor,
                            modifier = Modifier.weight(1f)
                        )
                        ChartStatChip(
                            label = "سود ماه",
                            value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(
                                selectedRow.interestPartToman,
                                currencyUnit
                            ),
                            color = interestColor,
                            modifier = Modifier.weight(1f)
                        )
                        ChartStatChip(
                            label = "مانده پایان",
                            value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(
                                selectedRow.remainingBalanceToman,
                                currencyUnit
                            ),
                            color = balanceColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Interactive Canvas: Stacked Principal/Interest Bars + Remaining Balance Line
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f))
                    .pointerInput(summary.schedule.size) {
                        detectTapGestures { offset ->
                            val count = summary.schedule.size
                            if (count > 0 && size.width > 0) {
                                val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIndex = ((fraction * count).toInt()).coerceIn(0, count - 1)
                            }
                        }
                    }
                    .pointerInput(summary.schedule.size) {
                        detectHorizontalDragGestures { change, _ ->
                            val count = summary.schedule.size
                            if (count > 0 && size.width > 0) {
                                val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                selectedIndex = ((fraction * count).toInt()).coerceIn(0, count - 1)
                            }
                        }
                    }
                    .testTag("amortization_curve_canvas")
            ) {
                val padH = 12.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 14.dp.toPx()
                val chartW = (size.width - padH * 2f).coerceAtLeast(1f)
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                // Horizontal grid lines (25%, 50%, 75%)
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = padTop + chartH * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(padH, y),
                        end = Offset(padH + chartW, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                val rows = summary.schedule
                val count = rows.size
                val slotW = chartW / count.coerceAtLeast(1).toFloat()
                val barW = (slotW * 0.72f).coerceIn(2f, 22.dp.toPx())

                // Draw stacked monthly payment bars (bottom = Principal, middle = Extra, top = Interest)
                rows.forEachIndexed { idx, row ->
                    val centerX = padH + slotW * (idx + 0.5f)
                    val leftX = centerX - barW / 2f
                    val barAlpha = if (idx == selectedIndex) 1f else 0.52f

                    val totalBarH = (row.monthlyPaymentToman.toDouble() / maxPayment.toDouble()).toFloat()
                        .coerceIn(0f, 1f) * (chartH * 0.78f)
                    val principalH = if (row.monthlyPaymentToman > 0L) {
                        totalBarH * (row.principalPartToman.toFloat() / row.monthlyPaymentToman.toFloat())
                    } else 0f
                    val extraH = if (row.monthlyPaymentToman > 0L) {
                        totalBarH * (row.extraPrincipalToman.toFloat() / row.monthlyPaymentToman.toFloat())
                    } else 0f
                    val interestH = (totalBarH - principalH - extraH).coerceAtLeast(0f)

                    val baseBottomY = padTop + chartH

                    if (principalH > 0.5f) {
                        drawRoundRect(
                            color = principalColor.copy(alpha = barAlpha),
                            topLeft = Offset(leftX, baseBottomY - principalH),
                            size = Size(barW, principalH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                    if (extraH > 0.5f) {
                        drawRect(
                            color = extraColor.copy(alpha = barAlpha),
                            topLeft = Offset(leftX, baseBottomY - principalH - extraH),
                            size = Size(barW, extraH)
                        )
                    }
                    if (interestH > 0.5f) {
                        drawRoundRect(
                            color = interestColor.copy(alpha = barAlpha),
                            topLeft = Offset(leftX, baseBottomY - principalH - extraH - interestH),
                            size = Size(barW, interestH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }

                // Draw Remaining Balance smooth curve + gradient fill
                val balancePath = Path()
                val fillPath = Path()
                rows.forEachIndexed { idx, row ->
                    val x = padH + slotW * (idx + 0.5f)
                    val ratio = (row.remainingBalanceToman.toDouble() / maxBalance.toDouble()).toFloat().coerceIn(0f, 1f)
                    val y = padTop + chartH * (1f - ratio)
                    if (idx == 0) {
                        balancePath.moveTo(x, y)
                        fillPath.moveTo(x, padTop + chartH)
                        fillPath.lineTo(x, y)
                    } else {
                        balancePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                val lastX = padH + slotW * (count - 0.5f)
                fillPath.lineTo(lastX, padTop + chartH)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(balanceColor.copy(alpha = 0.22f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + chartH
                    )
                )
                drawPath(
                    path = balancePath,
                    color = balanceColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Crossover month vertical dashed marker
                summary.crossoverMonthNumber?.let { crossMonth ->
                    val crossIdx = (crossMonth - 1).coerceIn(0, count - 1)
                    val cx = padH + slotW * (crossIdx + 0.5f)
                    drawLine(
                        color = principalColor.copy(alpha = 0.8f),
                        start = Offset(cx, padTop),
                        end = Offset(cx, padTop + chartH),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }

                // Selected month active scrub marker dot on balance line
                val selX = padH + slotW * (selectedIndex + 0.5f)
                val selRatio = (selectedRow.remainingBalanceToman.toDouble() / maxBalance.toDouble()).toFloat().coerceIn(0f, 1f)
                val selY = padTop + chartH * (1f - selRatio)
                drawLine(
                    color = balanceColor.copy(alpha = 0.55f),
                    start = Offset(selX, padTop),
                    end = Offset(selX, padTop + chartH),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.5.dp.toPx(),
                    center = Offset(selX, selY)
                )
                drawCircle(
                    color = balanceColor,
                    radius = 3.8.dp.toPx(),
                    center = Offset(selX, selY)
                )
            }

            // Legend + Crossover Month Callout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDotLabel(color = principalColor, label = "سهم اصل")
                LegendDotLabel(color = interestColor, label = "سهم سود")
                if (summary.extraMonthlyPaymentToman > 0L) {
                    LegendDotLabel(color = extraColor, label = "پرداخت مازاد")
                }
                LegendDotLabel(color = balanceColor, label = "منحنی مانده بدهی")
            }

            summary.crossoverMonthNumber?.let { crossMonth ->
                val crossFa = PersianCurrencyEngine.toPersianDigits(crossMonth.toString())
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = principalColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, principalColor.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("amortization_crossover_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = "نقطه عطف اصل و سود",
                            tint = principalColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "نقطه عطف استهلاک: از قسط $crossFa سهم بازپرداخت اصل وام از سود ماهانه بیشتر می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartStatChip(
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

@Composable
private fun LegendDotLabel(color: Color, label: String) {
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

/**
 * Header controls for switching between Detailed Monthly Amortization Schedule vs. Yearly Rollup,
 * filtering by Jalali year, and exporting the full CSV breakdown.
 */
@Composable
fun AmortizationScheduleControlsBar(
    summary: LoanRepaymentSummary,
    viewMode: AmortizationViewMode,
    onViewModeChange: (AmortizationViewMode) -> Unit,
    selectedJalaliYear: Int?,
    onSelectJalaliYear: (Int?) -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val monthsFa = PersianCurrencyEngine.toPersianDigits(summary.totalMonths.toString())

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "جدول دقیق استهلاک وام (اصل و سود)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$monthsFa قسط با مانده ابتدا، تفکیک اصل و سود هر ماه و مانده پایان",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onExportCsv,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("amortization_export_csv_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "خروجی CSV جدول استهلاک",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "خروجی CSV",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // View Mode Selector: Monthly vs Yearly
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmortizationViewMode.entries.forEach { mode ->
                val isSelected = viewMode == mode
                FilterChip(
                    selected = isSelected,
                    onClick = { onViewModeChange(mode) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (mode == AmortizationViewMode.MONTHLY) {
                                Icons.Default.TableRows
                            } else {
                                Icons.Default.CalendarViewMonth
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = mode.labelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                        selectedLabelColor = ext.positive,
                        selectedLeadingIconColor = ext.positive
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("amortization_view_${mode.name.lowercase()}")
                )
            }
        }

        // Jalali Year Filter Chips (when in Monthly mode and loan spans > 1 Jalali year)
        if (viewMode == AmortizationViewMode.MONTHLY && summary.yearlySummary.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedJalaliYear == null,
                    onClick = { onSelectJalaliYear(null) },
                    label = { Text("همه سال‌ها", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("amortization_year_filter_all")
                )
                summary.yearlySummary.forEach { yr ->
                    val yrFa = PersianCurrencyEngine.toPersianDigits(yr.jalaliYear.toString())
                    FilterChip(
                        selected = selectedJalaliYear == yr.jalaliYear,
                        onClick = { onSelectJalaliYear(yr.jalaliYear) },
                        label = { Text("سال $yrFa", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("amortization_year_filter_${yr.jalaliYear}")
                    )
                }
            }
        }
    }
}

/**
 * Detailed month-by-month amortization row card displaying Beginning Balance, Scheduled Payment,
 * exact Principal Paid (with % share), Interest Paid (with % share), optional Extra Principal,
 * miniature Principal-vs-Interest split bar, cumulative totals, and Ending Balance.
 */
@Composable
fun DetailedAmortizationMonthRow(
    row: LoanScheduleRow,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val totalRowPrincipal = row.principalPartToman + row.extraPrincipalToman
    val principalFraction = (row.principalPercentOfPayment / 100f).coerceIn(0f, 1f)
    val pPctFa = PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.0f", row.principalPercentOfPayment))
    val iPctFa = PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.0f", row.interestPercentOfPayment))

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.76f),
        border = BorderStroke(
            width = if (row.isCrossoverMonth) 1.5.dp else 1.dp,
            color = if (row.isCrossoverMonth) ext.positive else ext.cardBorderTop.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("amortization_month_row_${row.monthNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Month # + Jalali Date + Total Payment + Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            text = PersianCurrencyEngine.toPersianDigits(row.monthNumber.toString()),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.positive,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "قسط ${PersianCurrencyEngine.toPersianDigits(row.monthNumber.toString())} • ${JalaliCalendarEngine.formatJalaliShortText(row.dueDateJalali)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (row.isCrossoverMonth) {
                            Text(
                                text = "نقطه عطف: سهم اصل از سود بیشتر شد",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(row.monthlyPaymentToman, currencyUnit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = PersianCurrencyEngine.toPersianDigits(row.dueDateJalali),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Per-Month Principal vs. Interest Split Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(principalFraction.coerceIn(0.01f, 1f))
                        .clip(CircleShape)
                        .background(ext.positive)
                )
            }

            // Exact 2x2 Amortization Ledger Grid: Beginning Balance, Principal, Interest, Ending Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmortizationCell(
                    label = "سهم اصل ($pPctFa٪)",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(totalRowPrincipal, currencyUnit),
                    valueColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                AmortizationCell(
                    label = "سهم سود ($iPctFa٪)",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(row.interestPartToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmortizationCell(
                    label = "مانده ابتدای دوره",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(row.beginningBalanceToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                AmortizationCell(
                    label = "مانده پایان دوره",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(row.remainingBalanceToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (row.extraPrincipalToman > 0L) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.info.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (privacyMasked) {
                            "شامل پرداخت مازاد روی اصل: •••"
                        } else {
                            "شامل پرداخت مازاد روی اصل: ${PersianCurrencyEngine.formatAmount(row.extraPrincipalToman, currencyUnit)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.info,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            // Cumulative Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (privacyMasked) {
                        "اصل تجمعی: •••"
                    } else {
                        "اصل تجمعی: ${PersianCurrencyEngine.formatAmount(row.cumulativePrincipalPaidToman, currencyUnit)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.positive
                )
                Text(
                    text = if (privacyMasked) {
                        "سود تجمعی: •••"
                    } else {
                        "سود تجمعی: ${PersianCurrencyEngine.formatAmount(row.cumulativeInterestPaidToman, currencyUnit)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

/**
 * Yearly amortization rollup summary card grouped by Persian (Jalali) calendar year.
 */
@Composable
fun DetailedAmortizationYearRow(
    yearRow: LoanYearlyAmortizationRow,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val yearFa = PersianCurrencyEngine.toPersianDigits(yearRow.jalaliYear.toString())
    val monthsFa = PersianCurrencyEngine.toPersianDigits(yearRow.monthsCount.toString())
    val principalFraction = (yearRow.principalPercentOfYearPayment / 100f).coerceIn(0f, 1f)
    val pPctFa = PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.0f", yearRow.principalPercentOfYearPayment))

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("amortization_year_row_${yearRow.jalaliYear}")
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
                    text = "سال شمسی $yearFa ($monthsFa قسط)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(yearRow.totalPaymentToman, currencyUnit),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(principalFraction.coerceIn(0.01f, 1f))
                        .clip(CircleShape)
                        .background(ext.positive)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmortizationCell(
                    label = "کل اصل سال ($pPctFa٪)",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(yearRow.totalPrincipalToman, currencyUnit),
                    valueColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                AmortizationCell(
                    label = "کل سود سال",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(yearRow.totalInterestToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AmortizationCell(
                    label = "مانده ابتدای سال",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(yearRow.beginningBalanceToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                AmortizationCell(
                    label = "مانده پایان سال",
                    value = if (privacyMasked) "•••" else PersianCurrencyEngine.formatAmount(yearRow.endingBalanceToman, currencyUnit),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AmortizationCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
