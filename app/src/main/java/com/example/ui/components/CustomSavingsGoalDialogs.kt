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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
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
import com.example.core.CurrencyUnit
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
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        category: SavingsGoalCategory,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionTargetToman: Long,
        linkedBudgetCategoryId: Long?,
        notes: String
    ) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val isEditing = initialGoal != null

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
    var monthlyInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.monthlyContributionTargetToman?.takeIf { it > 0L }?.toString() ?: "")
    }
    var linkedBudgetId by remember(initialGoal) {
        mutableStateOf(initialGoal?.linkedBudgetCategoryId)
    }
    var notesInput by remember(initialGoal) {
        mutableStateOf(initialGoal?.notes ?: "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "ویرایش هدف پس‌انداز" else "تعریف هدف پس‌انداز اختصاصی",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                    label = { Text("عنوان هدف (مثلاً صندوق اضطراری، سفر)") },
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
                        label = { Text("موجودی فعلی") },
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
                        label = { Text("سهم ماهانه") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("savings_goal_monthly_input")
                    )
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
                    val parsedTarget = targetInput.toLongOrNull() ?: 0L
                    val parsedSaved = savedInput.toLongOrNull() ?: 0L
                    val parsedMonthly = monthlyInput.toLongOrNull() ?: 0L
                    val check = CustomSavingsGoalsEngine.validateSavingsGoalInput(
                        title = titleInput,
                        targetAmountToman = parsedTarget,
                        savedAmountToman = parsedSaved,
                        monthlyContributionToman = parsedMonthly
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
                            notesInput.trim()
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

    val sweepableSurplus = when {
        item.linkedBudgetRemainingToman > 0L -> minOf(item.linkedBudgetRemainingToman, item.remainingToTargetToman.coerceAtLeast(item.linkedBudgetRemainingToman))
        availableBudgetSurplusToman > 0L -> minOf(availableBudgetSurplusToman, item.remainingToTargetToman.coerceAtLeast(1L))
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
                    // 1-Tap Budget Surplus Sweep Button (Direct Budget Integration!)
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
                                        "انتقال از مازاد بودجه ماه: ${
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
                            500_000L to "+۵۰۰ هزار",
                            1_000_000L to "+۱ میلیون",
                            2_500_000L to "+۲.۵ میلیون",
                            5_000_000L to "+۵ میلیون"
                        ).forEach { (delta, label) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.positive.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        amountInput = (parsedAmt + delta).toString()
                                        errorMsg = null
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.positive,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Live Progress Preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.positive.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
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
