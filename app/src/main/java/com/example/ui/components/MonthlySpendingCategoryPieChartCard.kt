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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PieChart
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
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.RecurringBillEntity
import com.example.domain.MonthlySpendingCategoryPieChartEngine
import com.example.domain.SpendingCategoryPieSlice
import com.example.domain.SpendingPieScopeMode
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class DynamicPieRenderStyle(val labelFa: String) {
    FILLED_EXPLODING_PIE("نمودار دایره‌ای (Pie)"),
    DONUT_RING("حلقه تفکیکی (Donut)")
}

/**
 * Interactive Dynamic Pie Chart Card that breaks down monthly spending by category
 * (e.g., housing, food, entertainment, transport, utilities, health, shopping) to help
 * users visually identify their biggest expense drivers.
 */
@Composable
fun MonthlySpendingCategoryPieChartCard(
    budgetCategories: List<BudgetCategoryEntity>,
    recurringBills: List<RecurringBillEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    year: Int? = null,
    month: Int? = null,
    onOpenBudgetTracker: (() -> Unit)? = null,
    onCreateStarterCategories: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val todayParsed = remember {
        JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
    }
    val targetYear = year ?: todayParsed.year
    val targetMonth = month ?: todayParsed.month

    var scopeMode by remember { mutableStateOf(SpendingPieScopeMode.COMBINED_TOTAL) }
    var renderStyle by remember { mutableStateOf(DynamicPieRenderStyle.FILLED_EXPLODING_PIE) }
    var selectedCategoryKey by remember { mutableStateOf<BudgetCategoryIconKey?>(null) }

    val report = remember(
        targetYear,
        targetMonth,
        budgetCategories,
        recurringBills,
        scopeMode
    ) {
        MonthlySpendingCategoryPieChartEngine.buildPieChartReport(
            year = targetYear,
            month = targetMonth,
            budgetCategories = budgetCategories,
            recurringBills = recurringBills,
            scopeMode = scopeMode
        )
    }

    val activeSlice: SpendingCategoryPieSlice? = remember(report.slices, selectedCategoryKey) {
        report.slices.firstOrNull { it.iconKey == selectedCategoryKey } ?: report.topExpenseDriver
    }

    val animatedSweepProgress = rememberSpringFloatAnimatable(
        targetValue = if (report.hasSpendingData) 1f else 0f,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val primaryAccent = activeSlice?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = primaryAccent.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_spending_category_pie_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Section Header
            TarazinoSectionHeader(
                title = "نمودار دایره‌ای مخارج ماهانه به تفکیک دسته",
                subtitle = "شناسایی بزرگ‌ترین محرک‌های هزینه در ${report.monthTitleFa} (مسکن، خوراک، تفریح و...)",
                icon = Icons.Default.PieChart,
                accentColor = primaryAccent,
                trailing = if (report.topExpenseDriver != null) {
                    {
                        val topPctFa = PersianCurrencyEngine.toPersianDigits(
                            report.topExpenseDriver.shareOfTotalSpendingPercent.toString()
                        )
                        TarazinoStatusPill(
                            text = "محرک #۱: $topPctFa٪",
                            accentColor = Color(report.topExpenseDriver.colorHex)
                        )
                    }
                } else null
            )

            // 2. Scope Filter Chips + Render Style Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpendingPieScopeMode.entries.forEach { mode ->
                    val selected = scopeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { scopeMode = mode },
                        label = {
                            Text(
                                text = mode.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.18f),
                            selectedLabelColor = primaryAccent
                        ),
                        modifier = Modifier.testTag("spending_pie_scope_${mode.name.lowercase()}")
                    )
                }

                DynamicPieRenderStyle.entries.forEach { style ->
                    val selected = renderStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { renderStyle = style },
                        leadingIcon = {
                            Icon(
                                imageVector = if (style == DynamicPieRenderStyle.FILLED_EXPLODING_PIE) {
                                    Icons.Default.PieChart
                                } else {
                                    Icons.Default.DonutLarge
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = style.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("spending_pie_style_${style.name.lowercase()}")
                    )
                }
            }

            if (!report.hasSpendingData) {
                // Empty state when no spending is logged for the selected scope
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = report.biggestDriversInsightFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (onCreateStarterCategories != null) {
                            OutlinedButton(
                                onClick = onCreateStarterCategories,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("spending_pie_create_starter_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ایجاد دسته‌های پیش‌فرض بودجه",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                // 3. Interactive Dynamic Pie Chart + Selected / Biggest Expense Driver Telemetry Side-by-Side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val separatorColor = MaterialTheme.colorScheme.surface
                    val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(172.dp)
                            .testTag("spending_category_pie_canvas_container")
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(166.dp)
                                .pointerInput(report.slices, renderStyle) {
                                    detectTapGestures { tapOffset ->
                                        if (report.slices.isEmpty()) return@detectTapGestures
                                        val centerX = size.width / 2f
                                        val centerY = size.height / 2f
                                        val dx = tapOffset.x - centerX
                                        val dy = tapOffset.y - centerY
                                        val dist = hypot(dx, dy)
                                        val maxR = minOf(size.width, size.height) / 2f
                                        val minR = if (renderStyle == DynamicPieRenderStyle.DONUT_RING) {
                                            maxR * 0.42f
                                        } else {
                                            0f
                                        }
                                        if (dist < minR || dist > maxR * 1.08f) {
                                            selectedCategoryKey = null
                                            return@detectTapGestures
                                        }

                                        var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        if (angleDeg < -90f) {
                                            angleDeg += 360f
                                        }

                                        val tappedSlice = report.slices.firstOrNull { slice ->
                                            angleDeg >= slice.startAngleDegrees &&
                                                angleDeg <= (slice.startAngleDegrees + slice.sweepAngleDegrees)
                                        }
                                        if (tappedSlice != null) {
                                            selectedCategoryKey = if (selectedCategoryKey == tappedSlice.iconKey) {
                                                null
                                            } else {
                                                tappedSlice.iconKey
                                            }
                                        }
                                    }
                                }
                                .testTag("monthly_spending_category_pie_canvas")
                        ) {
                            val minDim = size.minDimension
                            val center = Offset(size.width / 2f, size.height / 2f)

                            if (renderStyle == DynamicPieRenderStyle.FILLED_EXPLODING_PIE) {
                                val explodeOffsetPx = 7.dp.toPx()
                                val baseRadius = (minDim / 2f) - explodeOffsetPx - 4.dp.toPx()

                                report.slices.forEach { slice ->
                                    val animatedSweep = slice.sweepAngleDegrees * animatedSweepProgress
                                    if (animatedSweep <= 0.2f) return@forEach

                                    val isHighlighted = activeSlice?.iconKey == slice.iconKey
                                    val midAngleRad = ((slice.startAngleDegrees + animatedSweep / 2f) * PI / 180.0)
                                    val shiftX = if (isHighlighted && report.slices.size > 1) {
                                        (cos(midAngleRad) * explodeOffsetPx).toFloat()
                                    } else {
                                        0f
                                    }
                                    val shiftY = if (isHighlighted && report.slices.size > 1) {
                                        (sin(midAngleRad) * explodeOffsetPx).toFloat()
                                    } else {
                                        0f
                                    }

                                    val wedgeTopLeft = Offset(
                                        center.x - baseRadius + shiftX,
                                        center.y - baseRadius + shiftY
                                    )
                                    val wedgeSize = Size(baseRadius * 2f, baseRadius * 2f)
                                    val sliceColor = Color(slice.colorHex)

                                    // Filled Pie Wedge
                                    drawArc(
                                        color = if (selectedCategoryKey == null || isHighlighted) {
                                            sliceColor
                                        } else {
                                            sliceColor.copy(alpha = 0.42f)
                                        },
                                        startAngle = slice.startAngleDegrees,
                                        sweepAngle = animatedSweep,
                                        useCenter = true,
                                        topLeft = wedgeTopLeft,
                                        size = wedgeSize
                                    )

                                    // Crisp separator outline around each pie wedge
                                    if (report.slices.size > 1) {
                                        drawArc(
                                            color = separatorColor,
                                            startAngle = slice.startAngleDegrees,
                                            sweepAngle = animatedSweep,
                                            useCenter = true,
                                            topLeft = wedgeTopLeft,
                                            size = wedgeSize,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    }
                                }

                                // Subtle inner center hub dot for visual polish
                                drawCircle(
                                    color = separatorColor,
                                    radius = 16.dp.toPx(),
                                    center = center
                                )
                                activeSlice?.let { focused ->
                                    drawCircle(
                                        color = Color(focused.colorHex),
                                        radius = 10.dp.toPx(),
                                        center = center
                                    )
                                }
                            } else {
                                // Donut Ring Style
                                val baseStroke = 22.dp.toPx()
                                val selectedStroke = 27.dp.toPx()
                                val inset = selectedStroke / 2f + 2.dp.toPx()
                                val arcDiameter = (minDim - inset * 2f).coerceAtLeast(16f)
                                val arcTopLeft = Offset(
                                    (size.width - arcDiameter) / 2f,
                                    (size.height - arcDiameter) / 2f
                                )
                                val arcSize = Size(arcDiameter, arcDiameter)

                                drawArc(
                                    color = emptyTrackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = baseStroke)
                                )

                                val gapDeg = if (report.slices.size > 1) 2.5f else 0f
                                report.slices.forEach { slice ->
                                    val animatedSweep = (slice.sweepAngleDegrees * animatedSweepProgress - gapDeg)
                                        .coerceAtLeast(2f)
                                    val isHighlighted = activeSlice?.iconKey == slice.iconKey
                                    val sliceColor = Color(slice.colorHex)

                                    drawArc(
                                        color = if (selectedCategoryKey == null || isHighlighted) {
                                            sliceColor
                                        } else {
                                            sliceColor.copy(alpha = 0.38f)
                                        },
                                        startAngle = slice.startAngleDegrees,
                                        sweepAngle = animatedSweep,
                                        useCenter = false,
                                        topLeft = arcTopLeft,
                                        size = arcSize,
                                        style = Stroke(
                                            width = if (isHighlighted) selectedStroke else baseStroke,
                                            cap = StrokeCap.Butt
                                        )
                                    )
                                }
                            }
                        }

                        if (renderStyle == DynamicPieRenderStyle.DONUT_RING && activeSlice != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(activeSlice.shareOfTotalSpendingPercent.toString())}٪",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = Color(activeSlice.colorHex)
                                )
                                Text(
                                    text = activeSlice.categoryNameFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Active / Top Expense Driver Inspector Panel
                    if (activeSlice != null) {
                        val sliceColor = Color(activeSlice.colorHex)
                        val exactPctFa = PersianCurrencyEngine.toPersianDigits(
                            String.format(Locale.US, "%.1f", activeSlice.sharePercentExact)
                        )
                        val rankFa = PersianCurrencyEngine.toPersianDigits(activeSlice.rank.toString())

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = sliceColor.copy(alpha = 0.11f),
                            border = BorderStroke(1.2.dp, sliceColor.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("spending_pie_active_driver_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = sliceColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (activeSlice.isTopExpenseDriver) {
                                            "بزرگ‌ترین محرک هزینه (#$rankFa)"
                                        } else {
                                            "رتبه #$rankFa محرک هزینه ماه"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = sliceColor
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(sliceColor.copy(alpha = 0.20f))
                                    ) {
                                        Icon(
                                            imageVector = budgetCategoryIconVector(activeSlice.iconKey),
                                            contentDescription = null,
                                            tint = sliceColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeSlice.categoryNameFa,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "سهم از کل مخارج: $exactPctFa٪",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = sliceColor
                                        )
                                    }
                                }

                                HorizontalDivider(color = sliceColor.copy(alpha = 0.22f))

                                Text(
                                    text = if (privacyMasked) {
                                        "مبلغ هزینه: ••••"
                                    } else {
                                        PersianCurrencyEngine.formatAmount(activeSlice.totalSpentToman, currencyUnit)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                if (scopeMode == SpendingPieScopeMode.COMBINED_TOTAL &&
                                    activeSlice.variableSpentToman > 0L &&
                                    activeSlice.recurringBillSpentToman > 0L
                                ) {
                                    Text(
                                        text = if (privacyMasked) {
                                            "متغیر: ••• • قبض ثابت: •••"
                                        } else {
                                            "متغیر: ${formatCompactPersianToman(activeSlice.variableSpentToman, false)} • ثابت: ${formatCompactPersianToman(activeSlice.recurringBillSpentToman, false)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(activeSlice.driverSeverity.colorHex).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = activeSlice.driverSeverity.badgeFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(activeSlice.driverSeverity.colorHex),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Biggest Expense Drivers Analytical Insight Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.biggestDriversInsightFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                // 5. Ranked Category Breakdown List (Tap any row to highlight & explode its pie wedge)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "رتبه‌بندی دسته‌های هزینه (از بیشترین به کمترین):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (privacyMasked) {
                                "جمع کل: ••••"
                            } else {
                                "جمع: ${PersianCurrencyEngine.formatAmount(report.totalMonthlySpendingToman, currencyUnit)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent
                        )
                    }

                    report.slices.forEach { slice ->
                        val isSelected = activeSlice?.iconKey == slice.iconKey
                        val sliceColor = Color(slice.colorHex)
                        val rankFa = PersianCurrencyEngine.toPersianDigits(slice.rank.toString())
                        val pctFa = PersianCurrencyEngine.toPersianDigits(
                            String.format(Locale.US, "%.1f", slice.sharePercentExact)
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                sliceColor.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 0.8.dp,
                                color = if (isSelected) sliceColor else ext.cardBorderTop.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedCategoryKey = if (selectedCategoryKey == slice.iconKey) {
                                        null
                                    } else {
                                        slice.iconKey
                                    }
                                }
                                .testTag("spending_pie_driver_row_${slice.iconKey.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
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
                                            shape = RoundedCornerShape(8.dp),
                                            color = sliceColor.copy(alpha = 0.20f)
                                        ) {
                                            Text(
                                                text = "#$rankFa",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = sliceColor,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = budgetCategoryIconVector(slice.iconKey),
                                            contentDescription = null,
                                            tint = sliceColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = slice.categoryNameFa,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (slice.isTopExpenseDriver) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = sliceColor.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = "محرک اول",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = sliceColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (privacyMasked) {
                                                "••••"
                                            } else {
                                                PersianCurrencyEngine.formatAmount(slice.totalSpentToman, currencyUnit)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "($pctFa٪)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = sliceColor
                                        )
                                    }
                                }

                                // Proportional Share Bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(
                                                (slice.shareOfTotalSpendingFraction * animatedSweepProgress)
                                                    .coerceIn(0.03f, 1f)
                                            )
                                            .clip(CircleShape)
                                            .background(sliceColor)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onOpenBudgetTracker != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "ثبت یا ویرایش هزینه‌های هر دسته ←",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenBudgetTracker() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("spending_pie_open_budget_tracker_btn")
                        )
                    }
                }
            }
        }
    }
}
