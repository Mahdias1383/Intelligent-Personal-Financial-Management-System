package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.SavingsGoalCategory
import com.example.data.SavingsGoalEntity
import com.example.domain.CustomSavingsGoalProgress
import com.example.domain.CustomSavingsGoalsEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

fun savingsGoalIconVector(category: SavingsGoalCategory): ImageVector = when (category) {
    SavingsGoalCategory.EMERGENCY_FUND -> Icons.Default.Shield
    SavingsGoalCategory.HOME_DEPOSIT -> Icons.Default.Home
    SavingsGoalCategory.TRAVEL -> Icons.Default.FlightTakeoff
    SavingsGoalCategory.VEHICLE -> Icons.Default.DirectionsCar
    SavingsGoalCategory.EDUCATION -> Icons.Default.School
    SavingsGoalCategory.GOLD_INVESTMENT -> Icons.Default.AutoAwesome
    SavingsGoalCategory.CUSTOM -> Icons.Default.Star
}

@Composable
fun CustomSavingsGoalEditorDialog(
    initialGoal: SavingsGoalEntity?,
    budgetCategories: List<BudgetCategoryEntity>,
    availableBudgetSurplusToman: Long = 0L,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        category: SavingsGoalCategory,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionTargetToman: Long,
        linkedBudgetCategoryId: Long?,
        notes: String,
        targetDateJalali: String
    ) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val isEditing = initialGoal != null
    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }

    var selectedCategory by remember(initialGoal) {
        mutableStateOf(initialGoal?.categoryEnum ?: SavingsGoalCategory.EMERGENCY_FUND)
    }
    var titleInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.title ?: "")
    }
    var targetInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.targetAmountToman?.toString() ?: "")
    }
    var savedInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.savedAmountToman?.toString() ?: "0")
    }
    var targetDateInput by remember(initialGoal, todayJalali) {
        mutableStateOf(
            initialGoal?.targetDateJalali?.takeIf {
                it.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(it)
            } ?: JalaliCalendarEngine.addJalaliMonths(todayJalali, 6)
        )
    }
    var monthlyInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.monthlyContributionTargetToman?.takeIf { it > 0L }?.toString() ?: "")
    }
    var linkedBudgetId by remember(initialGoal) {
        mutableStateOf(initialGoal?.linkedBudgetCategoryId)
    }
    var notesInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.notes ?: "")
    }
    var showDatePickerModal by remember { mutableStateOf(false) }
    var includeAvailableBudgetSurplusInPreview by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedTarget = targetInput.toLongOrNull() ?: 0L
    val parsedSaved = savedInput.toLongOrNull() ?: 0L
    val linkedCategorySurplus = remember(linkedBudgetId, budgetCategories) {
        val cat = budgetCategories.firstOrNull { it.id == linkedBudgetId }
        cat?.let { (it.monthlyLimitToman - it.actualSpentToman).coerceAtLeast(0L) } ?: 0L
    }
    val extraAvailableFunds = if (includeAvailableBudgetSurplusInPreview) {
        if (linkedBudgetId != null && linkedCategorySurplus > 0L) linkedCategorySurplus else availableBudgetSurplusToman
    } else {
        0L
    }

    val liveSaveToReach = remember(parsedTarget, parsedSaved, extraAvailableFunds, targetDateInput, todayJalali) {
        CustomSavingsGoalsEngine.calculateSaveToReachRequirements(
            targetAmountToman = parsedTarget,
            currentAvailableFundsToman = parsedSaved + extraAvailableFunds,
            targetDateJalali = targetDateInput,
            todayJalali = todayJalali
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "ویرایش هدف پس‌انداز و تاریخ هدف" else "تعریف هدف پس‌انداز با تاریخ هدف",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = "دسته‌بندی هدف:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SavingsGoalCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        val accent = Color(cat.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedCategory = cat
                                if (!isEditing && titleInput.isBlank()) {
                                    titleInput = cat.labelFa
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = savingsGoalIconVector(cat),
                                    contentDescription = cat.labelFa,
                                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = cat.labelFa.substringBefore(" و "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.2f),
                                selectedLabelColor = accent
                            ),
                            modifier = Modifier.testTag("savings_goal_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = {
                        titleInput = it
                        errorMsg = null
                    },
                    label = { Text("عنوان هدف (مثلاً صندوق اضطراری، سفر، لپ‌تاپ)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_title_input")
                )

                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { raw ->
                        targetInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        errorMsg = null
                    },
                    label = { Text("مبلغ هدف کل (تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_target_input")
                )

                // Target Date Selector (Jalali / Shamsi Calendar) + Quick Horizon Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "تاریخ هدف تحقق (تقویم شمسی):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showDatePickerModal = true }
                            .testTag("savings_goal_target_date_picker_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "انتخاب تاریخ هدف",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column {
                                    Text(
                                        text = JalaliCalendarEngine.formatJalaliVerbose(targetDateInput),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${PersianCurrencyEngine.toPersianDigits(liveSaveToReach.daysRemaining.toString())} روز مانده (${
                                            PersianCurrencyEngine.toPersianDigits(targetDateInput)
                                        })",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = "تغییر تاریخ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Quick Target Date Horizon Chips (+1M, +3M, +6M, +12M)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            1 to "۱ ماه دیگر",
                            3 to "۳ ماه دیگر",
                            6 to "۶ ماه دیگر",
                            12 to "۱ سال دیگر"
                        ).forEach { (months, label) ->
                            val candidateDate = JalaliCalendarEngine.addJalaliMonths(todayJalali, months)
                            val isSelectedHorizon = targetDateInput == candidateDate
                            FilterChip(
                                selected = isSelectedHorizon,
                                onClick = {
                                    targetDateInput = candidateDate
                                    errorMsg = null
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelectedHorizon) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.testTag("savings_goal_horizon_${months}m")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = savedInput,
                        onValueChange = { raw ->
                            savedInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                            errorMsg = null
                        },
                        label = { Text("موجودی فعلی هدف") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_goal_saved_input")
                    )
                    OutlinedTextField(
                        value = monthlyInput,
                        onValueChange = { raw ->
                            monthlyInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                            errorMsg = null
                        },
                        label = { Text("سهم ماهانه دلخواه") },
                        placeholder = {
                            if (liveSaveToReach.requiredMonthlySaveToman > 0L) {
                                Text(
                                    text = PersianCurrencyEngine.toPersianDigits(
                                        liveSaveToReach.requiredMonthlySaveToman.toString()
                                    ),
                                    fontSize = 11.sp
                                )
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_goal_monthly_input")
                    )
                }

                // Live 'Save-to-Reach' Daily & Monthly Requirement Preview Card
                if (parsedTarget > 0L) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.positive.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.38f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("savings_goal_live_save_to_reach_card")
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
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Today,
                                        contentDescription = null,
                                        tint = ext.positive,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "محاسبه پس‌انداز لازم تا تاریخ هدف",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (liveSaveToReach.requiredMonthlySaveToman > 0L) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ext.positive.copy(alpha = 0.2f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                monthlyInput = liveSaveToReach.requiredMonthlySaveToman.toString()
                                            }
                                            .testTag("apply_calculated_monthly_save_btn")
                                    ) {
                                        Text(
                                            text = "اعمال سهم ماهانه",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ext.positive,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                        Text(
                                            text = "پس‌انداز روزانه لازم",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${formatCompactPersianToman(liveSaveToReach.requiredDailySaveToman, false)} / روز",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ext.positive
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                        Text(
                                            text = "پس‌انداز ماهانه لازم",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${formatCompactPersianToman(liveSaveToReach.requiredMonthlySaveToman, false)} / ماه",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            if (availableBudgetSurplusToman > 0L || linkedCategorySurplus > 0L) {
                                val effectiveSurplus = if (linkedBudgetId != null && linkedCategorySurplus > 0L) {
                                    linkedCategorySurplus
                                } else {
                                    availableBudgetSurplusToman
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            includeAvailableBudgetSurplusInPreview = !includeAvailableBudgetSurplusInPreview
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "احتساب وجوه آزاد فعلی بودجه (${formatCompactPersianToman(effectiveSurplus, false)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (includeAvailableBudgetSurplusInPreview) "فعال ✓" else "اعمال در محاسبه",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (includeAvailableBudgetSurplusInPreview) ext.positive else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                if (budgetCategories.isNotEmpty()) {
                    Text(
                        text = "اتصال اختیاری به دسته بودجه (انتقال مازاد):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedBudgetId == null,
                            onClick = { linkedBudgetId = null },
                            label = { Text("بدون اتصال", style = MaterialTheme.typography.labelSmall) }
                        )
                        budgetCategories.distinctBy { it.name }.forEach { cat ->
                            val isLinked = linkedBudgetId == cat.id
                            FilterChip(
                                selected = isLinked,
                                onClick = { linkedBudgetId = if (isLinked) null else cat.id },
                                label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                                    selectedLabelColor = ext.positive
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("یادداشت اختیاری") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedMonthly = monthlyInput.toLongOrNull()
                        ?: liveSaveToReach.requiredMonthlySaveToman
                    val check = CustomSavingsGoalsEngine.validateSavingsGoalInput(
                        title = titleInput,
                        targetAmountToman = parsedTarget,
                        savedAmountToman = parsedSaved,
                        monthlyContributionToman = parsedMonthly,
                        targetDateJalali = targetDateInput
                    )
                    if (!check.isValid) {
                        errorMsg = check.errorMessageFa
                    } else {
                        onSave(
                            initialGoal?.id ?: 0L,
                            titleInput.trim(),
                            selectedCategory,
                            parsedTarget,
                            parsedSaved,
                            parsedMonthly,
                            linkedBudgetId,
                            notesInput.trim(),
                            targetDateInput
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("savings_goal_editor_save_btn")
            ) {
                Text(if (isEditing) "ذخیره تغییرات" else "ثبت هدف پس‌انداز", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("انصراف")
            }
        }
    )

    if (showDatePickerModal) {
        JalaliDatePickerModal(
            initialDateJalali = targetDateInput,
            onDismiss = { showDatePickerModal = false },
            onConfirmDate = { pickedDate ->
                targetDateInput = pickedDate
                showDatePickerModal = false
            }
        )
    }
}

@Composable
fun SavingsGoalContributionDialog(
    item: CustomSavingsGoalProgress,
    availableBudgetSurplusToman: Long,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onConfirmAddContribution: (deltaToman: Long) -> Unit,
    onConfirmSetSavedAmount: (newSavedToman: Long) -> Unit
) {
    val ext = LocalTarazinoColors.current
    var isAddMode by remember { mutableStateOf(true) }
    var amountInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedAmt = amountInput.toLongOrNull() ?: 0L
    val previewSaved = if (isAddMode) item.savedAmountToman + parsedAmt else parsedAmt
    val previewPct = ((previewSaved.toDouble() / item.targetAmountToman.coerceAtLeast(1L).toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 999)

    val previewSaveToReach = remember(previewSaved, item.targetAmountToman, item.targetDateJalali) {
        CustomSavingsGoalsEngine.calculateSaveToReachRequirements(
            targetAmountToman = item.targetAmountToman,
            currentAvailableFundsToman = previewSaved,
            targetDateJalali = item.targetDateJalali
        )
    }

    val sweepableSurplus = when {
        item.linkedBudgetRemainingToman > 0L -> minOf(
            item.linkedBudgetRemainingToman,
            item.remainingToTargetToman.coerceAtLeast(item.linkedBudgetRemainingToman)
        )
        availableBudgetSurplusToman > 0L -> minOf(
            availableBudgetSurplusToman,
            item.remainingToTargetToman.coerceAtLeast(1L)
        )
        else -> 0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(item.entity.colorHex).copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = item.entity.title,
                        tint = Color(item.entity.colorHex),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "واریز به: ${item.entity.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "فعلی: ${PersianCurrencyEngine.formatAmount(item.savedAmountToman, currencyUnit)} از ${
                            PersianCurrencyEngine.formatAmount(item.targetAmountToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isAddMode,
                        onClick = {
                            isAddMode = true
                            amountInput = ""
                            errorMsg = null
                        },
                        leadingIcon = {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("افزودن واریزی", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !isAddMode,
                        onClick = {
                            isAddMode = false
                            amountInput = item.savedAmountToman.toString()
                            errorMsg = null
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("ویرایش کل موجودی", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        amountInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        errorMsg = null
                    },
                    label = {
                        Text(if (isAddMode) "مبلغ واریز جدید (تومان)" else "موجودی کل جدید هدف (تومان)")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_deposit_amount_input")
                )

                if (isAddMode) {
                    // 1-Tap Budget Surplus Sweep Button (Direct Available Funds Integration)
                    if (sweepableSurplus > 0L) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    amountInput = sweepableSurplus.toString()
                                    errorMsg = null
                                }
                                .testTag("savings_goal_sweep_budget_surplus_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = "انتقال از مازاد بودجه",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (item.linkedBudgetCategoryName != null && item.linkedBudgetRemainingToman > 0L) {
                                        "انتقال مازاد «${item.linkedBudgetCategoryName}»: ${
                                            formatCompactPersianToman(sweepableSurplus, false)
                                        }"
                                    } else {
                                        "انتقال از وجوه آزاد بودجه ماه: ${
                                            formatCompactPersianToman(sweepableSurplus, false)
                                        }"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            item.requiredDailySaveToReachToman.takeIf { it > 0L } to "سهم ۱ روز",
                            item.requiredMonthlySaveToReachToman.takeIf { it > 0L } to "سهم ۱ ماه",
                            1_000_000L to "+۱ میلیون",
                            5_000_000L to "+۵ میلیون"
                        ).forEach { (delta, label) ->
                            if (delta != null && delta > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.positive.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            amountInput = delta.toString()
                                            errorMsg = null
                                        }
                                ) {
                                    Text(
                                        text = "$label (${formatCompactPersianToman(delta, false)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.positive,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Progress & Updated Daily/Monthly Save-to-Reach Preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.positive.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "پیشرفت جدید هدف:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(previewPct.toString())}٪ (${
                                    formatCompactPersianToman(previewSaved, false)
                                })",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.positive
                            )
                        }
                        if (previewSaveToReach.remainingToSaveToman > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "نیاز جدید تا ${item.targetDateFormattedFa}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "روزی ${formatCompactPersianToman(previewSaveToReach.requiredDailySaveToman, false)} | ماهی ${
                                        formatCompactPersianToman(previewSaveToReach.requiredMonthlySaveToman, false)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                errorMsg?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isAddMode) {
                        if (parsedAmt <= 0L) {
                            errorMsg = "لطفاً مبلغ واریز را بیشتر از صفر وارد کنید."
                        } else {
                            onConfirmAddContribution(parsedAmt)
                        }
                    } else {
                        onConfirmSetSavedAmount(parsedAmt)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("savings_goal_deposit_confirm_btn")
            ) {
                Text(if (isAddMode) "ثبت واریز" else "ذخیره موجودی", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("انصراف")
            }
        }
    )
}
