package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.EventType
import com.example.data.MonthlyMilestoneExpenseAggregate
import com.example.domain.ExpenseTrendChartMode
import com.example.domain.ExpenseTrendDirection
import com.example.domain.ExpenseTrendSeriesFilter
import com.example.domain.MonthlyExpenseTrendEngine
import com.example.domain.MonthlyExpenseTrendPoint
import com.example.domain.MonthlyExpenseTrendReport
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive native Jetpack Compose Monthly Expense Trend visualization modeled after
 * D3/Recharts Area Spline & Stacked Column charts, driven reactively by Room SQLite
 * aggregations of the `events` table (payment milestones, loan due dates, and check maturities).
 */
@Composable
fun MonthlyExpenseTrendChartCard(
    monthlyAggregates: List<MonthlyMilestoneExpenseAggregate>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onAddMilestoneClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    var horizonMonths by remember { mutableIntStateOf(6) }
    var chartMode by remember { mutableStateOf(ExpenseTrendChartMode.AREA_SPLINE) }
    var seriesFilter by remember { mutableStateOf(ExpenseTrendSeriesFilter.ALL_EVENTS) }

    val report: MonthlyExpenseTrendReport = remember(monthlyAggregates, horizonMonths, seriesFilter) {
        MonthlyExpenseTrendEngine.buildReport(
            aggregates = monthlyAggregates,
            horizonMonths = horizonMonths,
            filter = seriesFilter
        )
    }

    val defaultSelectedIdx = remember(report.points) {
        report.points.indexOfFirst { it.isCurrentMonth }
            .takeIf { it >= 0 }
            ?: report.points.indexOfLast { it.selectedAmountToman > 0L }.coerceAtLeast(0)
    }
    var selectedIndex by remember(report.points.size, horizonMonths, seriesFilter) {
        mutableIntStateOf(defaultSelectedIdx.coerceIn(0, (report.points.size - 1).coerceAtLeast(0)))
    }
    val focusedPoint = report.points.getOrNull(selectedIndex.coerceIn(0, (report.points.size - 1).coerceAtLeast(0)))

    var revealTriggered by remember(chartMode, horizonMonths, seriesFilter) { mutableStateOf(false) }
    LaunchedEffect(chartMode, horizonMonths, seriesFilter) {
        revealTriggered = true
    }
    val chartProgress = rememberSpringFloatAnimatable(
        targetValue = if (revealTriggered) 1f else 0f,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val trendColor = when (report.trendDirection) {
        ExpenseTrendDirection.RISING -> ext.danger
        ExpenseTrendDirection.FALLING -> ext.positive
        ExpenseTrendDirection.STABLE -> ext.info
    }
    val trendIcon = when (report.trendDirection) {
        ExpenseTrendDirection.RISING -> Icons.AutoMirrored.Filled.TrendingUp
        ExpenseTrendDirection.FALLING -> Icons.AutoMirrored.Filled.TrendingDown
        ExpenseTrendDirection.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat
    }
    val trendBadgeText = when (report.trendDirection) {
        ExpenseTrendDirection.RISING -> "صعودی +${PersianCurrencyEngine.toPersianDigits(abs(report.trendChangePercent).toString())}٪"
        ExpenseTrendDirection.FALLING -> "کاهشی -${PersianCurrencyEngine.toPersianDigits(abs(report.trendChangePercent).toString())}٪"
        ExpenseTrendDirection.STABLE -> "روند پایدار"
    }

    val milestoneColor = Color(EventType.PAYMENT_MILESTONE.colorHex)
    val loanDueColor = Color(EventType.LOAN_DUE_DATE.colorHex)
    val checkColor = Color(EventType.CHECK_MATURITY.colorHex)

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_expense_trend_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header & Macro Trend Pill
            TarazinoSectionHeader(
                title = "روند هزینه‌های ماهانه",
                subtitle = "نمودار تعاملی نقاط عطف پرداخت و سررسیدها (Room)",
                icon = Icons.AutoMirrored.Filled.ShowChart,
                accentColor = ext.positive,
                trailing = {
                    if (report.hasAnyData) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = trendColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, trendColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = trendIcon,
                                    contentDescription = trendBadgeText,
                                    tint = trendColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = trendBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = trendColor
                                )
                            }
                        }
                    }
                }
            )

            // 2. Chart Mode & Horizon Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartModeToggleChip(
                        label = ExpenseTrendChartMode.AREA_SPLINE.labelFa,
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        selected = chartMode == ExpenseTrendChartMode.AREA_SPLINE,
                        accentColor = ext.positive,
                        onClick = { chartMode = ExpenseTrendChartMode.AREA_SPLINE },
                        tag = "expense_trend_mode_spline"
                    )
                    ChartModeToggleChip(
                        label = ExpenseTrendChartMode.STACKED_BARS.labelFa,
                        icon = Icons.Default.BarChart,
                        selected = chartMode == ExpenseTrendChartMode.STACKED_BARS,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = { chartMode = ExpenseTrendChartMode.STACKED_BARS },
                        tag = "expense_trend_mode_bars"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.45f))
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf(6 to "۶ ماه", 12 to "۱۲ ماه").forEach { (months, label) ->
                            val isSelected = horizonMonths == months
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) ext.positive.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { horizonMonths = months }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("expense_trend_horizon_${months}m"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 3. Series Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseTrendSeriesFilter.entries.forEach { filter ->
                    val selected = seriesFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { seriesFilter = filter },
                        label = {
                            Text(
                                text = filter.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                            selectedLabelColor = ext.positive
                        ),
                        modifier = Modifier.testTag("expense_trend_filter_${filter.name.lowercase()}")
                    )
                }
            }

            // 4. Empty State vs Interactive Chart Canvas + Inspector
            if (!report.hasAnyData) {
                EmptyExpenseTrendState(
                    filter = seriesFilter,
                    onAddMilestoneClick = onAddMilestoneClick
                )
            } else {
                // Recharts-style Interactive Tooltip / Month Inspector Banner
                focusedPoint?.let { point ->
                    ActiveMonthInspectorBanner(
                        point = point,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        milestoneColor = milestoneColor,
                        loanDueColor = loanDueColor,
                        checkColor = checkColor
                    )
                }

                // Interactive Chart Canvas + Synchronized LTR X-Axis
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        val maxAxisVal = remember(report.maxPointAmountToman) {
                            computeNiceCeiling(report.maxPointAmountToman)
                        }

                        // Y-Axis top/mid scale captions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سقف محور: ${formatCompactPersianToman(maxAxisVal, privacyMasked)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "لمس یا کشیدن انگشت برای بررسی هر ماه",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = ext.positive.copy(alpha = 0.85f)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Force LTR coordinate space so Canvas X coordinates, tap/drag offsets, and X-axis labels match 1:1
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                InteractiveExpenseTrendCanvas(
                                    points = report.points,
                                    maxAxisValue = maxAxisVal,
                                    chartMode = chartMode,
                                    selectedIndex = selectedIndex,
                                    revealProgress = chartProgress,
                                    primaryLineColor = ext.positive,
                                    completedLineColor = MaterialTheme.colorScheme.secondary,
                                    milestoneBarColor = milestoneColor,
                                    loanDueBarColor = loanDueColor,
                                    checkBarColor = checkColor,
                                    gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    surfaceColor = MaterialTheme.colorScheme.surface,
                                    onSelectIndex = { idx -> selectedIndex = idx },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(195.dp)
                                        .testTag("expense_trend_interactive_canvas")
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Synchronized Jalali Month X-Axis Labels
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    report.points.forEachIndexed { idx, pt ->
                                        val isSelected = idx == selectedIndex
                                        val labelText = if (report.points.size > 6) {
                                            pt.shortMonthFa.take(3)
                                        } else {
                                            pt.shortMonthFa
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { selectedIndex = idx }
                                                .padding(vertical = 3.dp)
                                                .testTag("expense_trend_month_label_$idx")
                                        ) {
                                            Text(
                                                text = labelText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = if (report.points.size > 6) 9.sp else 10.5.sp,
                                                fontWeight = if (isSelected || pt.isCurrentMonth) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = when {
                                                    isSelected -> ext.positive
                                                    pt.isCurrentMonth -> MaterialTheme.colorScheme.secondary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Clip,
                                                textAlign = TextAlign.Center
                                            )
                                            if (pt.isCurrentMonth) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.secondary)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Legend Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (chartMode == ExpenseTrendChartMode.AREA_SPLINE) {
                                TrendLegendItem(label = "کل هزینه ماهانه", color = ext.positive)
                                TrendLegendItem(label = "پرداخت/تکمیل‌شده", color = MaterialTheme.colorScheme.secondary)
                            } else {
                                TrendLegendItem(label = "نقاط عطف پرداخت", color = milestoneColor)
                                TrendLegendItem(label = "سررسید وام", color = loanDueColor)
                                TrendLegendItem(label = "چک صیادی", color = checkColor)
                            }
                        }
                    }
                }

                // 5. Bottom 3-Metric Summary Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrendKpiBox(
                        label = "میانگین ماهانه",
                        value = formatCompactPersianToman(report.averageMonthlyExpenseToman, privacyMasked),
                        accentColor = ext.positive,
                        modifier = Modifier.weight(1f)
                    )
                    TrendKpiBox(
                        label = report.peakMonth?.let { "اوج (${it.shortMonthFa})" } ?: "اوج هزینه",
                        value = formatCompactPersianToman(report.maxPointAmountToman, privacyMasked),
                        accentColor = ext.danger,
                        modifier = Modifier.weight(1f)
                    )
                    TrendKpiBox(
                        label = "نرخ تسویه دوره",
                        value = "${PersianCurrencyEngine.toPersianDigits(report.completionRatePercent.toString())}٪",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveExpenseTrendCanvas(
    points: List<MonthlyExpenseTrendPoint>,
    maxAxisValue: Long,
    chartMode: ExpenseTrendChartMode,
    selectedIndex: Int,
    revealProgress: Float,
    primaryLineColor: Color,
    completedLineColor: Color,
    milestoneBarColor: Color,
    loanDueBarColor: Color,
    checkBarColor: Color,
    gridColor: Color,
    surfaceColor: Color,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMax = maxAxisValue.coerceAtLeast(1L).toFloat()
    val count = points.size.coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .pointerInput(count) {
                detectTapGestures { offset ->
                    val slotWidth = size.width.toFloat() / count.toFloat()
                    val tappedIdx = (offset.x / slotWidth).toInt().coerceIn(0, count - 1)
                    onSelectIndex(tappedIdx)
                }
            }
            .pointerInput(count) {
                detectHorizontalDragGestures { change, _ ->
                    val slotWidth = size.width.toFloat() / count.toFloat()
                    val draggedIdx = (change.position.x / slotWidth).toInt().coerceIn(0, count - 1)
                    onSelectIndex(draggedIdx)
                }
            }
    ) {
        val topPad = 14.dp.toPx()
        val bottomPad = 12.dp.toPx()
        val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val slotWidth = size.width / count.toFloat()

        fun xForIndex(i: Int): Float = (slotWidth * i) + (slotWidth * 0.5f)
        fun yForValue(amount: Long): Float {
            val ratio = (amount.toFloat() / safeMax).coerceIn(0f, 1f) * revealProgress.coerceIn(0f, 1.05f)
            return (topPad + plotHeight * (1f - ratio)).coerceIn(topPad * 0.5f, topPad + plotHeight)
        }

        // 1. Horizontal dashed gridlines (Recharts CartesianGrid aesthetic)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        for (step in 0..3) {
            val y = topPad + (plotHeight * step / 3f)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (step == 3) null else dashEffect
            )
        }

        val activeIdx = selectedIndex.coerceIn(0, count - 1)
        val activeX = xForIndex(activeIdx)

        // 2. Active vertical crosshair highlight band
        drawRoundRect(
            color = primaryLineColor.copy(alpha = 0.08f),
            topLeft = Offset(activeX - (slotWidth * 0.36f), topPad * 0.4f),
            size = Size(slotWidth * 0.72f, plotHeight + topPad * 0.6f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawLine(
            color = primaryLineColor.copy(alpha = 0.55f),
            start = Offset(activeX, topPad * 0.5f),
            end = Offset(activeX, topPad + plotHeight),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        )

        if (chartMode == ExpenseTrendChartMode.AREA_SPLINE) {
            val primaryCoords = points.mapIndexed { i, pt ->
                Offset(xForIndex(i), yForValue(pt.selectedAmountToman))
            }
            val completedCoords = points.mapIndexed { i, pt ->
                Offset(xForIndex(i), yForValue(pt.completedAmountToman))
            }

            if (primaryCoords.size >= 2) {
                val splinePath = buildSmoothCubicSplinePath(primaryCoords)
                val areaPath = Path().apply {
                    addPath(splinePath)
                    lineTo(primaryCoords.last().x, topPad + plotHeight)
                    lineTo(primaryCoords.first().x, topPad + plotHeight)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryLineColor.copy(alpha = 0.34f),
                            primaryLineColor.copy(alpha = 0.03f)
                        ),
                        startY = topPad,
                        endY = topPad + plotHeight
                    )
                )
                drawPath(
                    path = splinePath,
                    color = primaryLineColor,
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Completed/settled secondary dashed spline
                val completedPath = buildSmoothCubicSplinePath(completedCoords)
                drawPath(
                    path = completedPath,
                    color = completedLineColor.copy(alpha = 0.85f),
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                )
            }

            // Data point nodes with active halo ring
            primaryCoords.forEachIndexed { idx, coord ->
                val isSelected = idx == activeIdx
                if (isSelected) {
                    drawCircle(
                        color = primaryLineColor.copy(alpha = 0.24f),
                        radius = 10.dp.toPx(),
                        center = coord
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 5.5.dp.toPx(),
                        center = coord
                    )
                    drawCircle(
                        color = primaryLineColor,
                        radius = 3.8.dp.toPx(),
                        center = coord
                    )
                } else {
                    drawCircle(
                        color = surfaceColor,
                        radius = 3.8.dp.toPx(),
                        center = coord
                    )
                    drawCircle(
                        color = primaryLineColor,
                        radius = 2.4.dp.toPx(),
                        center = coord
                    )
                }
            }
        } else {
            // Stacked Rounded Columns (Milestones + Loan Due + Sayadi Check)
            val barWidth = (slotWidth * 0.48f).coerceIn(8.dp.toPx(), 28.dp.toPx())
            val cornerPx = 5.dp.toPx()

            points.forEachIndexed { idx, pt ->
                val isSelected = idx == activeIdx
                val barLeft = xForIndex(idx) - (barWidth / 2f)
                val baseBottom = topPad + plotHeight
                var currentTop = baseBottom

                val segments = listOf(
                    pt.milestoneAmountToman to milestoneBarColor,
                    pt.loanDueAmountToman to loanDueBarColor,
                    pt.checkAmountToman to checkBarColor
                ).filter { it.first > 0L }

                val totalBarAmt = segments.sumOf { it.first }
                if (totalBarAmt > 0L) {
                    // Scale segments proportionally to selectedAmountToman when filtered
                    val scaleFactor = pt.selectedAmountToman.toFloat() / totalBarAmt.toFloat().coerceAtLeast(1f)
                    segments.forEach { (segAmt, segColor) ->
                        val effectiveAmt = (segAmt * scaleFactor).coerceAtLeast(0f)
                        val segHeight = ((effectiveAmt / safeMax) * plotHeight * revealProgress)
                            .coerceIn(0f, currentTop - topPad)
                        if (segHeight >= 1.5f) {
                            val topY = currentTop - segHeight
                            drawRoundRect(
                                color = if (isSelected) segColor else segColor.copy(alpha = 0.72f),
                                topLeft = Offset(barLeft, topY),
                                size = Size(barWidth, segHeight),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            currentTop = topY - 1.5.dp.toPx()
                        }
                    }
                }
            }
        }
    }
}

private fun buildSmoothCubicSplinePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val controlX = (p0.x + p1.x) * 0.5f
        path.cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
    }
    return path
}

private fun computeNiceCeiling(rawMax: Long): Long {
    if (rawMax <= 0L) return 10_000_000L
    val padded = (rawMax * 1.15).toLong().coerceAtLeast(1_000_000L)
    val unit = when {
        padded >= 100_000_000L -> 20_000_000L
        padded >= 25_000_000L -> 5_000_000L
        padded >= 5_000_000L -> 1_000_000L
        else -> 500_000L
    }
    return ((padded + unit - 1) / unit) * unit
}

@Composable
private fun ActiveMonthInspectorBanner(
    point: MonthlyExpenseTrendPoint,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    milestoneColor: Color,
    loanDueColor: Color,
    checkColor: Color
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_trend_active_month_inspector")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = ext.positive,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = point.fullMonthYearFa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (point.isCurrentMonth) {
                        TarazinoStatusPill(
                            text = "ماه جاری",
                            accentColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                point.monthOverMonthDeltaPercent?.let { delta ->
                    val deltaColor = when {
                        delta > 0 -> ext.danger
                        delta < 0 -> ext.positive
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val sign = if (delta > 0) "+" else if (delta < 0) "-" else ""
                    Text(
                        text = "$sign${PersianCurrencyEngine.toPersianDigits(abs(delta).toString())}٪ نسبت به ماه قبل",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = deltaColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (privacyMasked) {
                        "••••••"
                    } else {
                        PersianCurrencyEngine.formatAmount(point.selectedAmountToman, currencyUnit)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = ext.positive,
                    modifier = Modifier.testTag("expense_trend_inspector_amount")
                )
                val countFa = PersianCurrencyEngine.toPersianDigits(point.totalEventCount.toString())
                val doneFa = PersianCurrencyEngine.toPersianDigits(point.completedCount.toString())
                Text(
                    text = "$doneFa از $countFa رویداد تکمیل‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InspectorMiniMetric(
                    label = "نقاط عطف",
                    value = formatCompactPersianToman(point.milestoneAmountToman, privacyMasked),
                    dotColor = milestoneColor,
                    modifier = Modifier.weight(1f)
                )
                InspectorMiniMetric(
                    label = "سررسید وام",
                    value = formatCompactPersianToman(point.loanDueAmountToman, privacyMasked),
                    dotColor = loanDueColor,
                    modifier = Modifier.weight(1f)
                )
                InspectorMiniMetric(
                    label = "چک صیادی",
                    value = formatCompactPersianToman(point.checkAmountToman, privacyMasked),
                    dotColor = checkColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun InspectorMiniMetric(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChartModeToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) accentColor.copy(alpha = 0.6f) else Color.Transparent),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TrendLegendItem(label: String, color: Color) {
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
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TrendKpiBox(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyExpenseTrendState(
    filter: ExpenseTrendSeriesFilter,
    onAddMilestoneClick: (() -> Unit)?
) {
    val ext = LocalTarazinoColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Insights,
            contentDescription = "بدون داده برای نمودار روند",
            tint = ext.positive.copy(alpha = 0.72f),
            modifier = Modifier.size(38.dp)
        )
        Text(
            text = if (filter == ExpenseTrendSeriesFilter.PAYMENT_MILESTONES) {
                "هنوز نقطه عطف پرداختی در پایگاه‌داده ثبت نشده است."
            } else {
                "داده‌ای برای ترسیم روند هزینه‌های ماهانه ثبت نشده است."
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = "با افزودن سررسید وام یا نقطه عطف پرداخت در تقویم رویدادها، روند ماهانه به صورت خودکار ترسیم می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onAddMilestoneClick != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddMilestoneClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("expense_trend_empty_add_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ثبت نقطه عطف پرداخت",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
