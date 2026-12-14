package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.domain.ActiveDebtMilestonesTimelineEngine
import com.example.domain.ActiveDebtMilestonesTimelineReport
import com.example.domain.LoanPayoffHighlight
import com.example.domain.MonthlyDebtPaymentEntry
import com.example.domain.MonthlyTimelineMilestone
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

/**
 * Interactive touch-scrubbable Canvas mini-map showing the step-down portfolio debt curve
 * across all timeline months with glowing milestone beacons on exact loan payoff months.
 */
@Composable
fun DebtPayoffHorizonScrubberChart(
    report: ActiveDebtMilestonesTimelineReport,
    selectedMonthIndex: Int,
    onSelectMonthIndex: (Int) -> Unit,
    onJumpToSelectedMonth: (MonthlyTimelineMilestone) -> Unit,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val milestones = report.monthlyMilestones
    if (milestones.isEmpty()) return

    val ext = LocalTarazinoColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    val safeSelectedIdx = selectedMonthIndex.coerceIn(0, milestones.lastIndex)
    val selectedNode = milestones[safeSelectedIdx]
    val maxBalance = remember(milestones, report.totalRemainingDebtToman) {
        maxOf(
            report.totalRemainingDebtToman,
            milestones.maxOfOrNull { it.remainingPortfolioBalanceAfterMonthToman } ?: 1L
        ).coerceAtLeast(1L)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_timeline_scrubber_chart")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        imageVector = Icons.Default.TrendingDown,
                        contentDescription = null,
                        tint = positiveColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "نقشه کاهش بدهی و ماه‌های تسویه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = primaryColor.copy(alpha = 0.12f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onJumpToSelectedMonth(selectedNode) }
                        .testTag("debt_timeline_scrubber_jump_btn")
                ) {
                    Text(
                        text = "پرش به ${selectedNode.monthLabelFa}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Live Scrubber HUD Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = selectedNode.monthLabelFa,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selectedNode.isPayoffMilestoneMonth || selectedNode.isDebtFreeMonth) {
                            positiveColor
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    val statusText = when {
                        selectedNode.isDebtFreeMonth -> "آزادی کامل از تمام بدهی‌ها!"
                        selectedNode.paidOffLoans.isNotEmpty() ->
                            "تسویه کامل: ${selectedNode.paidOffLoans.joinToString("، ") { it.titleFa }}"
                        else ->
                            "${PersianCurrencyEngine.toPersianDigits(selectedNode.activeLoansCountAfterMonth.toString())} وام فعال باقی‌مانده"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "مانده پایان ماه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (privacyMasked) {
                            "••••••"
                        } else {
                            PersianCurrencyEngine.formatCompactAmount(
                                amountToman = selectedNode.remainingPortfolioBalanceAfterMonthToman,
                                unit = currencyUnit,
                                includeUnit = true
                            )
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedNode.remainingPortfolioBalanceAfterMonthToman == 0L) {
                            positiveColor
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            // Touch-Scrubbable Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .pointerInput(milestones.size) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (ratio * milestones.lastIndex).roundToInt().coerceIn(0, milestones.lastIndex)
                            onSelectMonthIndex(idx)
                        }
                    }
                    .pointerInput(milestones.size) {
                        detectHorizontalDragGestures { change, _ ->
                            val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (ratio * milestones.lastIndex).roundToInt().coerceIn(0, milestones.lastIndex)
                            onSelectMonthIndex(idx)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                    val padH = 14.dp.toPx()
                    val padTop = 16.dp.toPx()
                    val padBottom = 18.dp.toPx()
                    val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                    val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val count = milestones.size

                    // Subtle horizontal grid lines
                    for (step in 0..3) {
                        val y = padTop + chartH * (step / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(padH, y),
                            end = Offset(size.width - padH, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (step == 3) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                    }

                    fun xFor(i: Int): Float {
                        if (count <= 1) return padH + chartW / 2f
                        return padH + (i.toFloat() / (count - 1).toFloat()) * chartW
                    }

                    fun yFor(balance: Long): Float {
                        val ratio = (balance.toDouble() / maxBalance.toDouble()).toFloat().coerceIn(0f, 1f)
                        return padTop + (1f - ratio) * chartH
                    }

                    val linePath = Path()
                    val fillPath = Path()
                    milestones.forEachIndexed { idx, node ->
                        val x = xFor(idx)
                        val y = yFor(node.remainingPortfolioBalanceAfterMonthToman)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, padTop + chartH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        if (idx == count - 1) {
                            fillPath.lineTo(x, padTop + chartH)
                            fillPath.close()
                        }
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                positiveColor.copy(alpha = 0.28f),
                                positiveColor.copy(alpha = 0.03f)
                            ),
                            startY = padTop,
                            endY = padTop + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = positiveColor,
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Vertical payoff milestone beacons
                    milestones.forEachIndexed { idx, node ->
                        if (node.isPayoffMilestoneMonth || node.isDebtFreeMonth) {
                            val x = xFor(idx)
                            val y = yFor(node.remainingPortfolioBalanceAfterMonthToman)
                            val beaconColor = if (node.isDebtFreeMonth) goldColor else {
                                node.paidOffLoans.firstOrNull()?.let { Color(it.accentColorHex) } ?: positiveColor
                            }
                            drawLine(
                                color = beaconColor.copy(alpha = 0.45f),
                                start = Offset(x, padTop),
                                end = Offset(x, padTop + chartH),
                                strokeWidth = 1.3.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                            )
                            drawCircle(
                                color = beaconColor.copy(alpha = 0.24f),
                                radius = if (node.isDebtFreeMonth) 9.dp.toPx() else 7.dp.toPx(),
                                center = Offset(x, y)
                            )
                            drawCircle(
                                color = beaconColor,
                                radius = if (node.isDebtFreeMonth) 4.8.dp.toPx() else 3.8.dp.toPx(),
                                center = Offset(x, y)
                            )
                        }
                    }

                    // Active Scrubber Cursor
                    val selX = xFor(safeSelectedIdx)
                    val selY = yFor(selectedNode.remainingPortfolioBalanceAfterMonthToman)
                    drawLine(
                        color = primaryColor,
                        start = Offset(selX, padTop - 4.dp.toPx()),
                        end = Offset(selX, padTop + chartH),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(selX, selY)
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = 4.dp.toPx(),
                        center = Offset(selX, selY)
                    )
                }
            }

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = milestones.first().monthLabelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "برای انتخاب ماه روی نمودار لمس یا سوایپ کنید",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = milestones.last().monthLabelFa,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = positiveColor
                )
            }
        }
    }
}

/**
 * Single vertical connected timeline row for a monthly milestone node.
 * Highlights exact months when specific loans reach zero balance with glowing badges
 * and freed monthly cashflow callouts, and expands smoothly to inspect every installment.
 */
@Composable
fun DebtTimelineMonthMilestoneRow(
    milestone: MonthlyTimelineMilestone,
    isFirst: Boolean,
    isLast: Boolean,
    isExpanded: Boolean,
    isHighlightedTarget: Boolean,
    focusedObligationId: Long?,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onToggleExpand: () -> Unit,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onOpenObligationById: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val dangerColor = ext.danger
    val primaryColor = MaterialTheme.colorScheme.primary
    val railLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    val isSpecialPayoff = milestone.isPayoffMilestoneMonth || milestone.isDebtFreeMonth
    val nodeAccent = when {
        milestone.isDebtFreeMonth -> goldColor
        milestone.isPayoffMilestoneMonth -> positiveColor
        milestone.isCurrentMonth -> primaryColor
        else -> MaterialTheme.colorScheme.outline
    }

    val cardBgColor = when {
        milestone.isDebtFreeMonth -> positiveColor.copy(alpha = 0.12f)
        milestone.isPayoffMilestoneMonth -> positiveColor.copy(alpha = 0.07f)
        isHighlightedTarget -> primaryColor.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val cardBorderColor = when {
        milestone.isDebtFreeMonth -> goldColor.copy(alpha = 0.72f)
        milestone.isPayoffMilestoneMonth -> positiveColor.copy(alpha = 0.58f)
        isHighlightedTarget -> primaryColor.copy(alpha = 0.65f)
        milestone.isCurrentMonth -> primaryColor.copy(alpha = 0.4f)
        else -> ext.cardBorderTop.copy(alpha = 0.45f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("debt_timeline_month_row_${milestone.yearMonth.replace("/", "_")}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Connected Vertical Milestone Rail
        Box(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(modifier = Modifier.width(34.dp).fillMaxHeight()) {
                val centerX = size.width / 2f
                val nodeCenterY = 26.dp.toPx()
                if (!isFirst) {
                    drawLine(
                        color = railLineColor,
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, nodeCenterY),
                        strokeWidth = 2.4.dp.toPx()
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = if (isSpecialPayoff) positiveColor.copy(alpha = 0.55f) else railLineColor,
                        start = Offset(centerX, nodeCenterY),
                        end = Offset(centerX, size.height),
                        strokeWidth = 2.4.dp.toPx()
                    )
                }
            }

            // Milestone Beacon Node
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(if (isSpecialPayoff) 28.dp else 20.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSpecialPayoff) nodeAccent else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSpecialPayoff) {
                    Icon(
                        imageVector = if (milestone.isDebtFreeMonth) Icons.Default.EmojiEvents else Icons.Default.Flag,
                        contentDescription = if (milestone.isDebtFreeMonth) "آزادی کامل از بدهی" else "ماه تسویه کامل وام",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(nodeAccent)
                    )
                }
            }
        }

        // Interactive Milestone Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBgColor,
            border = BorderStroke(if (isSpecialPayoff || isHighlightedTarget) 1.4.dp else 0.9.dp, cardBorderColor),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleExpand)
                .testTag("debt_timeline_month_card_${milestone.monthIndex}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header row: Month Name + Countdown + Due Total + Expand Chevron
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = milestone.monthLabelFa,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (milestone.isDebtFreeMonth) positiveColor else MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = nodeAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = ActiveDebtMilestonesTimelineEngine.formatMonthsCountdownFa(milestone.monthIndex),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = nodeAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val paymentsCountFa = PersianCurrencyEngine.toPersianDigits(milestone.duePayments.size.toString())
                            Text(
                                text = "$paymentsCountFa قسط برنامه‌ریزی‌شده • ${milestone.seasonFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            milestone.crossedProgressThresholdPercent?.let { pct ->
                                if (pct < 100) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = primaryColor.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "عبور از ${PersianCurrencyEngine.toPersianDigits(pct.toString())}٪",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "پرداختی ماه",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (privacyMasked) {
                                    "••••••"
                                } else {
                                    PersianCurrencyEngine.formatCompactAmount(milestone.totalDueThisMonthToman, currencyUnit, includeUnit = true)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "بستن جزئیات ماه" else "باز کردن جزئیات ماه",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Overdue carryover notice (only on current month if applicable)
                if (milestone.overdueCarryoverCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = dangerColor.copy(alpha = 0.10f),
                        border = BorderStroke(0.8.dp, dangerColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = dangerColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "شامل ${PersianCurrencyEngine.toPersianDigits(milestone.overdueCarryoverCount.toString())} قسط معوقه (${
                                    if (privacyMasked) "••••" else PersianCurrencyEngine.formatCompactAmount(milestone.overdueCarryoverToman, currencyUnit, includeUnit = true)
                                }) منتقل‌شده به این ماه",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = dangerColor
                            )
                        }
                    }
                }

                // Highlighted Payoff Milestone Celebration Strip (EXACT loans paid off in this month)
                if (milestone.paidOffLoans.isNotEmpty()) {
                    LoanPayoffMilestoneSpotlightBox(
                        paidOffLoans = milestone.paidOffLoans,
                        isDebtFreeMonth = milestone.isDebtFreeMonth,
                        freedMonthlyCashflowToman = milestone.freedMonthlyCashflowThisMonthToman,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        onOpenObligationById = onOpenObligationById
                    )
                }

                // Compact Portfolio Remaining Balance Progress Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val pctText = PersianCurrencyEngine.toPersianDigits(
                        (milestone.portfolioPayoffPercentAfterMonth * 100f).roundToInt().toString()
                    )
                    Text(
                        text = if (milestone.isDebtFreeMonth) {
                            "مانده کل بدهی‌ها: صفر تومان (۱۰۰٪ تسویه)"
                        } else {
                            "مانده کل پس از این ماه: ${
                                if (privacyMasked) "••••••" else PersianCurrencyEngine.formatCompactAmount(milestone.remainingPortfolioBalanceAfterMonthToman, currencyUnit, includeUnit = true)
                            } ($pctText٪ پیشرفت)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (milestone.isDebtFreeMonth) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (milestone.isDebtFreeMonth) FontWeight.Bold else FontWeight.Normal
                    )
                }

                // Expandable Detailed Payment List for this Month
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        if (milestone.duePayments.isEmpty()) {
                            Text(
                                text = "قسط مستقیمی در این ماه ثبت نشده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            milestone.duePayments.forEach { entry ->
                                val isFocusedLoan = focusedObligationId == null || entry.obligationId == focusedObligationId
                                MonthlyPaymentItemRow(
                                    entry = entry,
                                    isEmphasized = isFocusedLoan,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    onQuickPayInstallment = onQuickPayInstallment,
                                    onOpenObligationById = onOpenObligationById
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanPayoffMilestoneSpotlightBox(
    paidOffLoans: List<LoanPayoffHighlight>,
    isDebtFreeMonth: Boolean,
    freedMonthlyCashflowToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenObligationById: (Long) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val headerAccent = if (isDebtFreeMonth) goldColor else positiveColor

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = headerAccent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_timeline_payoff_spotlight_box")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        imageVector = if (isDebtFreeMonth) Icons.Default.EmojiEvents else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = headerAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isDebtFreeMonth) {
                            "جشن آزادی کامل از بدهی!"
                        } else if (paidOffLoans.size == 1) {
                            "تسویه کامل ۱ وام در این ماه"
                        } else {
                            "تسویه کامل ${PersianCurrencyEngine.toPersianDigits(paidOffLoans.size.toString())} وام در این ماه"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerAccent
                    )
                }

                if (freedMonthlyCashflowToman > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = positiveColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (privacyMasked) {
                                "+••••/ماه"
                            } else {
                                "+${PersianCurrencyEngine.formatCompactAmount(freedMonthlyCashflowToman, currencyUnit, includeUnit = true)} آزاد/ماه"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = positiveColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            paidOffLoans.forEach { loan ->
                val loanColor = Color(loan.accentColorHex)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(0.8.dp, loanColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenObligationById(loan.obligationId) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(loanColor)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = loan.titleFa,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${loan.counterpartyName} • آخرین قسط: ${PersianCurrencyEngine.toPersianDigits(loan.payoffDateJalali)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            if (loan.monthsSavedByAcceleration > 0) {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(loan.monthsSavedByAcceleration.toString())} ماه زودتر",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = positiveColor
                                )
                            } else {
                                Text(
                                    text = "تسویه ۱۰۰٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = positiveColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyPaymentItemRow(
    entry: MonthlyDebtPaymentEntry,
    isEmphasized: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onOpenObligationById: (Long) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val loanColor = Color(entry.accentColorHex)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isEmphasized) 0.9f else 0.45f),
        border = BorderStroke(
            width = if (entry.isFinalPayoffPayment) 1.1.dp else 0.7.dp,
            color = if (entry.isFinalPayoffPayment) positiveColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(loanColor)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = entry.obligationTitleFa,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (entry.isFinalPayoffPayment) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = positiveColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "قسط پایانی",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = positiveColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        val instTag = entry.installmentNumber?.let { num ->
                            "قسط ${PersianCurrencyEngine.toPersianDigits(num.toString())} از ${PersianCurrencyEngine.toPersianDigits(entry.totalInstallmentsCount.toString())} • "
                        } ?: ""
                        Text(
                            text = "${instTag}سررسید ${PersianCurrencyEngine.toPersianDigits(entry.dueDateJalali)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatCompactAmount(entry.amountToman, currencyUnit, includeUnit = true),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (entry.extraAcceleratedToman > 0L) {
                        Text(
                            text = if (privacyMasked) {
                                "+•••• شتاب"
                            } else {
                                "+${PersianCurrencyEngine.formatCompactAmount(entry.extraAcceleratedToman, currencyUnit, includeUnit = true)} شتاب"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = positiveColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Action row (Quick Pay + Inspect Loan)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenObligationById(entry.obligationId) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "مشاهده وام",
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "پرونده وام",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                entry.backingInstallment?.let { inst ->
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = positiveColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, positiveColor.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onQuickPayInstallment(inst) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = "پرداخت سریع قسط",
                                modifier = Modifier.size(14.dp),
                                tint = positiveColor
                            )
                            Text(
                                text = "ثبت پرداخت",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = positiveColor
                            )
                        }
                    }
                }
            }
        }
    }
}
