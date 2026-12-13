package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.domain.ZeroBasedBudgetPlan
import com.example.domain.ZeroBasedBudgetPreset
import com.example.domain.ZeroBasedBudgetingEngine
import com.example.ui.theme.LocalTarazinoColors

/**
 * Full-Screen Automated Zero-Based Budgeting Calculator Studio Dialog.
 * Allows precise Toman income entry, full side-by-side inspection of all Needs, Wants, and
 * Debt Repayment line items, clipboard export, and one-tap application to the Monthly Budget.
 */
@Composable
fun ZeroBasedBudgetCalculatorDialog(
    initialIncomeToman: Long,
    initialPreset: ZeroBasedBudgetPreset = ZeroBasedBudgetPreset.AUTO_SMART,
    initialCustomPercents: Triple<Int, Int, Int>? = null,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    recurringBills: List<RecurringBillEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onApplyZeroBasedPlan: (ZeroBasedBudgetPlan) -> Unit,
    onShowToast: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var draftIncomeToman by remember { mutableLongStateOf(initialIncomeToman.coerceAtLeast(1_000_000L)) }
    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var customPercents by remember { mutableStateOf(initialCustomPercents) }

    val plan = remember(
        draftIncomeToman,
        obligations,
        installments,
        recurringBills,
        selectedPreset,
        customPercents
    ) {
        ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = draftIncomeToman,
            obligations = obligations,
            installments = installments,
            recurringBills = recurringBills,
            preset = selectedPreset,
            customPercentages = customPercents
        )
    }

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
                    .testTag("zbb_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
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
                                    .testTag("zbb_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن استودیوی بودجه صفرمبنا"
                                )
                            }
                            Column {
                                Text(
                                    text = "استودیوی بودجه‌بندی صفرمبنا",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${plan.monthLabelFa} • تخصیص ۱۰۰٪ درآمد (مانده: ۰)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val text = buildShareableZeroBasedSummary(plan)
                                clipboard.setText(AnnotatedString(text))
                                onShowToast?.invoke("برنامه بودجه صفرمبنا در حافظه کپی شد.")
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "کپی خلاصه بودجه صفرمبنا",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Exact Money Input Field
                        item(key = "zbb_modal_income_card") {
                            TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "درآمد خالص ماهانه (تومان)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        TarazinoStatusPill(
                                            text = "مانده تخصیص‌نیافته: ۰ ✓",
                                            accentColor = ext.positive
                                        )
                                    }

                                    MoneyInputField(
                                        labelFa = "مبلغ دقیق درآمد ماهانه",
                                        amountToman = draftIncomeToman,
                                        onAmountChange = { draftIncomeToman = it.coerceAtLeast(0L) },
                                        currencyUnit = currencyUnit,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTagName = "zbb_modal_income_input"
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ZeroBasedBudgetPreset.entries.forEach { preset ->
                                            val selected = selectedPreset == preset && customPercents == null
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
                                                        selectedPreset = preset
                                                        customPercents = null
                                                    }
                                            ) {
                                                Text(
                                                    text = preset.labelFa,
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

                                    ZeroBasedProportionalAllocationBar(
                                        needsPct = plan.needsBucket.targetPercent,
                                        wantsPct = plan.wantsBucket.targetPercent,
                                        debtPct = plan.debtBucket.targetPercent
                                    )

                                    Text(
                                        text = plan.statusHeadlineFa,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Debt Coverage KPI Strip
                        item(key = "zbb_modal_debt_kpis") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "اقساط الزامی این ماه",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatZbbMoney(plan.mandatoryMonthlyDebtDueToman, currencyUnit, privacyMasked),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ext.positive.copy(alpha = 0.12f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "مازاد تسویه زودهنگام",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.positive
                                        )
                                        Text(
                                            text = formatZbbMoney(plan.extraDebtPayoffSurplusToman, currencyUnit, privacyMasked),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                            color = ext.positive
                                        )
                                    }
                                }
                            }
                        }

                        // All 3 Buckets Expanded by Default in Full-Screen Studio
                        items(
                            items = plan.buckets,
                            key = { "modal_bucket_${it.type.id}" }
                        ) { bucket ->
                            ZeroBasedBucketCardItem(
                                bucket = bucket,
                                isExpanded = true,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onToggleExpand = {},
                                onSliderChange = { newPct ->
                                    customPercents = ZeroBasedBudgetingEngine.rebalancePercentages(
                                        editedBucket = bucket.type,
                                        newPercent = newPct,
                                        currentNeedsPct = plan.needsBucket.targetPercent,
                                        currentWantsPct = plan.wantsBucket.targetPercent,
                                        currentDebtPct = plan.debtBucket.targetPercent
                                    )
                                }
                            )
                        }

                        item(key = "zbb_modal_bottom_space") {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // Sticky Bottom Apply CTA
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onApplyZeroBasedPlan(plan) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                                .height(50.dp)
                                .testTag("zbb_modal_apply_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ذخیره و اعمال در دسته‌های بودجه ${plan.monthLabelFa}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildShareableZeroBasedSummary(plan: ZeroBasedBudgetPlan): String {
    val sb = StringBuilder()
    sb.appendLine("برنامه بودجه‌بندی صفرمبنا ترازینو — ${plan.monthLabelFa}")
    sb.appendLine("درآمد ماهانه: ${plan.monthlyIncomeToman} تومان | مانده تخصیص‌نیافته: ${plan.unassignedToman} تومان")
    plan.buckets.forEach { bucket ->
        sb.appendLine()
        sb.appendLine("• ${bucket.type.labelFa} (${bucket.targetPercent}٪): ${bucket.allocatedToman} تومان")
        bucket.lineItems.forEach { item ->
            sb.appendLine("  - ${item.titleFa}: ${item.allocatedToman} تومان (${item.shareOfIncomePercent}٪)")
        }
    }
    return sb.toString().trim()
}
