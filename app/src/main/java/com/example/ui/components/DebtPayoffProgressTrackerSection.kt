package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.domain.DebtPayoffItemProgress
import com.example.domain.DebtPayoffPortfolioSummary
import com.example.domain.DebtPayoffProgressTrackerEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToLong

private enum class DebtPayoffFilterMode(val labelFa: String) {
    ALL("همه بدهی‌ها"),
    ACTIVE("در حال تسویه"),
    PAID_OFF("تسویه‌شده")
}

/**
 * Interactive **Debt Payoff Progress Tracker** paired directly alongside the Debt Snowball
 * visualization.
 *
 * Displays overall and per-debt animated payoff progress ordered strictly by Snowball priority
 * (smallest remaining balance first), allows manually logging partial or full payments toward
 * any specific debt with live before/after visual progress preview, and keeps both progress bars
 * and the Debt Snowball cascade synchronized in real time.
 */
@Composable
fun DebtPayoffProgressTrackerSection(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    subRecords: List<LedgerSubRecordEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onLogPartialPayment: (obligationId: Long, amountToman: Long, paymentDateJalali: String, note: String) -> Unit,
    priorityConfig: com.example.domain.DebtPriorityConfig = com.example.domain.DebtPriorityConfig(),
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val tealAccent = ext.positive
    val goldAccent = MaterialTheme.colorScheme.secondary

    val summary: DebtPayoffPortfolioSummary = remember(obligations, installments, counterparties, subRecords, priorityConfig) {
        DebtPayoffProgressTrackerEngine.buildPayoffProgressSummary(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            subRecords = subRecords,
            priorityConfig = priorityConfig
        )
    }

    var filterMode by remember { mutableStateOf(DebtPayoffFilterMode.ALL) }
    var activePaymentTarget by remember { mutableStateOf<DebtPayoffItemProgress?>(null) }

    val filteredItems = remember(summary.items, filterMode) {
        when (filterMode) {
            DebtPayoffFilterMode.ALL -> summary.items
            DebtPayoffFilterMode.ACTIVE -> summary.items.filter { !it.isFullyPaidOff && it.remainingToman > 0L }
            DebtPayoffFilterMode.PAID_OFF -> summary.items.filter { it.isFullyPaidOff || it.remainingToman == 0L }
        }
    }

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_payoff_progress_tracker_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TarazinoSectionHeader(
                title = "ردیاب پیشرفت تسویه بدهی‌ها",
                subtitle = "ثبت دستی پرداخت‌های جزئی و به‌روزرسانی آنی نمودار گلوله برفی",
                icon = Icons.Default.TrackChanges,
                accentColor = tealAccent
            )

            // 1. Overall Portfolio Progress Spotlight Card
            DebtPayoffPortfolioHeroBanner(
                summary = summary,
                tealAccent = tealAccent,
                goldAccent = goldAccent,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked,
                onLogForSnowballTarget = { target -> activePaymentTarget = target }
            )

            if (summary.items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = goldAccent,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "هنوز بدهی فعالی برای ردیابی ثبت نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "با افزودن وام، چک یا قسط از بخش درختچه مالی، می‌توانید پرداخت‌های جزئی هر بدهی را اینجا ثبت و پیشرفت تسویه را لحظه‌ای دنبال کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // 2. Filter Chips (All / Active / Paid Off)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DebtPayoffFilterMode.entries.forEach { mode ->
                        val count = when (mode) {
                            DebtPayoffFilterMode.ALL -> summary.items.size
                            DebtPayoffFilterMode.ACTIVE -> summary.activeDebtCount
                            DebtPayoffFilterMode.PAID_OFF -> summary.paidOffDebtCount
                        }
                        val selected = filterMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { filterMode = mode },
                            label = {
                                Text(
                                    text = "${mode.labelFa} (${PersianCurrencyEngine.toPersianDigits(count.toString())})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tealAccent.copy(alpha = 0.20f),
                                selectedLabelColor = tealAccent
                            ),
                            modifier = Modifier.testTag("debt_payoff_filter_${mode.name.lowercase()}")
                        )
                    }
                }

                // 3. Per-Debt Snowball Ordered Progress Cards
                if (filteredItems.isEmpty()) {
                    Text(
                        text = "در این فیلتر بدهی‌ای یافت نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        filteredItems.forEach { item ->
                            DebtPayoffProgressItemCard(
                                item = item,
                                tealAccent = tealAccent,
                                goldAccent = goldAccent,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onClickLogPartialPayment = { activePaymentTarget = item }
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Interactive Manual Partial Payment Dialog with Live Before -> After Preview
    val targetForModal = activePaymentTarget
    if (targetForModal != null) {
        // Always grab the freshest snapshot from summary so if state changed it's up to date
        val freshTarget = summary.items.firstOrNull { it.obligation.id == targetForModal.obligation.id } ?: targetForModal
        LogDebtPartialPaymentDialog(
            item = freshTarget,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { activePaymentTarget = null },
            onConfirmPayment = { amountToman, dateJalali, note ->
                onLogPartialPayment(freshTarget.obligation.id, amountToman, dateJalali, note)
                activePaymentTarget = null
            }
        )
    }
}

@Composable
private fun DebtPayoffPortfolioHeroBanner(
    summary: DebtPayoffPortfolioSummary,
    tealAccent: Color,
    goldAccent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onLogForSnowballTarget: (DebtPayoffItemProgress) -> Unit
) {
    val pctFa = PersianCurrencyEngine.toPersianDigits(summary.overallProgressPercent.toString())
    val activeFa = PersianCurrencyEngine.toPersianDigits(summary.activeDebtCount.toString())
    val paidOffFa = PersianCurrencyEngine.toPersianDigits(summary.paidOffDebtCount.toString())
    val logsFa = PersianCurrencyEngine.toPersianDigits(summary.totalLoggedPaymentsCount.toString())

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, tealAccent.copy(alpha = 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        tealAccent.copy(alpha = 0.14f),
                        goldAccent.copy(alpha = 0.10f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiquidWaveHealthOrb(
                    progress = summary.overallProgressRatio,
                    accentColor = if (summary.overallProgressPercent >= 100) goldAccent else tealAccent,
                    centerPrimaryText = "$pctFa٪",
                    centerSubText = "تسویه کل",
                    size = 70.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "پیشرفت کلی رهایی از بدهی",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "پرداخت‌شده",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FormattedMoneyText(
                                amountToman = summary.totalPaidDebtToman,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked,
                                style = MaterialTheme.typography.labelLarge,
                                numberColor = tealAccent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "مانده کل",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FormattedMoneyText(
                                amountToman = summary.totalRemainingDebtToman,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked,
                                style = MaterialTheme.typography.labelLarge,
                                numberColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    TarazinoLuminousProgressBar(
                        progress = summary.overallProgressRatio,
                        color = tealAccent,
                        height = 8.dp
                    )
                }
            }

            // Compact Status Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TarazinoStatusPill(
                    text = "$activeFa بدهی فعال",
                    accentColor = goldAccent
                )
                TarazinoStatusPill(
                    text = "$paidOffFa تسویه‌شده",
                    accentColor = tealAccent
                )
                if (summary.totalLoggedPaymentsCount > 0) {
                    TarazinoStatusPill(
                        text = "$logsFa پرداخت ثبت‌شده",
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Snowball #1 Quick Action Spotlight
            val snowballTarget = summary.currentSnowballTarget
            if (snowballTarget != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(goldAccent.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AcUnit,
                                contentDescription = null,
                                tint = goldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "هدف شماره ۱ گلوله برفی (کوچک‌ترین مانده)",
                                style = MaterialTheme.typography.labelSmall,
                                color = goldAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = snowballTarget.obligation.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onLogForSnowballTarget(snowballTarget) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tealAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("debt_payoff_snowball_target_quick_log_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "پرداخت جزئی",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtPayoffProgressItemCard(
    item: DebtPayoffItemProgress,
    tealAccent: Color,
    goldAccent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onClickLogPartialPayment: () -> Unit
) {
    var historyExpanded by remember(item.obligation.id) { mutableStateOf(false) }

    val itemAccent = if (item.isFullyPaidOff) tealAccent else Color(item.accentColorHex)
    val borderColor = when {
        item.isCurrentSnowballTarget -> goldAccent.copy(alpha = 0.65f)
        item.isFullyPaidOff -> tealAccent.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val pctFa = PersianCurrencyEngine.toPersianDigits(item.progressPercent.toString())
    val paidInstFa = PersianCurrencyEngine.toPersianDigits(item.paidInstallmentsCount.toString())
    val totalInstFa = PersianCurrencyEngine.toPersianDigits(item.totalInstallmentsCount.toString())

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        border = BorderStroke(if (item.isCurrentSnowballTarget) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_payoff_card_${item.obligation.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Header: Rank Badge + Debt Title + Counterparty + Percentage Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (item.isFullyPaidOff) tealAccent.copy(alpha = 0.18f)
                            else if (item.isCurrentSnowballTarget) goldAccent.copy(alpha = 0.22f)
                            else itemAccent.copy(alpha = 0.16f)
                        )
                ) {
                    if (item.isFullyPaidOff) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "تسویه‌شده",
                            tint = tealAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "#${PersianCurrencyEngine.toPersianDigits((item.snowballRank ?: 0).toString())}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = if (item.isCurrentSnowballTarget) goldAccent else itemAccent
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.obligation.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isCurrentSnowballTarget) {
                            TarazinoStatusPill(
                                text = "هدف فعلی گلوله برفی",
                                accentColor = goldAccent
                            )
                        } else if (item.isFullyPaidOff) {
                            TarazinoStatusPill(
                                text = "تسویه کامل",
                                accentColor = tealAccent
                            )
                        }
                    }
                    Text(
                        text = "${item.counterpartyNameFa} • $paidInstFa از $totalInstFa قسط تسویه‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (item.isFullyPaidOff) tealAccent else itemAccent).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$pctFa٪",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = if (item.isFullyPaidOff) tealAccent else itemAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Animated Luminous Progress Bar
            TarazinoLuminousProgressBar(
                progress = item.progressRatio,
                color = if (item.isFullyPaidOff) tealAccent else if (item.isCurrentSnowballTarget) goldAccent else itemAccent,
                height = 9.dp
            )

            // Financial Breakdown Row: Paid / Remaining / Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "پرداخت‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormattedMoneyText(
                        amountToman = item.totalPaidToman,
                        unit = currencyUnit,
                        privacyMasked = privacyMasked,
                        style = MaterialTheme.typography.labelMedium,
                        numberColor = tealAccent
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "مانده بدهی",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormattedMoneyText(
                        amountToman = item.remainingToman,
                        unit = currencyUnit,
                        privacyMasked = privacyMasked,
                        style = MaterialTheme.typography.labelMedium,
                        numberColor = if (item.remainingToman == 0L) tealAccent else MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "کل قابل پرداخت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormattedMoneyText(
                        amountToman = item.totalPayableToman,
                        unit = currencyUnit,
                        privacyMasked = privacyMasked,
                        style = MaterialTheme.typography.labelMedium,
                        numberColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Next Due Installment Hint + Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.recentPartialPayments.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { historyExpanded = !historyExpanded }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("debt_payoff_history_toggle_${item.obligation.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "تاریخچه پرداخت‌های جزئی",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "سوابق پرداخت (${PersianCurrencyEngine.toPersianDigits(item.recentPartialPayments.size.toString())})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (historyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    val nextDue = item.nextUnpaidInstallment?.dueDateJalali
                    Text(
                        text = if (nextDue != null) {
                            "سررسید بعدی: ${PersianCurrencyEngine.toPersianDigits(nextDue)}"
                        } else if (item.isFullyPaidOff) {
                            "همه اقساط با موفقیت تسویه شده"
                        } else {
                            "آماده ثبت اولین پرداخت جزئی"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!item.isFullyPaidOff && item.remainingToman > 0L) {
                    Button(
                        onClick = onClickLogPartialPayment,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (item.isCurrentSnowballTarget) goldAccent else tealAccent,
                            contentColor = if (item.isCurrentSnowballTarget) Color(0xFF1A1407) else Color.White
                        ),
                        modifier = Modifier.testTag("debt_payoff_log_partial_btn_${item.obligation.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ثبت پرداخت جزئی",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Expandable Partial Payment History Timeline
            AnimatedVisibility(
                visible = historyExpanded && item.recentPartialPayments.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "آخرین پرداخت‌های جزئی ثبت‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    item.recentPartialPayments.take(5).forEach { record ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tealAccent.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.title.ifBlank { "پرداخت جزئی بدهی" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subMeta = buildString {
                                        append(PersianCurrencyEngine.toPersianDigits(record.dateJalali))
                                        if (record.note.isNotBlank()) {
                                            append(" • ")
                                            append(record.note)
                                        }
                                    }
                                    Text(
                                        text = subMeta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FormattedMoneyText(
                                    amountToman = record.amountToman,
                                    unit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    style = MaterialTheme.typography.labelMedium,
                                    numberColor = tealAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive RTL Modal Dialog for manually logging a partial (or full) payment toward a specific
 * debt with live Before → After progress bar preview and quick percentage/amount chips.
 */
@Composable
private fun LogDebtPartialPaymentDialog(
    item: DebtPayoffItemProgress,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onConfirmPayment: (amountToman: Long, paymentDateJalali: String, note: String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val tealAccent = ext.positive
    val goldAccent = MaterialTheme.colorScheme.secondary

    val defaultSuggested = remember(item.obligation.id, item.remainingToman) {
        val nextInstRem = item.nextUnpaidInstallment?.remainingToman ?: 0L
        when {
            nextInstRem in 1L..item.remainingToman -> nextInstRem
            item.remainingToman > 0L -> (item.remainingToman / 4L).coerceAtLeast(100_000L).coerceAtMost(item.remainingToman)
            else -> 0L
        }
    }

    var paymentAmountToman by remember(item.obligation.id) { mutableLongStateOf(defaultSuggested) }
    var paymentDateJalali by remember(item.obligation.id) { mutableStateOf(JalaliCalendarEngine.todayJalali()) }
    var paymentNote by remember(item.obligation.id) { mutableStateOf("") }

    val preview = remember(item, paymentAmountToman) {
        DebtPayoffProgressTrackerEngine.previewProgressAfterPayment(
            item = item,
            additionalPaymentToman = paymentAmountToman
        )
    }

    val quickPresets = remember(item.remainingToman, item.nextUnpaidInstallment) {
        buildList {
            item.nextUnpaidInstallment?.remainingToman?.takeIf { it in 1L until item.remainingToman }?.let {
                add("قسط بعدی" to it)
            }
            val p25 = (item.remainingToman * 0.25).roundToLong().coerceAtLeast(1L)
            val p50 = (item.remainingToman * 0.50).roundToLong().coerceAtLeast(1L)
            if (p25 < item.remainingToman) add("۲۵٪ مانده" to p25)
            if (p50 < item.remainingToman) add("۵۰٪ مانده" to p50)
            if (item.remainingToman > 500_000L) add("+۵۰۰ هزار" to 500_000L)
            if (item.remainingToman > 1_000_000L) add("+۱ میلیون" to 1_000_000L)
            add("تسویه کامل" to item.remainingToman)
        }.distinctBy { it.second }
    }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, tealAccent.copy(alpha = 0.35f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("log_debt_partial_payment_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ثبت پرداخت جزئی بدهی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${item.obligation.title} • ${item.counterpartyNameFa}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("log_partial_payment_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن"
                        )
                    }
                }

                // Live Before → After Visual Payoff Progress Preview Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tealAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, tealAccent.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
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
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = tealAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "پیش‌نمایش پیشرفت پس از ثبت",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val beforeFa = PersianCurrencyEngine.toPersianDigits(item.progressPercent.toString())
                            val afterFa = PersianCurrencyEngine.toPersianDigits(preview.projectedProgressPercent.toString())
                            val deltaFa = PersianCurrencyEngine.toPersianDigits(preview.deltaPercent.toString())
                            Text(
                                text = "$beforeFa٪ ← $afterFa٪ (+$deltaFa٪)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = if (preview.willSettleDebt) goldAccent else tealAccent
                            )
                        }

                        TarazinoLuminousProgressBar(
                            progress = preview.projectedProgressRatio,
                            color = if (preview.willSettleDebt) goldAccent else tealAccent,
                            height = 9.dp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "مانده فعلی: ${
                                    if (privacyMasked) "••••"
                                    else PersianCurrencyEngine.formatAmount(item.remainingToman, currencyUnit)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (preview.willSettleDebt) {
                                    "مانده جدید: تسویه کامل!"
                                } else {
                                    "مانده جدید: ${
                                        if (privacyMasked) "••••"
                                        else PersianCurrencyEngine.formatAmount(preview.projectedRemainingToman, currencyUnit)
                                    }"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (preview.willSettleDebt) goldAccent else tealAccent
                            )
                        }
                    }
                }

                // Quick Preset Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "انتخاب سریع مبلغ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPresets.forEachIndexed { idx, (label, amount) ->
                            val isSelected = paymentAmountToman == amount
                            FilterChip(
                                selected = isSelected,
                                onClick = { paymentAmountToman = amount },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tealAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = tealAccent
                                ),
                                modifier = Modifier.testTag("debt_partial_preset_$idx")
                            )
                        }
                    }
                }

                // Amount Input Field
                MoneyInputField(
                    labelFa = "مبلغ پرداخت جزئی",
                    amountToman = paymentAmountToman,
                    onAmountChange = { paymentAmountToman = it.coerceAtLeast(0L) },
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    testTagName = "debt_partial_payment_amount_input"
                )

                if (paymentAmountToman > item.remainingToman) {
                    Text(
                        text = "مبلغ واردشده از مانده بدهی بیشتر است؛ به‌صورت خودکار معادل کل مانده (${
                            PersianCurrencyEngine.formatAmount(item.remainingToman, currencyUnit)
                        }) ثبت و بدهی تسویه کامل می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = goldAccent
                    )
                }

                // Jalali Payment Date + Optional Note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = paymentDateJalali,
                        onValueChange = { paymentDateJalali = it },
                        label = { Text("تاریخ پرداخت (شمسی)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.46f)
                            .testTag("debt_partial_payment_date_input")
                    )
                    OutlinedTextField(
                        value = paymentNote,
                        onValueChange = { paymentNote = it },
                        label = { Text("توضیح / شماره پیگیری") },
                        placeholder = { Text("مثلاً: واریز اضافه") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.54f)
                            .testTag("debt_partial_payment_note_input")
                    )
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .height(48.dp)
                            .testTag("debt_partial_payment_cancel_btn")
                    ) {
                        Text("انصراف", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (preview.effectiveAppliedToman > 0L) {
                                onConfirmPayment(
                                    preview.effectiveAppliedToman,
                                    JalaliCalendarEngine.normalizeJalaliDate(paymentDateJalali),
                                    paymentNote.trim()
                                )
                            }
                        },
                        enabled = preview.effectiveAppliedToman > 0L,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tealAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(0.6f)
                            .height(48.dp)
                            .testTag("debt_partial_payment_confirm_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (preview.willSettleDebt) "ثبت و تسویه کامل" else "ثبت پرداخت جزئی",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
