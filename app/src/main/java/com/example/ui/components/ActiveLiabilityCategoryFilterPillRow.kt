package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.LoanCategoryEntity
import com.example.domain.ActiveLiabilityBucket
import com.example.domain.ActiveLiabilityFilterResult
import com.example.domain.ActiveLiabilityFilterSelection
import com.example.domain.ActiveLiabilitySortMode
import com.example.domain.LoanCustomCategoryEngine
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive Category Filter Pill Row placed directly above the Active Loans & Liabilities List.
 *
 * Lets users instantaneously filter active liabilities by **All**, **Mortgage (وام مسکن)**,
 * **Personal (وام شخصی)**, **Credit Card (کارت اعتباری)**, or any user-created custom category,
 * while displaying live active counts, filtered remaining balance, and 1-tap sort cycling.
 */
@Composable
fun ActiveLiabilityCategoryFilterPillRow(
    filterResult: ActiveLiabilityFilterResult,
    categories: List<LoanCategoryEntity>,
    selectedFilter: ActiveLiabilityFilterSelection,
    sortMode: ActiveLiabilitySortMode,
    activeOnly: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSelectFilter: (ActiveLiabilityFilterSelection) -> Unit,
    onSelectSortMode: (ActiveLiabilitySortMode) -> Unit,
    onToggleActiveOnly: (Boolean) -> Unit,
    onOpenCategoryManager: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    // User-created custom categories (positive IDs) plus built-in Auto Loan if it has active items
    val extraCustomCategories = categories.filter { cat ->
        cat.id > 0L || (cat.id == LoanCustomCategoryEngine.BUILT_IN_ID_AUTO_LOAN && (filterResult.customCategoryCounts[cat.id] ?: 0) > 0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_liability_filter_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Primary Horizontal Category Filter Pill Row (All | Mortgage | Personal | Credit Card | Custom...)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("liability_filter_pill_row")
        ) {
            PrimaryLiabilityFilterPill(
                label = ActiveLiabilityBucket.ALL.labelFa,
                count = filterResult.totalCountAll,
                icon = Icons.Default.Apps,
                accentColor = MaterialTheme.colorScheme.primary,
                selected = selectedFilter is ActiveLiabilityFilterSelection.All,
                onClick = { onSelectFilter(ActiveLiabilityFilterSelection.All) },
                testTagName = "liability_filter_pill_all"
            )

            PrimaryLiabilityFilterPill(
                label = ActiveLiabilityBucket.MORTGAGE.labelFa,
                count = filterResult.mortgageCount,
                icon = Icons.Default.HomeWork,
                accentColor = Color(ActiveLiabilityBucket.MORTGAGE.accentColorHex),
                selected = selectedFilter is ActiveLiabilityFilterSelection.Mortgage,
                onClick = {
                    val next = if (selectedFilter is ActiveLiabilityFilterSelection.Mortgage) {
                        ActiveLiabilityFilterSelection.All
                    } else {
                        ActiveLiabilityFilterSelection.Mortgage
                    }
                    onSelectFilter(next)
                },
                testTagName = "liability_filter_pill_mortgage"
            )

            PrimaryLiabilityFilterPill(
                label = ActiveLiabilityBucket.PERSONAL.labelFa,
                count = filterResult.personalCount,
                icon = Icons.Default.AccountBalanceWallet,
                accentColor = Color(ActiveLiabilityBucket.PERSONAL.accentColorHex),
                selected = selectedFilter is ActiveLiabilityFilterSelection.Personal,
                onClick = {
                    val next = if (selectedFilter is ActiveLiabilityFilterSelection.Personal) {
                        ActiveLiabilityFilterSelection.All
                    } else {
                        ActiveLiabilityFilterSelection.Personal
                    }
                    onSelectFilter(next)
                },
                testTagName = "liability_filter_pill_personal"
            )

            PrimaryLiabilityFilterPill(
                label = ActiveLiabilityBucket.CREDIT_CARD.labelFa,
                count = filterResult.creditCardCount,
                icon = Icons.Default.CreditCard,
                accentColor = Color(ActiveLiabilityBucket.CREDIT_CARD.accentColorHex),
                selected = selectedFilter is ActiveLiabilityFilterSelection.CreditCard,
                onClick = {
                    val next = if (selectedFilter is ActiveLiabilityFilterSelection.CreditCard) {
                        ActiveLiabilityFilterSelection.All
                    } else {
                        ActiveLiabilityFilterSelection.CreditCard
                    }
                    onSelectFilter(next)
                },
                testTagName = "liability_filter_pill_credit_card"
            )

            // User-created custom category pills
            extraCustomCategories.forEach { cat ->
                val isSelected = selectedFilter is ActiveLiabilityFilterSelection.CustomCategory &&
                    selectedFilter.categoryId == cat.id
                val catAccent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(cat.colorHex))
                val count = filterResult.customCategoryCounts[cat.id] ?: 0
                PrimaryLiabilityFilterPill(
                    label = cat.name,
                    count = count,
                    icon = loanCategoryIconVector(cat.iconKeyEnum),
                    accentColor = catAccent,
                    selected = isSelected,
                    onClick = {
                        val next = if (isSelected) {
                            ActiveLiabilityFilterSelection.All
                        } else {
                            ActiveLiabilityFilterSelection.CustomCategory(cat.id)
                        }
                        onSelectFilter(next)
                    },
                    testTagName = "liability_filter_pill_custom_${cat.id}"
                )
            }

            if (onOpenCategoryManager != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(0.9.dp, ext.cardBorderTop),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .tarazinoPressScale(scaleDown = 0.95f, onClick = onOpenCategoryManager)
                        .testTag("liability_filter_manage_categories_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "مدیریت دسته‌بندی وام‌ها",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "مدیریت دسته‌ها",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Live Filtered Summary & Instant Sort Controls Bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.42f else 0.55f),
            border = BorderStroke(0.8.dp, ext.cardBorderTop),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("liability_filter_summary_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val countFa = PersianCurrencyEngine.toPersianDigits(filterResult.filteredEntries.size.toString())
                    val scopeWord = if (activeOnly) "بدهی فعال" else "پرونده بدهی"
                    Text(
                        text = "$countFa $scopeWord • ${PersianCurrencyEngine.toPersianDigits(filterResult.filteredUnpaidInstallmentsCount.toString())} قسط باقیمانده",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "مانده: ${PersianCurrencyEngine.formatAmount(filterResult.filteredTotalRemainingToman, currencyUnit, privacyMasked)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Active-only vs. All toggle chip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeOnly) {
                            ext.positive.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (activeOnly) ext.positive.copy(alpha = 0.45f) else ext.cardBorderTop
                        ),
                        modifier = Modifier
                            .tarazinoPressScale(scaleDown = 0.94f, onClick = { onToggleActiveOnly(!activeOnly) })
                            .testTag("liability_active_only_toggle_btn")
                    ) {
                        Text(
                            text = if (activeOnly) "فقط فعال" else "همه",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (activeOnly) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }

                    // 1-tap Sort Cycle Chip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .tarazinoPressScale(
                                scaleDown = 0.94f,
                                onClick = {
                                    val entries = ActiveLiabilitySortMode.entries
                                    val nextIdx = (entries.indexOf(sortMode) + 1) % entries.size
                                    onSelectSortMode(entries[nextIdx])
                                }
                            )
                            .testTag("liability_sort_cycle_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "تغییر ترتیب مرتب‌سازی بدهی‌ها",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = sortMode.labelFa,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryLiabilityFilterPill(
    label: String,
    count: Int,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val ext = LocalTarazinoColors.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.86f else 0.98f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_container_$testTagName"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_content_$testTagName"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else accentColor.copy(alpha = 0.34f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_border_$testTagName"
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 0.9.dp, color = borderColor),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .tarazinoPressScale(scaleDown = 0.95f, onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White.copy(alpha = 0.22f)
                        else accentColor.copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = PersianCurrencyEngine.toPersianDigits(count.toString()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) Color.White else accentColor
                )
            }
        }
    }
}

/**
 * Friendly empty-state card displayed when a category filter pill returns zero active liabilities.
 */
@Composable
fun ActiveLiabilityFilteredEmptyCard(
    categoryLabelFa: String,
    activeOnly: Boolean,
    onResetFilter: () -> Unit,
    onAddNewLiability: () -> Unit,
    modifier: Modifier = Modifier
) {
    TarazinoGlassCard(
        cornerRadius = 20.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("liability_filtered_empty_card")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FilterListOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = if (activeOnly) {
                    "هیچ بدهی فعالی در دسته «$categoryLabelFa» وجود ندارد."
                } else {
                    "هیچ وام یا پرونده‌ای در دسته «$categoryLabelFa» ثبت نشده است."
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onResetFilter,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("liability_empty_reset_filter_btn")
                ) {
                    Text("نمایش همه", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onAddNewLiability,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("liability_empty_add_loan_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت وام جدید", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
