package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import com.example.domain.RecurringBillDueStatus
import com.example.domain.RecurringMonthlyBillProgressItem
import com.example.domain.RecurringMonthlyBillsBudgetImpactReport
import com.example.domain.RecurringMonthlyBillsEngine
import com.example.ui.theme.LocalTarazinoColors

fun recurringBillCategoryIcon(category: RecurringBillCategory): ImageVector {
    return when (category) {
        RecurringBillCategory.RENT_HOUSING -> Icons.Default.Home
        RecurringBillCategory.SUBSCRIPTION -> Icons.Default.LiveTv
        RecurringBillCategory.UTILITIES_INTERNET -> Icons.Default.Router
        RecurringBillCategory.BUILDING_HOA -> Icons.Default.Apartment
        RecurringBillCategory.INSURANCE_EDUCATION -> Icons.Default.School
        RecurringBillCategory.OTHER_BILL -> Icons.Default.ReceiptLong
    }
}

/**
 * Dedicated section for managing recurring monthly bills (rent, subscriptions, fixed utilities,
 * HOA charges, insurance/tuition) that automatically subtracts active commitments from the
 * projected monthly budget to ensure financial planning accuracy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringMonthlyBillsSection(
    yearMonthJalali: String,
    recurringBills: List<RecurringBillEntity>,
    grossProjectedBudgetToman: Long,
    actualVariableCategorySpentToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveRecurringBill: (
        id: Long,
        title: String,
        category: RecurringBillCategory,
        amountToman: Long,
        billingCycle: RecurringBillingCycle,
        dueDayOfMonth: Int,
        isActive: Boolean,
        autoDeductFromBudget: Boolean,
        isPaidThisMonth: Boolean,
        notes: String
    ) -> Unit,
    onToggleBillAutoDeduct: (billId: Long, autoDeduct: Boolean) -> Unit,
    onToggleBillActive: (billId: Long, active: Boolean) -> Unit,
    onToggleBillPaidForMonth: (billId: Long, yearMonthJalali: String, markPaid: Boolean) -> Unit,
    onDeleteRecurringBill: (billId: Long) -> Unit,
    onCreateStarterRecurringBills: (yearMonthJalali: String) -> Unit,
    patternReport: com.example.domain.RecurringPatternDetectionReport? = null,
    onAcceptPatternSuggestion: (com.example.domain.RecurringTransactionPatternSuggestion) -> Unit = {},
    onAcceptAllPatternSuggestions: () -> Unit = {},
    onDismissPatternSuggestion: (String) -> Unit = {},
    onRestoreDismissedPatterns: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extColors = LocalTarazinoColors.current
    val today = remember {
        JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
    }

    val impactReport = remember(
        yearMonthJalali,
        recurringBills,
        grossProjectedBudgetToman,
        actualVariableCategorySpentToman,
        today.day
    ) {
        RecurringMonthlyBillsEngine.buildBudgetImpactReport(
            yearMonthJalali = yearMonthJalali,
            bills = recurringBills,
            grossProjectedBudgetToman = grossProjectedBudgetToman,
            actualVariableCategorySpentToman = actualVariableCategorySpentToman,
            todayDayOfMonth = today.day
        )
    }

    var selectedCategoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var editingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var isAddBillDialogOpen by rememberSaveable { mutableStateOf(false) }
    var deletingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }

    val filteredItems = remember(impactReport.items, selectedCategoryFilter) {
        if (selectedCategoryFilter == null) {
            impactReport.items
        } else {
            impactReport.items.filter { it.entity.category == selectedCategoryFilter }
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = extColors.dockSurface,
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                    extColors.cardBorderBottom
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recurring_monthly_bills_section")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Section Header + Add Bill Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventRepeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "مدیریت قبوض، اجاره و اشتراک‌های ثابت ماهانه",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "کسر خودکار تعهدات ثابت از بودجه پیش‌بینی‌شده برای دقت ۱۰۰٪ برنامه‌ریزی مالی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        editingBill = null
                        isAddBillDialogOpen = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = ButtonDefaults.ContentPadding,
                    modifier = Modifier.testTag("recurring_bills_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "قبض/اشتراک",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Projected Budget Automatic Subtraction Waterfall Card
            ProjectedBudgetWaterfallCard(
                report = impactReport,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )

            // Automated Database Recurring Pattern Detection & Suggestions Workflow
            if (patternReport != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AutomatedRecurringPatternSuggestionsCard(
                    report = patternReport,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    onAcceptSuggestion = onAcceptPatternSuggestion,
                    onCustomizeSuggestion = { suggestion ->
                        editingBill = suggestion.toDraftRecurringBillEntity(yearMonthJalali)
                        isAddBillDialogOpen = true
                    },
                    onDismissSuggestion = onDismissPatternSuggestion,
                    onAcceptAllSuggestions = onAcceptAllPatternSuggestions,
                    onRestoreDismissedSuggestions = onRestoreDismissedPatterns
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Category Filter Chips
            if (recurringBills.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = {
                            Text(
                                text = "همه (${PersianCurrencyEngine.toPersianDigits(recurringBills.size.toString())})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("recurring_bills_filter_all")
                    )

                    RecurringBillCategory.entries.forEach { cat ->
                        val count = recurringBills.count { it.categoryEnum == cat }
                        if (count > 0) {
                            val catColor = Color(cat.colorHex)
                            FilterChip(
                                selected = selectedCategoryFilter == cat.name,
                                onClick = {
                                    selectedCategoryFilter =
                                        if (selectedCategoryFilter == cat.name) null else cat.name
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = recurringBillCategoryIcon(cat),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${cat.shortBadgeFa} (${PersianCurrencyEngine.toPersianDigits(count.toString())})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.18f),
                                    selectedLabelColor = catColor
                                ),
                                modifier = Modifier.testTag("recurring_bills_filter_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Empty State or Recurring Bills List
            if (recurringBills.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, extColors.cardBorderTop),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_bills_empty_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventRepeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "هنوز قبض یا اشتراک ثابت ماهانه‌ای ثبت نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "اجاره خانه، شارژ ساختمان، اینترنت و اشتراک‌های ماهانه را ثبت کنید تا به طور خودکار از بودجه پیش‌بینی‌شده کسر شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onCreateStarterRecurringBills(yearMonthJalali) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("recurring_bills_seed_starter_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "قبوض نمونه",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = {
                                    editingBill = null
                                    isAddBillDialogOpen = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("recurring_bills_empty_add_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "ثبت اولین قبض",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredItems.forEach { item ->
                        RecurringBillItemCard(
                            item = item,
                            yearMonthJalali = yearMonthJalali,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onToggleAutoDeduct = { autoDeduct ->
                                onToggleBillAutoDeduct(item.entity.id, autoDeduct)
                            },
                            onToggleActive = { active ->
                                onToggleBillActive(item.entity.id, active)
                            },
                            onTogglePaidThisMonth = { markPaid ->
                                onToggleBillPaidForMonth(item.entity.id, yearMonthJalali, markPaid)
                            },
                            onEdit = {
                                editingBill = item.entity
                                isAddBillDialogOpen = true
                            },
                            onDelete = {
                                deletingBill = item.entity
                            }
                        )
                    }
                }
            }
        }
    }

    // Add / Edit Recurring Bill Modal Dialog
    if (isAddBillDialogOpen) {
        RecurringBillEditorDialog(
            initialBill = editingBill,
            yearMonthJalali = yearMonthJalali,
            grossProjectedBudgetToman = grossProjectedBudgetToman,
            currencyUnit = currencyUnit,
            onDismiss = {
                isAddBillDialogOpen = false
                editingBill = null
            },
            onConfirm = { id, title, cat, amount, cycle, dueDay, isActive, autoDeduct, isPaidThisMonth, notes ->
                onSaveRecurringBill(
                    id,
                    title,
                    cat,
                    amount,
                    cycle,
                    dueDay,
                    isActive,
                    autoDeduct,
                    isPaidThisMonth,
                    notes
                )
                isAddBillDialogOpen = false
                editingBill = null
            }
        )
    }

    // Delete Confirmation Dialog
    deletingBill?.let { billToDelete ->
        AlertDialog(
            onDismissRequest = { deletingBill = null },
            title = {
                Text(
                    text = "حذف قبض یا اشتراک ماهانه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "آیا از حذف «${billToDelete.title}» اطمینان دارید؟ با حذف این مورد، مبلغ معادل ماهانه آن به بودجه خالص قابل برنامه‌ریزی بازگردانده می‌شود.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecurringBill(billToDelete.id)
                        deletingBill = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_recurring_bill_btn")
                ) {
                    Text("حذف قبض", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBill = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectedBudgetWaterfallCard(
    report: RecurringMonthlyBillsBudgetImpactReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val extColors = LocalTarazinoColors.current
    val grossBudget = report.grossProjectedMonthlyBudgetToman
    val billsDeducted = report.autoDeductedRecurringBillsToman
    val netAfterBills = report.netProjectedBudgetAfterBillsToman
    val variableSpent = report.actualVariableCategorySpentToman
    val netRemainingSafe = report.netRemainingBudgetAfterBillsAndVariableToman

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (report.isCombinedExceedingProjectedBudget) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.48f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recurring_bills_budget_waterfall_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "معادله کسر خودکار از بودجه پیش‌بینی‌شده",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (report.isBillsExceedingProjectedBudget) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = "سهم تعهدات ثابت: ${PersianCurrencyEngine.toPersianDigits(report.billsShareOfProjectedBudgetPercent.toString())}٪",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (report.isBillsExceedingProjectedBudget) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 1: Gross Projected Budget
            WaterfallEquationRow(
                labelFa = "۱. بودجه کل پیش‌بینی‌شده ماه",
                amountToman = grossBudget,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked,
                accentColor = MaterialTheme.colorScheme.onSurface,
                prefixSymbol = "",
                testTag = "waterfall_gross_projected_budget"
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Row 2: Minus Auto-Deducted Recurring Bills
            WaterfallEquationRow(
                labelFa = "۲. کسر خودکار قبوض و اجاره ثابت (${PersianCurrencyEngine.toPersianDigits(report.autoDeductBillCount.toString())} مورد فعال)",
                amountToman = billsDeducted,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked,
                accentColor = Color(0xFFDAB978),
                prefixSymbol = "− ",
                testTag = "waterfall_auto_deducted_bills"
            )

            HorizontalDivider(
                color = extColors.cardBorderTop,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Row 3: Equals Net Spendable Projected Budget After Bills
            WaterfallEquationRow(
                labelFa = "۳. بودجه خالص قابل برنامه‌ریزی (پس از کسر قبوض ثابت)",
                amountToman = netAfterBills,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked,
                accentColor = MaterialTheme.colorScheme.primary,
                prefixSymbol = "= ",
                isHighlighted = true,
                testTag = "waterfall_net_projected_budget_after_bills"
            )

            if (variableSpent > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                WaterfallEquationRow(
                    labelFa = "۴. هزینه‌های متغیر ثبت‌شده در دسته‌های ماه جاری",
                    amountToman = variableSpent,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    accentColor = Color(0xFF4DA3B8),
                    prefixSymbol = "− ",
                    testTag = "waterfall_variable_category_spent"
                )
                Spacer(modifier = Modifier.height(6.dp))
                WaterfallEquationRow(
                    labelFa = if (report.projectedBudgetDeficitToman > 0L) {
                        "۵. کسری بودجه ماهانه (عبور قبوض + هزینه متغیر از سقف)"
                    } else {
                        "۵. مانده آزاد بودجه تا پایان ماه (پس از قبوض و هزینه‌ها)"
                    },
                    amountToman = if (report.projectedBudgetDeficitToman > 0L) {
                        report.projectedBudgetDeficitToman
                    } else {
                        netRemainingSafe
                    },
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    accentColor = if (report.projectedBudgetDeficitToman > 0L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        Color(0xFF35B8AB)
                    },
                    prefixSymbol = if (report.projectedBudgetDeficitToman > 0L) "! " else "= ",
                    testTag = "waterfall_net_remaining_safe_budget"
                )
            }

            // Stacked Visual Proportional Bar (Fixed Recurring Bills | Variable Spending | Net Remaining)
            if (grossBudget > 0L) {
                Spacer(modifier = Modifier.height(12.dp))
                val totalDenominator = maxOf(grossBudget, billsDeducted + variableSpent).coerceAtLeast(1L)
                val billsFraction = (billsDeducted.toFloat() / totalDenominator.toFloat()).coerceIn(0f, 1f)
                val variableFraction = (variableSpent.toFloat() / totalDenominator.toFloat())
                    .coerceIn(0f, (1f - billsFraction).coerceAtLeast(0f))
                val remainingFraction = (1f - billsFraction - variableFraction).coerceAtLeast(0f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (billsFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(billsFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Color(0xFFDAB978))
                        )
                    }
                    if (variableFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(variableFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Color(0xFF4DA3B8))
                        )
                    }
                    if (remainingFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(remainingFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Color(0xFF35B8AB))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WaterfallLegendDot(
                        color = Color(0xFFDAB978),
                        labelFa = "قبوض و اجاره ثابت (${
                            PersianCurrencyEngine.formatCompactAmount(
                                amountToman = billsDeducted,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        })"
                    )
                    if (variableSpent > 0L) {
                        WaterfallLegendDot(
                            color = Color(0xFF4DA3B8),
                            labelFa = "هزینه متغیر (${
                                PersianCurrencyEngine.formatCompactAmount(
                                    amountToman = variableSpent,
                                    unit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            })"
                        )
                    }
                    WaterfallLegendDot(
                        color = Color(0xFF35B8AB),
                        labelFa = "مانده آزاد (${
                            PersianCurrencyEngine.formatCompactAmount(
                                amountToman = netRemainingSafe,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        })"
                    )
                }
            }

            // Category Subtotal Badges (Rent/Housing, Subscriptions, Utilities/Other)
            if (report.autoDeductedRecurringBillsToman > 0L) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MiniSubtotalBadge(
                        titleFa = "اجاره و شارژ",
                        amountToman = report.rentAndHousingMonthlyToman,
                        color = Color(0xFF35B8AB),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                    MiniSubtotalBadge(
                        titleFa = "اشتراک‌ها",
                        amountToman = report.subscriptionsMonthlyToman,
                        color = Color(0xFFA794E8),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                    MiniSubtotalBadge(
                        titleFa = "قبوض و سایر",
                        amountToman = report.utilitiesAndOtherMonthlyToman,
                        color = Color(0xFF4DA3B8),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WaterfallEquationRow(
    labelFa: String,
    amountToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    accentColor: Color,
    prefixSymbol: String,
    isHighlighted: Boolean = false,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                } else {
                    Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                }
            )
            .testTag(testTag)
    ) {
        Text(
            text = labelFa,
            style = if (isHighlighted) {
                MaterialTheme.typography.labelLarge
            } else {
                MaterialTheme.typography.bodySmall
            },
            fontWeight = if (isHighlighted) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (isHighlighted) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = prefixSymbol + PersianCurrencyEngine.formatAmount(
                amountToman = amountToman,
                unit = currencyUnit,
                privacyMasked = privacyMasked
            ),
            style = if (isHighlighted) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.labelLarge
            },
            fontWeight = FontWeight.ExtraBold,
            color = accentColor
        )
    }
}

@Composable
private fun WaterfallLegendDot(
    color: Color,
    labelFa: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = labelFa,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MiniSubtotalBadge(
    titleFa: String,
    amountToman: Long,
    color: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.10f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            Text(
                text = titleFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = PersianCurrencyEngine.formatCompactAmount(
                    amountToman = amountToman,
                    unit = currencyUnit,
                    privacyMasked = privacyMasked
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringBillItemCard(
    item: RecurringMonthlyBillProgressItem,
    yearMonthJalali: String,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onToggleAutoDeduct: (Boolean) -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onTogglePaidThisMonth: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val extColors = LocalTarazinoColors.current
    val bill = item.entity
    val category = bill.categoryEnum
    val cycle = bill.billingCycleEnum
    val catColor = Color(category.colorHex)
    val statusColor = Color(item.dueStatus.colorHex)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (bill.isActive) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            0.9.dp,
            if (bill.isActive && bill.autoDeductFromBudget) {
                catColor.copy(alpha = 0.38f)
            } else {
                extColors.cardBorderTop
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recurring_bill_card_${bill.id}")
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(catColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = recurringBillCategoryIcon(category),
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = bill.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (bill.isActive) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = category.shortBadgeFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = catColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "سررسید: روز ${PersianCurrencyEngine.toPersianDigits(bill.dueDayOfMonth.toString())} هر ماه",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PersianCurrencyEngine.formatAmount(
                            amountToman = item.monthlyEquivalentToman,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (bill.isActive && bill.autoDeductFromBudget) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = if (cycle == RecurringBillingCycle.MONTHLY) {
                            "کسر ماهانه"
                        } else {
                            "${cycle.labelFa} (معادل ماهانه)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Status Badges Row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.dueStatus.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (bill.isActive && bill.autoDeductFromBudget && item.shareOfProjectedBudgetPercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(item.shareOfProjectedBudgetPercent.toString())}٪ از بودجه کل",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Auto-Deduct Toggle Chip
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (bill.autoDeductFromBudget) {
                        Color(0xFF35B8AB).copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (bill.autoDeductFromBudget) {
                            Color(0xFF35B8AB).copy(alpha = 0.45f)
                        } else {
                            extColors.cardBorderTop
                        }
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleAutoDeduct(!bill.autoDeductFromBudget) }
                        .testTag("recurring_bill_autodeduct_toggle_${bill.id}")
                ) {
                    Text(
                        text = if (bill.autoDeductFromBudget) {
                            "✓ کسر خودکار از بودجه: فعال"
                        } else {
                            "کسر خودکار از بودجه: غیرفعال"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (bill.autoDeductFromBudget) {
                            Color(0xFF35B8AB)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (bill.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bill.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons Bar: Mark Paid This Month | Active/Pause | Edit | Delete
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (item.isPaidForTargetMonth) {
                        Color(0xFF35B8AB).copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (item.isPaidForTargetMonth) {
                            Color(0xFF35B8AB).copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        }
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onTogglePaidThisMonth(!item.isPaidForTargetMonth) }
                        .testTag("recurring_bill_mark_paid_btn_${bill.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (item.isPaidForTargetMonth) {
                                Color(0xFF35B8AB)
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (item.isPaidForTargetMonth) {
                                "پرداخت‌شده در $yearMonthJalali"
                            } else {
                                "ثبت پرداخت این ماه"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (item.isPaidForTargetMonth) {
                                Color(0xFF35B8AB)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onToggleActive(!bill.isActive) },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("recurring_bill_toggle_active_btn_${bill.id}")
                    ) {
                        Icon(
                            imageVector = if (bill.isActive) {
                                Icons.Default.PauseCircleOutline
                            } else {
                                Icons.Default.PlayCircleOutline
                            },
                            contentDescription = if (bill.isActive) "تعلیق موقت قبض" else "فعال‌سازی قبض",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("recurring_bill_edit_btn_${bill.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش قبض یا اشتراک",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("recurring_bill_delete_btn_${bill.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف قبض یا اشتراک",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class QuickBillPreset(
    val titleFa: String,
    val category: RecurringBillCategory,
    val defaultAmountToman: Long,
    val defaultDueDay: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringBillEditorDialog(
    initialBill: RecurringBillEntity?,
    yearMonthJalali: String,
    grossProjectedBudgetToman: Long,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onConfirm: (
        id: Long,
        title: String,
        category: RecurringBillCategory,
        amountToman: Long,
        billingCycle: RecurringBillingCycle,
        dueDayOfMonth: Int,
        isActive: Boolean,
        autoDeductFromBudget: Boolean,
        isPaidThisMonth: Boolean,
        notes: String
    ) -> Unit
) {
    val draftKey = "${initialBill?.id ?: -1L}_${initialBill?.title.orEmpty()}_${initialBill?.amountToman ?: 0L}"
    var title by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.title ?: "")
    }
    var selectedCategory by remember(draftKey) {
        mutableStateOf(initialBill?.categoryEnum ?: RecurringBillCategory.RENT_HOUSING)
    }
    var selectedCycle by remember(draftKey) {
        mutableStateOf(initialBill?.billingCycleEnum ?: RecurringBillingCycle.MONTHLY)
    }
    var amountText by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.amountToman?.toString() ?: "12000000")
    }
    var dueDayText by rememberSaveable(draftKey) {
        mutableStateOf((initialBill?.dueDayOfMonth ?: 1).toString())
    }
    var isActive by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.isActive ?: true)
    }
    var autoDeductFromBudget by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.autoDeductFromBudget ?: true)
    }
    var isPaidThisMonth by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.lastPaidYearMonthJalali == yearMonthJalali && yearMonthJalali.isNotBlank())
    }
    var notes by rememberSaveable(draftKey) {
        mutableStateOf(initialBill?.notes ?: "")
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedAmountToman: Long = remember(amountText) {
        PersianCurrencyEngine.evaluateInlineMath(amountText) ?: 0L
    }
    val parsedDueDay: Int = remember(dueDayText) {
        (PersianCurrencyEngine.evaluateInlineMath(dueDayText) ?: 1L).toInt().coerceIn(1, 31)
    }
    val monthlyEquivalentPreview = remember(parsedAmountToman, selectedCycle) {
        val divisor = selectedCycle.divisorMonths.coerceAtLeast(1)
        ((parsedAmountToman.coerceAtLeast(0L) + divisor - 1) / divisor)
    }

    val quickPresets = remember {
        listOf(
            QuickBillPreset("اجاره‌بهای ماهانه آپارتمان", RecurringBillCategory.RENT_HOUSING, 12_000_000L, 1),
            QuickBillPreset("شارژ و نگهبانی ساختمان", RecurringBillCategory.BUILDING_HOA, 950_000L, 5),
            QuickBillPreset("اشتراک اینترنت فیبر نوری", RecurringBillCategory.UTILITIES_INTERNET, 680_000L, 10),
            QuickBillPreset("اشتراک فیلیمو / نماوا", RecurringBillCategory.SUBSCRIPTION, 450_000L, 15),
            QuickBillPreset("شهریه باشگاه ورزشی", RecurringBillCategory.INSURANCE_EDUCATION, 1_400_000L, 3)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    initialBill == null -> "ثبت قبض، اجاره یا اشتراک ثابت ماهانه"
                    initialBill.id == 0L -> "بررسی و ثبت الگوی پیشنهادی: ${initialBill.title}"
                    else -> "ویرایش تعهد ثابت: ${initialBill.title}"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Quick Presets Row
                if (initialBill == null) {
                    Text(
                        text = "الگوهای آماده تک‌کلیکی:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        quickPresets.forEach { preset ->
                            FilterChip(
                                selected = title == preset.titleFa,
                                onClick = {
                                    title = preset.titleFa
                                    selectedCategory = preset.category
                                    amountText = preset.defaultAmountToman.toString()
                                    dueDayText = preset.defaultDueDay.toString()
                                    selectedCycle = RecurringBillingCycle.MONTHLY
                                },
                                label = {
                                    Text(
                                        text = preset.titleFa,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("عنوان قبض یا اشتراک (مثلاً اجاره آپارتمان)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_bill_title_input")
                )

                // Category Picker
                Text(
                    text = "نوع تعهد ثابت:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RecurringBillCategory.entries.forEach { cat ->
                        val catColor = Color(cat.colorHex)
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = recurringBillCategoryIcon(cat),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = cat.shortBadgeFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catColor.copy(alpha = 0.18f),
                                selectedLabelColor = catColor
                            )
                        )
                    }
                }

                // Billing Cycle Selector
                Text(
                    text = "دوره پرداخت:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RecurringBillingCycle.entries.forEach { cycle ->
                        FilterChip(
                            selected = selectedCycle == cycle,
                            onClick = { selectedCycle = cycle },
                            label = {
                                Text(
                                    text = cycle.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Amount & Due Day Inputs
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMessage = null
                        },
                        label = { Text("مبلغ دوره (تومان)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("recurring_bill_amount_input")
                    )

                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = {
                            dueDayText = it
                            errorMessage = null
                        },
                        label = { Text("روز سررسید (۱-۳۱)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("recurring_bill_due_day_input")
                    )
                }

                // Live Monthly Subtraction Preview Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "کسر خودکار ماهانه از بودجه پیش‌بینی‌شده: ${
                                PersianCurrencyEngine.formatAmount(
                                    amountToman = monthlyEquivalentPreview,
                                    unit = currencyUnit
                                )
                            }",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (grossProjectedBudgetToman > 0L) {
                            val remainingPreview = (grossProjectedBudgetToman - monthlyEquivalentPreview)
                                .coerceAtLeast(0L)
                            Text(
                                text = "بودجه خالص باقیمانده پس از کسر این مورد: ${
                                    PersianCurrencyEngine.formatAmount(
                                        amountToman = remainingPreview,
                                        unit = currencyUnit
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Auto-Deduct Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "کسر خودکار از بودجه پیش‌بینی‌شده",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مبلغ ماهانه این قبض را از سقف بودجه ماهانه کسر کن",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoDeductFromBudget,
                        onCheckedChange = { autoDeductFromBudget = it },
                        modifier = Modifier.testTag("recurring_bill_autodeduct_switch")
                    )
                }

                // Paid This Month Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "پرداخت‌شده در ماه جاری ($yearMonthJalali)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "علامت‌گذاری به عنوان تسویه‌شده برای این ماه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isPaidThisMonth,
                        onCheckedChange = { isPaidThisMonth = it }
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات اختیاری (شماره اشتراک یا حساب صاحب‌خانه)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_bill_notes_input")
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validationError = RecurringMonthlyBillsEngine.validateRecurringBillInput(
                        title = title,
                        amountToman = parsedAmountToman,
                        dueDayOfMonth = parsedDueDay
                    )
                    if (validationError != null) {
                        errorMessage = validationError
                    } else {
                        onConfirm(
                            initialBill?.id ?: 0L,
                            title.trim(),
                            selectedCategory,
                            parsedAmountToman,
                            selectedCycle,
                            parsedDueDay,
                            isActive,
                            autoDeductFromBudget,
                            isPaidThisMonth,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("recurring_bill_save_confirm_btn")
            ) {
                Text(
                    text = if (initialBill == null) "ثبت و کسر از بودجه" else "ذخیره تغییرات",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
