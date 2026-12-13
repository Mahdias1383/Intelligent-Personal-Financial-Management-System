package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.DebtCategoryPieChartEngine
import com.example.domain.DebtCategoryPieSlice
import com.example.domain.DebtPieGroupingMode
import com.example.domain.DebtPieMetricMode
import com.example.domain.DebtPieVisualStyle
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Dynamic Category-Wise Debt & Installment Distribution Pie Chart (Recharts-inspired interactive
 * Pie/Donut visualization built natively in Jetpack Compose Canvas).
 *
 * Features:
 * - 4 dynamic metrics: Remaining Debt, Current Month Installments, Total Payable, Paid So Far.
 * - 2 grouping axes: Custom Loan Categories (Mortgage, Personal Loan, Credit Card, etc.) & Counterparty Type.
 * - Dual Recharts geometry styles: Interactive Donut Ring vs Exploded Full Pie Chart.
 * - Tap-to-explode slice hit-testing with floating Recharts-style tooltip card & drill-down.
 * - Interactive legend filtering to toggle individual categories on/off in real time.
 */
@Composable
fun DebtCategoryDistributionPieChartCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenObligationInTree: ((ObligationEntity, EntityCategory?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    var metricMode by remember { mutableStateOf(DebtPieMetricMode.REMAINING_DEBT) }
    var groupingMode by remember { mutableStateOf(DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY) }
    var visualStyle by remember { mutableStateOf(DebtPieVisualStyle.DONUT) }
    var hiddenKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSliceKey by remember { mutableStateOf<String?>(null) }
    var showFullScreenModal by remember { mutableStateOf(false) }

    val report = remember(
        obligations,
        installments,
        counterparties,
        loanCategories,
        metricMode,
        groupingMode,
        hiddenKeys
    ) {
        DebtCategoryPieChartEngine.buildReport(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories,
            metricMode = metricMode,
            groupingMode = groupingMode,
            hiddenCategoryKeys = hiddenKeys
        )
    }

    val activeSlice = remember(report.activeSlices, selectedSliceKey) {
        report.activeSlices.firstOrNull { it.key == selectedSliceKey }
    }

    val obligationById = remember(obligations) { obligations.associateBy { it.id } }
    val counterpartyById = remember(counterparties) { counterparties.associateBy { it.id } }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = (activeSlice?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary)
            .copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_category_pie_chart_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 1. Header + Full-screen Studio Expand Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (visualStyle == DebtPieVisualStyle.FULL_PIE) {
                                    Icons.Default.PieChart
                                } else {
                                    Icons.Default.DonutLarge
                                },
                                contentDescription = "نمودار دایره‌ای توزیع بدهی و اقساط",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "توزیع دسته‌ای بدهی و اقساط",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "نمودار دایره‌ای پویا • لمس هر بخش برای تحلیل جزئیات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { showFullScreenModal = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debt_pie_open_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "نمای کامل نمودار توزیع بدهی",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2. Metric Selector Chips (Remaining Debt / This Month / Total Payable / Paid)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DebtPieMetricMode.entries.forEach { mode ->
                    val selected = metricMode == mode
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                metricMode = mode
                                selectedSliceKey = null
                            }
                            .testTag("debt_pie_metric_${mode.id}")
                    ) {
                        Text(
                            text = mode.labelFa,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 3. Grouping Mode & Visual Style Switcher Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    DebtPieGroupingMode.entries.forEach { gMode ->
                        val isSelected = groupingMode == gMode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    groupingMode = gMode
                                    hiddenKeys = emptySet()
                                    selectedSliceKey = null
                                }
                                .testTag("debt_pie_group_${gMode.id}")
                        ) {
                            Text(
                                text = gMode.labelFa,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Visual Style Toggle (Donut vs Full Pie)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            visualStyle = if (visualStyle == DebtPieVisualStyle.DONUT) {
                                DebtPieVisualStyle.FULL_PIE
                            } else {
                                DebtPieVisualStyle.DONUT
                            }
                        }
                        .testTag("debt_pie_style_toggle_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (visualStyle == DebtPieVisualStyle.DONUT) {
                                Icons.Default.DonutLarge
                            } else {
                                Icons.Default.PieChart
                            },
                            contentDescription = "تغییر سبک نمودار",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (visualStyle == DebtPieVisualStyle.DONUT) "حلقه" else "دایره",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 4. Interactive Recharts-Style Pie/Donut Canvas + Center KPI
            if (report.activeSlices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = report.concentrationHeadlineFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (hiddenKeys.isNotEmpty()) {
                            TextButton(onClick = { hiddenKeys = emptySet() }) {
                                Text("بازگردانی دسته‌های پنهان‌شده")
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    InteractiveDebtDistributionPieCanvas(
                        slices = report.activeSlices,
                        selectedSliceKey = activeSlice?.key,
                        visualStyle = visualStyle,
                        centerTitle = activeSlice?.labelFa ?: report.metricMode.centerSubtitleFa,
                        centerAmount = formatPieCurrency(
                            amountToman = activeSlice?.metricAmountToman ?: report.totalVisibleAmountToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        ),
                        centerBadge = activeSlice?.let { "${it.sharePercent}٪ سهم" }
                            ?: "${report.totalObligationsCount} پرونده فعال",
                        centerAccent = activeSlice?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary,
                        chartSize = 212.dp,
                        onSelectSlice = { tappedKey ->
                            selectedSliceKey = if (tappedKey == selectedSliceKey) null else tappedKey
                        }
                    )
                }

                // Concentration Insight Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.concentrationHeadlineFa,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                // 5. Floating Recharts-Style Selected Slice Tooltip Card
                AnimatedVisibility(visible = activeSlice != null) {
                    activeSlice?.let { slice ->
                        DebtPieSliceTooltipCard(
                            slice = slice,
                            metricMode = report.metricMode,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onInspectTopObligation = onOpenObligationInTree?.let { openFn ->
                                slice.topObligations.firstOrNull()?.let { topOb ->
                                    obligationById[topOb.obligationId]?.let { entity ->
                                        {
                                            openFn(entity, counterpartyById[entity.counterpartyId]?.categoryEnum)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // 6. Interactive Legend Rows (Click row to highlight, click eye icon to filter/toggle slice)
            if (report.allLegendSlices.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "راهنمای تعاملی دسته‌ها (${report.activeSlices.size}/${report.allLegendSlices.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hiddenKeys.isNotEmpty()) {
                        Text(
                            text = "نمایش همه",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { hiddenKeys = emptySet() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.allLegendSlices.forEach { slice ->
                        DebtPieLegendRow(
                            slice = slice,
                            isSelected = slice.key == activeSlice?.key,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onSelect = {
                                if (!slice.isVisibleInChart) {
                                    hiddenKeys = hiddenKeys - slice.key
                                    selectedSliceKey = slice.key
                                } else {
                                    selectedSliceKey = if (selectedSliceKey == slice.key) null else slice.key
                                }
                            },
                            onToggleVisibility = {
                                hiddenKeys = if (slice.key in hiddenKeys) {
                                    hiddenKeys - slice.key
                                } else {
                                    if (selectedSliceKey == slice.key) selectedSliceKey = null
                                    hiddenKeys + slice.key
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFullScreenModal) {
        DebtCategoryDistributionPieChartDialog(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories,
            initialMetricMode = metricMode,
            initialGroupingMode = groupingMode,
            initialVisualStyle = visualStyle,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onOpenObligationInTree = onOpenObligationInTree,
            onDismiss = { showFullScreenModal = false }
        )
    }
}

@Composable
internal fun InteractiveDebtDistributionPieCanvas(
    slices: List<DebtCategoryPieSlice>,
    selectedSliceKey: String?,
    visualStyle: DebtPieVisualStyle,
    centerTitle: String,
    centerAmount: String,
    centerBadge: String,
    centerAccent: Color,
    chartSize: Dp = 212.dp,
    onSelectSlice: (String?) -> Unit
) {
    val sweepProgress = remember { Animatable(0f) }
    LaunchedEffect(slices, visualStyle) {
        sweepProgress.snapTo(0.12f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 210f)
        )
    }

    val selectedExplodeFactor by animateFloatAsState(
        targetValue = if (selectedSliceKey != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "pie_slice_explode"
    )
    val surfaceBg = MaterialTheme.colorScheme.surface

    Box(
        modifier = Modifier.size(chartSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(chartSize)
                .pointerInput(slices, visualStyle) {
                    detectTapGestures { offset ->
                        val minDim = min(size.width.toFloat(), size.height.toFloat())
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val outerR = minDim * 0.46f
                        val innerR = if (visualStyle == DebtPieVisualStyle.DONUT) minDim * 0.25f else 0f
                        val hit = DebtCategoryPieChartEngine.hitTestSlice(
                            slices = slices,
                            tapX = offset.x,
                            tapY = offset.y,
                            centerX = centerX,
                            centerY = centerY,
                            innerRadiusPx = innerR,
                            outerRadiusPx = outerR
                        )
                        onSelectSlice(hit?.key)
                    }
                }
                .testTag("debt_pie_interactive_canvas")
        ) {
            val minDim = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val progress = sweepProgress.value

            if (visualStyle == DebtPieVisualStyle.DONUT) {
                val baseStroke = minDim * 0.165f
                val selectedStroke = minDim * 0.195f
                val ringRadius = (minDim * 0.42f) - (baseStroke / 2f)

                slices.forEach { slice ->
                    val isSelected = slice.key == selectedSliceKey
                    val dimmed = selectedSliceKey != null && !isSelected
                    val sliceColor = Color(slice.colorHex).copy(alpha = if (dimmed) 0.34f else 1f)
                    val gapDeg = if (slices.size > 1) 2.2f else 0f
                    val animatedSweep = (slice.sweepAngleDeg * progress - gapDeg).coerceAtLeast(0.6f)
                    val startDeg = slice.startAngleDeg + (gapDeg / 2f)

                    val midRad = slice.midAngleDeg * (PI / 180.0)
                    val shiftPx = if (isSelected) 7.dp.toPx() * selectedExplodeFactor else 0f
                    val shiftedCenter = Offset(
                        x = center.x + (cos(midRad) * shiftPx).toFloat(),
                        y = center.y + (sin(midRad) * shiftPx).toFloat()
                    )

                    val strokeWidth = if (isSelected) {
                        baseStroke + (selectedStroke - baseStroke) * selectedExplodeFactor
                    } else {
                        baseStroke
                    }
                    val arcTopLeft = Offset(shiftedCenter.x - ringRadius, shiftedCenter.y - ringRadius)
                    val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

                    if (isSelected) {
                        drawArc(
                            color = Color(slice.colorHex).copy(alpha = 0.22f * selectedExplodeFactor),
                            startAngle = startDeg,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth + 8.dp.toPx(), cap = StrokeCap.Butt)
                        )
                    }

                    drawArc(
                        color = sliceColor,
                        startAngle = startDeg,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
            } else {
                // Exploded Full Pie Chart Mode
                val pieRadius = minDim * 0.42f
                slices.forEach { slice ->
                    val isSelected = slice.key == selectedSliceKey
                    val dimmed = selectedSliceKey != null && !isSelected
                    val sliceColor = Color(slice.colorHex).copy(alpha = if (dimmed) 0.36f else 1f)
                    val animatedSweep = (slice.sweepAngleDeg * progress).coerceAtLeast(0.8f)

                    val midRad = slice.midAngleDeg * (PI / 180.0)
                    val shiftPx = if (isSelected) 10.dp.toPx() * selectedExplodeFactor else 0f
                    val shiftedCenter = Offset(
                        x = center.x + (cos(midRad) * shiftPx).toFloat(),
                        y = center.y + (sin(midRad) * shiftPx).toFloat()
                    )
                    val topLeft = Offset(shiftedCenter.x - pieRadius, shiftedCenter.y - pieRadius)
                    val pieSize = Size(pieRadius * 2f, pieRadius * 2f)

                    drawArc(
                        color = sliceColor,
                        startAngle = slice.startAngleDeg,
                        sweepAngle = animatedSweep,
                        useCenter = true,
                        topLeft = topLeft,
                        size = pieSize
                    )
                    if (slices.size > 1) {
                        drawArc(
                            color = surfaceBg,
                            startAngle = slice.startAngleDeg,
                            sweepAngle = animatedSweep,
                            useCenter = true,
                            topLeft = topLeft,
                            size = pieSize,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }

        // Center KPI readout (shown inside Donut hole)
        if (visualStyle == DebtPieVisualStyle.DONUT) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .width(chartSize * 0.50f)
                    .clickable { onSelectSlice(null) }
            ) {
                Text(
                    text = centerTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                TarazinoAutoSizeText(
                    text = centerAmount,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    minFontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = centerAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = centerBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = centerAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun DebtPieSliceTooltipCard(
    slice: DebtCategoryPieSlice,
    metricMode: DebtPieMetricMode,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onInspectTopObligation: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    val sliceColor = Color(slice.colorHex)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sliceColor.copy(alpha = 0.10f),
        border = BorderStroke(1.2.dp, sliceColor.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_pie_slice_tooltip")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(sliceColor)
                    )
                    Text(
                        text = slice.labelFa,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TarazinoStatusPill(
                    text = "${slice.sharePercent}٪ سهم",
                    accentColor = sliceColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = metricMode.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatPieCurrency(slice.metricAmountToman, currencyUnit, privacyMasked),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                        color = sliceColor
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${slice.obligationsCount} پرونده • ${slice.unpaidInstallmentsCount} قسط مانده",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (slice.overdueInstallmentsCount > 0) {
                        Text(
                            text = "${slice.overdueInstallmentsCount} قسط معوقه (${formatPieCurrency(slice.overdueAmountToman, currencyUnit, privacyMasked)})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.danger
                        )
                    } else {
                        Text(
                            text = "پیشرفت تسویه: ${slice.settlementProgressPercent}٪",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.positive
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (slice.settlementProgressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = sliceColor,
                trackColor = sliceColor.copy(alpha = 0.18f)
            )

            val topOb = slice.topObligations.firstOrNull()
            if (topOb != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "بزرگ‌ترین پرونده: ${topOb.title} (${topOb.counterpartyName})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onInspectTopObligation != null) {
                        Text(
                            text = "مشاهده ←",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onInspectTopObligation)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DebtPieLegendRow(
    slice: DebtCategoryPieSlice,
    isSelected: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit
) {
    val sliceColor = Color(slice.colorHex)
    val rowAlpha = if (slice.isVisibleInChart) 1f else 0.45f

    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (isSelected) sliceColor.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(
            width = if (isSelected) 1.2.dp else 0.8.dp,
            color = if (isSelected) sliceColor.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onSelect)
            .testTag("debt_pie_legend_${slice.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(sliceColor.copy(alpha = rowAlpha))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = slice.labelFa,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${slice.obligationsCount} وام • ${slice.unpaidInstallmentsCount} قسط مانده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = rowAlpha)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formatPieCurrency(slice.metricAmountToman, currencyUnit, privacyMasked),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha)
                )
                Text(
                    text = if (slice.isVisibleInChart) "${slice.sharePercent}٪" else "مخفی",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = sliceColor.copy(alpha = rowAlpha)
                )
            }

            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("debt_pie_toggle_vis_${slice.key}")
            ) {
                Icon(
                    imageVector = if (slice.isVisibleInChart) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (slice.isVisibleInChart) "مخفی کردن دسته از نمودار" else "نمایش دسته در نمودار",
                    tint = if (slice.isVisibleInChart) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun formatPieCurrency(
    amountToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
): String {
    return PersianCurrencyEngine.formatAmount(
        amountToman = amountToman,
        unit = currencyUnit,
        includeUnit = true,
        privacyMasked = privacyMasked
    )
}
