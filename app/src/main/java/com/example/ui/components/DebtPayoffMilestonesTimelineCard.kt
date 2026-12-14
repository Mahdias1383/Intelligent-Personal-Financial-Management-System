package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.ActiveDebtMilestonesTimelineEngine
import com.example.domain.MonthlyTimelineMilestone
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive Dashboard & Calendar summary card for the **Debt Payoff Milestones Timeline**.
 *
 * Displays a scrollable horizontal milestone track of upcoming months with radiant payoff pins
 * on exact months when specific loans reach zero balance, an inline tap-to-inspect preview panel,
 * and a 1-tap launcher into [DebtPayoffMilestonesTimelineModal].
 */
@Composable
fun DebtPayoffMilestonesTimelineCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity> = emptyList(),
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPayInstallment: (InstallmentEntity) -> Unit = {},
    onOpenObligation: (ObligationEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val primaryColor = MaterialTheme.colorScheme.primary

    val report = remember(obligations, installments, counterparties, loanCategories) {
        ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories
        )
    }

    var showFullTimelineModal by remember { mutableStateOf(false) }
    var modalFocusObligationId by remember { mutableStateOf<Long?>(null) }

    // Build a smart horizontal preview strip: up to 18 key months (first 6 consecutive months + all payoff milestones)
    val previewNodes = remember(report) {
        if (!report.hasActiveDebts) {
            emptyList()
        } else {
            val picked = linkedMapOf<String, MonthlyTimelineMilestone>()
            report.monthlyMilestones.take(6).forEach { picked[it.yearMonth] = it }
            report.payoffMilestoneMonths.forEach { picked[it.yearMonth] = it }
            picked.values.sortedBy { it.monthIndex }.take(18)
        }
    }

    var selectedPreviewIdx by remember(previewNodes) {
        mutableIntStateOf(
            previewNodes.indexOfFirst { it.isPayoffMilestoneMonth || it.isDebtFreeMonth }
                .takeIf { it >= 0 } ?: 0
        )
    }
    LaunchedEffect(previewNodes.size) {
        if (previewNodes.isNotEmpty()) {
            selectedPreviewIdx = selectedPreviewIdx.coerceIn(0, previewNodes.lastIndex)
        }
    }

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_payoff_timeline_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Default.Timeline,
                        accentColor = positiveColor
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "خط زمانی تسویه بدهی‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (report.hasActiveDebts) {
                                "نقاط عطف ماهانه و تاریخ دقیق پایان هر وام"
                            } else {
                                "همه بدهی‌های فعال شما تسویه شده است"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (report.hasActiveDebts) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = positiveColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.9.dp, positiveColor.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = goldColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = report.debtFreeMonthLabelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = positiveColor
                            )
                        }
                    }
                }
            }

            if (!report.hasActiveDebts) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = positiveColor.copy(alpha = 0.10f),
                    border = BorderStroke(0.9.dp, positiveColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = positiveColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "در حال حاضر هیچ بدهی فعالی ندارید. با ثبت اولین وام، نقشه ماهانه تسویه اینجا نمایش داده می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                // KPI Strip: Active Loans / Next Payoff / Debt-Free Countdown
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimelineKpiMiniTile(
                        label = "نزدیک‌ترین تسویه",
                        value = report.nextLoanPayoff?.payoffMonthLabelFa ?: "—",
                        subValue = report.nextLoanPayoff?.obligation?.title ?: "",
                        accent = positiveColor,
                        modifier = Modifier.weight(1.15f)
                    )
                    TimelineKpiMiniTile(
                        label = "بدهی‌های فعال",
                        value = "${PersianCurrencyEngine.toPersianDigits(report.activeLoansCount.toString())} وام",
                        subValue = "${PersianCurrencyEngine.toPersianDigits(report.payoffMilestoneMonths.size.toString())} ماه تسویه",
                        accent = primaryColor,
                        modifier = Modifier.weight(0.85f)
                    )
                }

                // Horizontal Interactive Milestone Track (Tap any month node to inspect inline)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "مسیر ماهانه تسویه (روی هر نقطه عطف لمس کنید):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("debt_timeline_card_horizontal_track"),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        previewNodes.forEachIndexed { idx, node ->
                            val isSelected = idx == selectedPreviewIdx
                            val isSpecial = node.isPayoffMilestoneMonth || node.isDebtFreeMonth
                            val nodeColor = when {
                                node.isDebtFreeMonth -> goldColor
                                node.isPayoffMilestoneMonth -> positiveColor
                                node.isCurrentMonth -> primaryColor
                                else -> MaterialTheme.colorScheme.outline
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(86.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) nodeColor.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .clickable { selectedPreviewIdx = idx }
                                    .padding(vertical = 8.dp)
                                    .testTag("debt_timeline_card_node_$idx")
                            ) {
                                // Top Badge (Payoff Count or Current)
                                Box(
                                    modifier = Modifier.height(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        node.isDebtFreeMonth -> {
                                            Text(
                                                text = "آزادی ۱۰۰٪",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = goldColor
                                            )
                                        }
                                        node.paidOffLoans.isNotEmpty() -> {
                                            Text(
                                                text = "تسویه ${PersianCurrencyEngine.toPersianDigits(node.paidOffLoans.size.toString())} وام",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = positiveColor
                                            )
                                        }
                                        node.isCurrentMonth -> {
                                            Text(
                                                text = "این ماه",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryColor
                                            )
                                        }
                                    }
                                }

                                // Connected Horizontal Rail + Pin Node
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxWidth().height(30.dp)) {
                                        val midY = size.height / 2f
                                        val midX = size.width / 2f
                                        val lineColor = nodeColor.copy(alpha = 0.35f)
                                        // In RTL, layout flips horizontally, so drawing full left/right rails conditionally stays seamless
                                        if (idx > 0) {
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(size.width, midY),
                                                end = Offset(midX, midY),
                                                strokeWidth = 2.4.dp.toPx()
                                            )
                                        }
                                        if (idx < previewNodes.lastIndex) {
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(midX, midY),
                                                end = Offset(0f, midY),
                                                strokeWidth = 2.4.dp.toPx()
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(if (isSpecial) 24.dp else if (isSelected) 18.dp else 13.dp)
                                            .clip(CircleShape)
                                            .background(nodeColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSpecial) {
                                            Icon(
                                                imageVector = if (node.isDebtFreeMonth) Icons.Default.EmojiEvents else Icons.Default.Flag,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = node.shortMonthNameFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected || isSpecial) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSpecial) nodeColor else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = PersianCurrencyEngine.toPersianDigits(node.year.toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Inline Selected Milestone Preview Panel
                val selectedNode = previewNodes.getOrNull(selectedPreviewIdx)
                if (selectedNode != null) {
                    val isHighlight = selectedNode.isPayoffMilestoneMonth || selectedNode.isDebtFreeMonth
                    val panelAccent = if (selectedNode.isDebtFreeMonth) goldColor else if (selectedNode.isPayoffMilestoneMonth) positiveColor else primaryColor
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = panelAccent.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, panelAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt_timeline_card_selected_preview")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedNode.monthLabelFa} (${ActiveDebtMilestonesTimelineEngine.formatMonthsCountdownFa(selectedNode.monthIndex)})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isHighlight) panelAccent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (privacyMasked) {
                                        "••••••"
                                    } else {
                                        "قسط ماه: ${PersianCurrencyEngine.formatCompactAmount(selectedNode.totalDueThisMonthToman, currencyUnit, includeUnit = true)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (selectedNode.paidOffLoans.isNotEmpty()) {
                                selectedNode.paidOffLoans.forEach { loan ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(loan.accentColorHex))
                                            )
                                            Text(
                                                text = "تسویه کامل: ${loan.titleFa}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = positiveColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (privacyMasked) {
                                                "+••••/ماه"
                                            } else {
                                                "+${PersianCurrencyEngine.formatCompactAmount(loan.freedMonthlyPaymentToman, currencyUnit, includeUnit = true)} آزاد"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = positiveColor
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(selectedNode.duePayments.size.toString())} قسط فعال در این ماه • مانده کل پس از پرداخت: ${
                                        if (privacyMasked) "••••••" else PersianCurrencyEngine.formatCompactAmount(selectedNode.remainingPortfolioBalanceAfterMonthToman, currencyUnit, includeUnit = true)
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Launch Full Interactive Timeline Studio CTA
                Button(
                    onClick = {
                        modalFocusObligationId = null
                        showFullTimelineModal = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("debt_timeline_open_modal_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "باز کردن خط زمانی تعاملی کامل",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showFullTimelineModal) {
        DebtPayoffMilestonesTimelineModal(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            initialFocusObligationId = modalFocusObligationId,
            onQuickPayInstallment = onQuickPayInstallment,
            onOpenObligation = onOpenObligation,
            onDismiss = { showFullTimelineModal = false }
        )
    }
}

@Composable
private fun TimelineKpiMiniTile(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subValue.isNotBlank()) {
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
