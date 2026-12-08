package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.LedgerSubRecordEntity
import com.example.data.NetWorthSnapshotEntity
import com.example.data.ObligationEntity
import com.example.data.SavingsGoalEntity
import com.example.domain.NetWorthHistoryReport
import com.example.domain.NetWorthMonthlyPoint
import com.example.domain.NetWorthTimeRange
import com.example.domain.NetWorthTrackerEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class NetWorthChartVisualMode(val labelFa: String) {
    COMPOSED_AREA("مساحتی-خطی"),
    GROUPED_BARS("ستونی مقایسه‌ای")
}

@Composable
fun NetWorthTrackerChartCard(
    snapshots: List<NetWorthSnapshotEntity>,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    subRecords: List<LedgerSubRecordEntity>,
    savingsGoals: List<SavingsGoalEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveSnapshot: (
        yearMonthJalali: String,
        cashAndBankToman: Long,
        investmentsAndGoldToman: Long,
        propertyAndOtherAssetsToman: Long,
        extraLiabilitiesToman: Long,
        note: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    var selectedRange by remember { mutableStateOf(NetWorthTimeRange.SIX_MONTHS) }
    var visualMode by remember { mutableStateOf(NetWorthChartVisualMode.COMPOSED_AREA) }
    var showAssets by remember { mutableStateOf(true) }
    var showLiabilities by remember { mutableStateOf(true) }
    var showNetWorth by remember { mutableStateOf(true) }
    var showSnapshotDialog by remember { mutableStateOf(false) }

    val report = remember(snapshots, obligations, installments, subRecords, savingsGoals, selectedRange) {
        NetWorthTrackerEngine.buildHistoricalReport(
            snapshots = snapshots,
            obligations = obligations,
            installments = installments,
            subRecords = subRecords,
            savingsGoals = savingsGoals,
            range = selectedRange
        )
    }

    var selectedIndex by remember(report.points.size, selectedRange) {
        mutableIntStateOf((report.points.size - 1).coerceAtLeast(0))
    }
    LaunchedEffect(report.points.size) {
        if (selectedIndex !in report.points.indices) {
            selectedIndex = (report.points.size - 1).coerceAtLeast(0)
        }
    }

    val activePoint = report.points.getOrNull(selectedIndex) ?: report.points.lastOrNull()
    val assetsColor = ext.positive
    val liabilitiesColor = ext.danger
    val netWorthColor = MaterialTheme.colorScheme.primary

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("net_worth_tracker_chart_card"),
        accentBorderColor = netWorthColor.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header + Log Monthly Snapshot Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = netWorthColor,
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ردیاب پویا خالص دارایی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "دارایی در برابر بدهی در طول زمان (تاریخچه Room)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = netWorthColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSnapshotDialog = true }
                        .testTag("net_worth_log_snapshot_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "ثبت دارایی ماهانه",
                            tint = netWorthColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ثبت دارایی",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = netWorthColor
                        )
                    }
                }
            }

            // 2. Hero Net Worth KPI + Assets vs Liabilities Cards
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "خالص دارایی فعلی (دارایی − بدهی)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatSignedMoneyFa(report.latestNetWorthToman, currencyUnit, privacyMasked),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (report.latestNetWorthToman >= 0L) assetsColor else liabilitiesColor,
                                modifier = Modifier.testTag("net_worth_hero_value")
                            )
                        }
                        val positiveTrend = report.periodNetWorthChangeToman >= 0L
                        val trendTint = if (positiveTrend) assetsColor else liabilitiesColor
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = trendTint.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (positiveTrend) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = trendTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = NetWorthTrackerEngine.formatSignedChangePercentFa(report.periodNetWorthChangePercent),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = trendTint
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NetWorthKpiSubTile(
                            title = "کل دارایی‌ها",
                            amountText = formatMoneyFa(report.latestAssetsToman, currencyUnit, privacyMasked),
                            caption = "ثبت دستی + پس‌انداز + طلب",
                            accent = assetsColor,
                            modifier = Modifier.weight(1f)
                        )
                        NetWorthKpiSubTile(
                            title = "کل بدهی‌ها",
                            amountText = formatMoneyFa(report.latestLiabilitiesToman, currencyUnit, privacyMasked),
                            caption = "نسبت بدهی: ${PersianCurrencyEngine.toPersianDigits(report.debtToAssetRatioPercent.toString())}٪",
                            accent = liabilitiesColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Time Range + Recharts Mode Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NetWorthTimeRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.labelFa, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("net_worth_range_${range.name.lowercase()}")
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilterChip(
                    selected = visualMode == NetWorthChartVisualMode.COMPOSED_AREA,
                    onClick = { visualMode = NetWorthChartVisualMode.COMPOSED_AREA },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(NetWorthChartVisualMode.COMPOSED_AREA.labelFa, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("net_worth_mode_area_chip")
                )
                FilterChip(
                    selected = visualMode == NetWorthChartVisualMode.GROUPED_BARS,
                    onClick = { visualMode = NetWorthChartVisualMode.GROUPED_BARS },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(NetWorthChartVisualMode.GROUPED_BARS.labelFa, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("net_worth_mode_bar_chip")
                )
            }

            // 4. Interactive Series Legend Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeriesLegendPill(
                    label = "دارایی‌ها",
                    color = assetsColor,
                    active = showAssets,
                    onClick = { showAssets = !showAssets },
                    tag = "net_worth_legend_assets",
                    modifier = Modifier.weight(1f)
                )
                SeriesLegendPill(
                    label = "بدهی‌ها",
                    color = liabilitiesColor,
                    active = showLiabilities,
                    onClick = { showLiabilities = !showLiabilities },
                    tag = "net_worth_legend_liabilities",
                    modifier = Modifier.weight(1f)
                )
                SeriesLegendPill(
                    label = "خالص دارایی",
                    color = netWorthColor,
                    active = showNetWorth,
                    onClick = { showNetWorth = !showNetWorth },
                    tag = "net_worth_legend_net",
                    modifier = Modifier.weight(1f)
                )
            }

            // 5. Dynamic Scrubbable Month Tooltip
            if (activePoint != null) {
                NetWorthSelectedMonthTooltip(
                    point = activePoint,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    assetsColor = assetsColor,
                    liabilitiesColor = liabilitiesColor,
                    netWorthColor = netWorthColor
                )
            }

            // 6. Interactive Multi-Series Chart Canvas + Jalali X-Axis
            if (report.points.isNotEmpty()) {
                NetWorthDynamicCanvas(
                    report = report,
                    selectedIndex = selectedIndex,
                    visualMode = visualMode,
                    showAssets = showAssets,
                    showLiabilities = showLiabilities,
                    showNetWorth = showNetWorth,
                    assetsColor = assetsColor,
                    liabilitiesColor = liabilitiesColor,
                    netWorthColor = netWorthColor,
                    privacyMasked = privacyMasked,
                    onSelectIndex = { idx -> selectedIndex = idx }
                )
            }

            Text(
                text = "برای مشاهده جزئیات دقیق هر ماه روی نمودار لمس یا به چپ و راست بکشید.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showSnapshotDialog) {
        NetWorthSnapshotEditorDialog(
            existingSnapshots = snapshots,
            currencyUnit = currencyUnit,
            onDismiss = { showSnapshotDialog = false },
            onSave = { ym, cash, inv, prop, extraLiab, note ->
                onSaveSnapshot(ym, cash, inv, prop, extraLiab, note)
                showSnapshotDialog = false
            }
        )
    }
}

@Composable
private fun NetWorthKpiSubTile(
    title: String,
    amountText: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.09f),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SeriesLegendPill(
    label: String,
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val bg = if (active) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    val borderColor = if (active) color.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) color else MaterialTheme.colorScheme.outline)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NetWorthSelectedMonthTooltip(
    point: NetWorthMonthlyPoint,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    assetsColor: Color,
    liabilitiesColor: Color,
    netWorthColor: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .testTag("net_worth_active_tooltip")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = point.fullMonthYearLabelFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (point.hasExplicitSnapshot) "ثبت دستی دارایی" else "بازسازی خودکار Room",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (point.hasExplicitSnapshot) netWorthColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TooltipMetricCell("دارایی", formatMoneyFa(point.totalAssetsToman, currencyUnit, privacyMasked), assetsColor)
                TooltipMetricCell("بدهی", formatMoneyFa(point.totalLiabilitiesToman, currencyUnit, privacyMasked), liabilitiesColor)
                TooltipMetricCell("خالص", formatSignedMoneyFa(point.netWorthToman, currencyUnit, privacyMasked), netWorthColor)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            val momStr = formatSignedMoneyFa(point.momNetWorthDeltaToman, currencyUnit, privacyMasked)
            val assetsDetail = "دستی: ${compactShort(point.manualAssetsToman, privacyMasked)} • پس‌انداز: ${compactShort(point.savingsGoalsAssetToman, privacyMasked)} • طلب: ${compactShort(point.receivablesAssetToman, privacyMasked)}"
            Text(
                text = "تغییر ماهانه: $momStr  |  $assetsDetail",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TooltipMetricCell(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NetWorthDynamicCanvas(
    report: NetWorthHistoryReport,
    selectedIndex: Int,
    visualMode: NetWorthChartVisualMode,
    showAssets: Boolean,
    showLiabilities: Boolean,
    showNetWorth: Boolean,
    assetsColor: Color,
    liabilitiesColor: Color,
    netWorthColor: Color,
    privacyMasked: Boolean,
    onSelectIndex: (Int) -> Unit
) {
    val points = report.points
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val crosshairColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    val surfaceBg = MaterialTheme.colorScheme.surface

    val maxVal = report.chartMaxValueToman.coerceAtLeast(1L).toFloat()
    val minVal = report.chartMinValueToman.coerceAtMost(0L).toFloat()
    val span = (maxVal - minVal).coerceAtLeast(1f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Y-axis top / zero / bottom labels header strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "سقف نمودار: ${compactShort(report.chartMaxValueToman, privacyMasked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (report.chartMinValueToman < 0L) {
                Text(
                    text = "کف: ${compactShort(report.chartMinValueToman, privacyMasked)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = liabilitiesColor
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f))
                .pointerInput(points.size) {
                    detectTapGestures { offset ->
                        onSelectIndex(resolveNearestIndex(offset.x, size.width.toFloat(), points.size))
                    }
                }
                .pointerInput(points.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSelectIndex(resolveNearestIndex(change.position.x, size.width.toFloat(), points.size))
                    }
                }
                .testTag("net_worth_chart_canvas")
        ) {
            val padH = 18.dp.toPx()
            val padTop = 16.dp.toPx()
            val padBottom = 16.dp.toPx()
            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            fun xFor(idx: Int): Float {
                return if (points.size <= 1) padH + usableW / 2f
                else padH + (idx.toFloat() / (points.size - 1).toFloat()) * usableW
            }

            fun yFor(valueToman: Long): Float {
                val normalized = ((valueToman.toFloat() - minVal) / span).coerceIn(0f, 1f)
                return padTop + (1f - normalized) * usableH
            }

            val yZero = yFor(0L)

            // Horizontal Gridlines
            for (step in 0..3) {
                val gy = padTop + (step / 3f) * usableH
                drawLine(
                    color = gridColor,
                    start = Offset(padH, gy),
                    end = Offset(size.width - padH, gy),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Dashed zero baseline when negative net worth exists
            if (minVal < 0f) {
                drawLine(
                    color = zeroLineColor,
                    start = Offset(padH, yZero),
                    end = Offset(size.width - padH, yZero),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            if (visualMode == NetWorthChartVisualMode.COMPOSED_AREA) {
                if (showAssets) {
                    drawAreaSeries(points.mapIndexed { i, p -> Offset(xFor(i), yFor(p.totalAssetsToman)) }, yZero, assetsColor)
                }
                if (showLiabilities) {
                    drawAreaSeries(points.mapIndexed { i, p -> Offset(xFor(i), yFor(p.totalLiabilitiesToman)) }, yZero, liabilitiesColor)
                }
            } else {
                val groupSlot = usableW / points.size.coerceAtLeast(1)
                val barW = (groupSlot * 0.28f).coerceIn(6.dp.toPx(), 18.dp.toPx())
                points.forEachIndexed { i, pt ->
                    val cx = xFor(i)
                    if (showAssets) {
                        val topY = yFor(pt.totalAssetsToman)
                        val h = (yZero - topY).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = assetsColor.copy(alpha = if (i == selectedIndex) 0.95f else 0.65f),
                            topLeft = Offset(cx - barW - 2.dp.toPx(), topY),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (showLiabilities) {
                        val topY = yFor(pt.totalLiabilitiesToman)
                        val h = (yZero - topY).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = liabilitiesColor.copy(alpha = if (i == selectedIndex) 0.95f else 0.65f),
                            topLeft = Offset(cx + 2.dp.toPx(), topY),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            // Net Worth Overlay Line
            if (showNetWorth) {
                val nwOffsets = points.mapIndexed { i, p -> Offset(xFor(i), yFor(p.netWorthToman)) }
                if (nwOffsets.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(nwOffsets.first().x, nwOffsets.first().y)
                        for (i in 1 until nwOffsets.size) lineTo(nwOffsets[i].x, nwOffsets[i].y)
                    }
                    drawPath(
                        path = linePath,
                        color = netWorthColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                nwOffsets.forEachIndexed { idx, pt ->
                    val active = idx == selectedIndex
                    drawCircle(
                        color = if (active) netWorthColor.copy(alpha = 0.25f) else Color.Transparent,
                        radius = if (active) 10.dp.toPx() else 0f,
                        center = pt
                    )
                    drawCircle(color = surfaceBg, radius = if (active) 5.5.dp.toPx() else 3.5.dp.toPx(), center = pt)
                    drawCircle(color = netWorthColor, radius = if (active) 3.8.dp.toPx() else 2.2.dp.toPx(), center = pt)
                }
            }

            // Active Vertical Crosshair
            if (selectedIndex in points.indices) {
                val activeX = xFor(selectedIndex)
                drawLine(
                    color = crosshairColor,
                    start = Offset(activeX, padTop),
                    end = Offset(activeX, size.height - padBottom),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            }
        }

        // X-Axis Persian Jalali Month Labels
        val labelStep = if (points.size > 8) 2 else 1
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEachIndexed { idx, pt ->
                val showLabel = (idx % labelStep == 0) || idx == points.lastIndex || idx == selectedIndex
                Text(
                    text = if (showLabel) pt.shortMonthLabelFa else "",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIndex) netWorthColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAreaSeries(
    offsets: List<Offset>,
    baselineY: Float,
    color: Color
) {
    if (offsets.isEmpty()) return
    if (offsets.size == 1) {
        drawCircle(color = color, radius = 4.dp.toPx(), center = offsets.first())
        return
    }
    val strokePath = Path().apply {
        moveTo(offsets.first().x, offsets.first().y)
        for (i in 1 until offsets.size) lineTo(offsets[i].x, offsets[i].y)
    }
    val fillPath = Path().apply {
        addPath(strokePath)
        lineTo(offsets.last().x, baselineY)
        lineTo(offsets.first().x, baselineY)
        close()
    }
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.02f))
        )
    )
    drawPath(
        path = strokePath,
        color = color,
        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun resolveNearestIndex(touchX: Float, totalWidth: Float, count: Int): Int {
    if (count <= 1) return 0
    val ratio = (touchX / totalWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

@Composable
private fun NetWorthSnapshotEditorDialog(
    existingSnapshots: List<NetWorthSnapshotEntity>,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (
        yearMonthJalali: String,
        cashAndBankToman: Long,
        investmentsAndGoldToman: Long,
        propertyAndOtherAssetsToman: Long,
        extraLiabilitiesToman: Long,
        note: String
    ) -> Unit
) {
    val todayParsed = remember { JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali()) }
    val monthOptions = remember(todayParsed) {
        (0..3).map { back ->
            val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(todayParsed.year, todayParsed.month, -back)
            JalaliCalendarEngine.formatMonthPrefix(y, m) to JalaliCalendarEngine.formatJalaliMonthYear(y, m)
        }
    }
    var selectedYm by remember { mutableStateOf(monthOptions.first().first) }
    val existingForSelected = remember(existingSnapshots, selectedYm) {
        existingSnapshots.firstOrNull { it.yearMonthJalali == selectedYm }
    }

    var cashToman by remember(selectedYm, existingForSelected) { mutableLongStateOf(existingForSelected?.cashAndBankToman ?: 0L) }
    var investToman by remember(selectedYm, existingForSelected) { mutableLongStateOf(existingForSelected?.investmentsAndGoldToman ?: 0L) }
    var propertyToman by remember(selectedYm, existingForSelected) { mutableLongStateOf(existingForSelected?.propertyAndOtherAssetsToman ?: 0L) }
    var extraLiabToman by remember(selectedYm, existingForSelected) { mutableLongStateOf(existingForSelected?.extraLiabilitiesToman ?: 0L) }
    var note by remember(selectedYm, existingForSelected) { mutableStateOf(existingForSelected?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت موجودی دارایی ماهانه", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "بدهی‌های اقساطی، اهداف پس‌انداز و طلب‌ها به صورت خودکار از Room محاسبه می‌شوند. در اینجا دارایی‌های نقدی، طلا/سرمایه‌گذاری و سایر دارایی‌ها را ثبت کنید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    monthOptions.forEach { (ym, label) ->
                        FilterChip(
                            selected = selectedYm == ym,
                            onClick = { selectedYm = ym },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                MoneyInputField(
                    labelFa = "نقدینگی و حساب بانکی",
                    amountToman = cashToman,
                    onAmountChange = { cashToman = it },
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    testTagName = "net_worth_cash_input"
                )
                MoneyInputField(
                    labelFa = "طلا، ارز، سهام و سرمایه‌گذاری",
                    amountToman = investToman,
                    onAmountChange = { investToman = it },
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    testTagName = "net_worth_invest_input"
                )
                MoneyInputField(
                    labelFa = "ملک، خودرو و سایر دارایی‌ها",
                    amountToman = propertyToman,
                    onAmountChange = { propertyToman = it },
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    testTagName = "net_worth_property_input"
                )
                MoneyInputField(
                    labelFa = "سایر بدهی‌های خارج از اقساط (اختیاری)",
                    amountToman = extraLiabToman,
                    onAmountChange = { extraLiabToman = it },
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    testTagName = "net_worth_extra_liab_input"
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("یادداشت ماهانه (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedYm, cashToman, investToman, propertyToman, extraLiabToman, note) },
                modifier = Modifier.testTag("net_worth_snapshot_save_btn")
            ) {
                Text("ذخیره در تاریخچه Room")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun formatMoneyFa(amountToman: Long, unit: CurrencyUnit, masked: Boolean): String {
    if (masked) return "••••••"
    return PersianCurrencyEngine.formatAmount(amountToman.coerceAtLeast(0L), unit)
}

private fun formatSignedMoneyFa(amountToman: Long, unit: CurrencyUnit, masked: Boolean): String {
    if (masked) return "••••••"
    val sign = if (amountToman < 0L) "−" else if (amountToman > 0L) "+" else ""
    return "$sign${PersianCurrencyEngine.formatAmount(abs(amountToman), unit)}"
}

private fun compactShort(amountToman: Long, masked: Boolean): String {
    if (masked) return "•••"
    val sign = if (amountToman < 0L) "−" else ""
    return "$sign${formatCompactPersianToman(abs(amountToman), privacyMasked = false)}"
}
