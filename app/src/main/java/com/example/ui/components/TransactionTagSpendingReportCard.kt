package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.PersianCurrencyEngine
import com.example.domain.TagFilterMatchMode
import com.example.domain.TransactionCustomTagEngine
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive inline Spending Report Card mounted inside the Reports tab allowing users to
 * filter spending totals immediately by custom transaction labels/tags (e.g., Business, Personal,
 * Emergency, or user-created labels) and launch the full Transaction Tagging & Filtered Report Studio.
 */
@Composable
fun TransactionTagSpendingReportCard(
    uiState: TarazinoUiState,
    onOpenTransactionTagsStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled
    val tagState = uiState.transactionTagState

    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var filterUntaggedOnly by remember { mutableStateOf(false) }

    val allTransactions = remember(
        uiState.obligations,
        uiState.installments,
        uiState.subRecords,
        uiState.counterparties,
        uiState.budgetCategories,
        uiState.recurringBills,
        uiState.recordedForeignTransactions,
        uiState.events,
        tagState
    ) {
        TransactionCustomTagEngine.buildTaggableTransactions(
            obligations = uiState.obligations,
            installments = uiState.installments,
            subRecords = uiState.subRecords,
            counterparties = uiState.counterparties,
            budgetCategories = uiState.budgetCategories,
            recurringBills = uiState.recurringBills,
            foreignTransactions = uiState.recordedForeignTransactions,
            events = uiState.events,
            tagState = tagState
        )
    }

    val report = remember(allTransactions, tagState, selectedTagIds, filterUntaggedOnly) {
        TransactionCustomTagEngine.buildTagFilteredSpendingReport(
            transactions = allTransactions,
            tagState = tagState,
            selectedTagIds = if (filterUntaggedOnly) emptySet() else selectedTagIds,
            matchMode = if (filterUntaggedOnly) TagFilterMatchMode.UNTAGGED_ONLY else TagFilterMatchMode.ANY_TAG
        )
    }

    val primaryAccent = if (selectedTagIds.size == 1) {
        val singleTag = tagState.tags.firstOrNull { it.id == selectedTagIds.first() }
        if (singleTag != null) Color(singleTag.colorHex) else MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = primaryAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reports_custom_tag_spending_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            TarazinoSectionHeader(
                title = "گزارش هزینه‌ها بر اساس برچسب‌های سفارشی",
                subtitle = "فیلتر هزینه‌ها با برچسب‌های کسب‌وکار، شخصی، اضطراری و برچسب‌های دلخواه شما",
                icon = Icons.Default.LocalOffer,
                accentColor = primaryAccent
            )

            // Interactive Horizontal Tag Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // All Chip
                val isAllSelected = selectedTagIds.isEmpty() && !filterUntaggedOnly
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isAllSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                    } else {
                        ext.elevatedSurface.copy(alpha = 0.72f)
                    },
                    border = BorderStroke(
                        if (isAllSelected) 1.3.dp else 0.8.dp,
                        if (isAllSelected) MaterialTheme.colorScheme.primary else ext.cardBorderTop
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectedTagIds = emptySet()
                            filterUntaggedOnly = false
                        }
                        .testTag("reports_tag_filter_chip_all")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "همه تراکنش‌ها",
                            tint = if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "همه (${PersianCurrencyEngine.toPersianDigits(report.allTransactionsCount.toString())})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isAllSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Individual Custom & Preset Tag Filter Chips
                tagState.tags.forEach { tag ->
                    val isSelected = !filterUntaggedOnly && tag.id in selectedTagIds
                    val tagColor = Color(tag.colorHex)
                    val tagCount = report.tagBreakdowns.firstOrNull { it.tag.id == tag.id }?.transactionCount ?: 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) tagColor.copy(alpha = 0.22f) else ext.elevatedSurface.copy(alpha = 0.72f),
                        border = BorderStroke(
                            if (isSelected) 1.4.dp else 0.8.dp,
                            if (isSelected) tagColor else ext.cardBorderTop
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                filterUntaggedOnly = false
                                selectedTagIds = if (tag.id in selectedTagIds) {
                                    selectedTagIds - tag.id
                                } else {
                                    selectedTagIds + tag.id
                                }
                            }
                            .testTag("reports_tag_filter_chip_${tag.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tagColor)
                            )
                            Text(
                                text = tag.nameFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) tagColor else MaterialTheme.colorScheme.onSurface
                            )
                            if (tagCount > 0) {
                                Text(
                                    text = PersianCurrencyEngine.toPersianDigits(tagCount.toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) tagColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = tagColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Filtered KPI Summary Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = primaryAccent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.36f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedTagIds.isEmpty()) {
                                    "مجموع کل هزینه‌های قابل برچسب‌گذاری"
                                } else {
                                    "هزینه فیلترشده (${
                                        tagState.tags.filter { it.id in selectedTagIds }.joinToString("، ") { it.nameFa }
                                    })"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FormattedMoneyText(
                                amountToman = report.filteredTotalSpendingToman,
                                unit = unit,
                                privacyMasked = masked,
                                style = MaterialTheme.typography.titleMedium,
                                numberColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TarazinoStatusPill(
                            text = "${PersianCurrencyEngine.toPersianDigits(report.filteredTransactions.size.toString())} تراکنش • ${
                                PersianCurrencyEngine.toPersianDigits(report.filteredShareOfAllSpendingPercent.toString())
                            }٪",
                            accentColor = primaryAccent
                        )
                    }

                    // Top 3 Active Tag Spending Breakdown Mini-Bars
                    val activeBreakdowns = report.tagBreakdowns
                        .filter { it.transactionCount > 0 }
                        .take(3)
                    if (activeBreakdowns.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeBreakdowns.forEach { row ->
                                val barColor = Color(row.tag.colorHex)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                        Text(
                                            text = "${row.tag.nameFa} (${PersianCurrencyEngine.toPersianDigits(row.transactionCount.toString())})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FormattedMoneyText(
                                        amountToman = row.totalSpendingToman,
                                        unit = unit,
                                        privacyMasked = masked,
                                        style = MaterialTheme.typography.labelMedium,
                                        numberColor = barColor,
                                        minFontSize = 9.sp
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "هنوز هیچ تراکنشی برچسب‌گذاری نشده است. برای اختصاص برچسب‌های «کسب‌وکار»، «شخصی» یا «اضطراری» روی دکمه زیر بزنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary CTA to open full Transaction Tagging & Filtered Spending Report Studio
            Button(
                onClick = onOpenTransactionTagsStudio,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reports_open_transaction_tags_studio_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Label,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "برچسب‌گذاری تراکنش‌ها و گزارش تفصیلی فیلترشده",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
