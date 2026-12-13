package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.DebtCategoryPieChartEngine
import com.example.domain.DebtPieGroupingMode
import com.example.domain.DebtPieMetricMode
import com.example.domain.DebtPieVisualStyle
import com.example.ui.theme.LocalTarazinoColors

/**
 * Full-Screen Dynamic Category-Wise Debt & Installment Distribution Pie Chart Studio Modal.
 *
 * Gives users deep financial visibility with a larger interactive pie/donut canvas, live category
 * legend filtering, per-slice KPI breakdown, and individual loan drill-down rows.
 */
@Composable
fun DebtCategoryDistributionPieChartDialog(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    initialMetricMode: DebtPieMetricMode = DebtPieMetricMode.REMAINING_DEBT,
    initialGroupingMode: DebtPieGroupingMode = DebtPieGroupingMode.CUSTOM_LOAN_CATEGORY,
    initialVisualStyle: DebtPieVisualStyle = DebtPieVisualStyle.DONUT,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenObligationInTree: ((ObligationEntity, EntityCategory?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current

    var metricMode by remember { mutableStateOf(initialMetricMode) }
    var groupingMode by remember { mutableStateOf(initialGroupingMode) }
    var visualStyle by remember { mutableStateOf(initialVisualStyle) }
    var hiddenKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSliceKey by remember { mutableStateOf<String?>(null) }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("debt_pie_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("debt_pie_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن نمای کامل نمودار"
                                )
                            }
                            Column {
                                Text(
                                    text = "تحلیل دایره‌ای توزیع بدهی و اقساط",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.currentMonthLabelFa} • تفکیک پویا بر اساس دسته‌بندی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                visualStyle = if (visualStyle == DebtPieVisualStyle.DONUT) {
                                    DebtPieVisualStyle.FULL_PIE
                                } else {
                                    DebtPieVisualStyle.DONUT
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (visualStyle == DebtPieVisualStyle.DONUT) {
                                    Icons.Default.PieChart
                                } else {
                                    Icons.Default.DonutLarge
                                },
                                contentDescription = "تغییر حالت دایره‌ای یا حلقه‌ای",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Metric & Grouping Controls
                        item(key = "modal_pie_controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DebtPieGroupingMode.entries.forEach { gMode ->
                                        val selected = groupingMode == gMode
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    groupingMode = gMode
                                                    hiddenKeys = emptySet()
                                                    selectedSliceKey = null
                                                }
                                        ) {
                                            Text(
                                                text = gMode.labelFa,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Large Interactive Pie Canvas
                        item(key = "modal_pie_canvas_card") {
                            TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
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
                                            ?: "${report.totalObligationsCount} پرونده",
                                        centerAccent = activeSlice?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary,
                                        chartSize = 256.dp,
                                        onSelectSlice = { tappedKey ->
                                            selectedSliceKey = if (tappedKey == selectedSliceKey) null else tappedKey
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = report.concentrationHeadlineFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Selected Slice Tooltip & Nested Obligations List
                        if (activeSlice != null) {
                            item(key = "modal_selected_slice_tooltip") {
                                DebtPieSliceTooltipCard(
                                    slice = activeSlice,
                                    metricMode = report.metricMode,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            }

                            if (activeSlice.topObligations.isNotEmpty()) {
                                item(key = "modal_slice_obs_header") {
                                    Text(
                                        text = "پرونده‌های زیرمجموعه «${activeSlice.labelFa}»",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                }

                                items(
                                    items = activeSlice.topObligations,
                                    key = { "slice_ob_${it.obligationId}" }
                                ) { obPreview ->
                                    val entity = obligationById[obPreview.obligationId]
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(enabled = entity != null && onOpenObligationInTree != null) {
                                                if (entity != null && onOpenObligationInTree != null) {
                                                    onDismiss()
                                                    onOpenObligationInTree(
                                                        entity,
                                                        counterpartyById[entity.counterpartyId]?.categoryEnum
                                                    )
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = obPreview.title,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${obPreview.counterpartyName} • ${obPreview.unpaidInstallmentsCount} قسط مانده",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatPieCurrency(
                                                        obPreview.metricAmountToman,
                                                        currencyUnit,
                                                        privacyMasked
                                                    ),
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = Color(activeSlice.colorHex)
                                                )
                                                if (obPreview.overdueCount > 0) {
                                                    Text(
                                                        text = "${obPreview.overdueCount} معوقه",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = ext.danger
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Full Interactive Legend
                        item(key = "modal_legend_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تمامی دسته‌ها (${report.allLegendSlices.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                )
                                if (hiddenKeys.isNotEmpty()) {
                                    TextButton(onClick = { hiddenKeys = emptySet() }) {
                                        Text("نمایش همه")
                                    }
                                }
                            }
                        }

                        items(
                            items = report.allLegendSlices,
                            key = { "modal_legend_${it.key}" }
                        ) { slice ->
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

                        item(key = "modal_pie_bottom_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}
