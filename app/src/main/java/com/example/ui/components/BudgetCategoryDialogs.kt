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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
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
import com.example.data.BudgetCategoryIconKey
import com.example.domain.BudgetCategoryProgressItem
import com.example.domain.MonthlyBudgetTrackerEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

fun budgetCategoryIconVector(key: BudgetCategoryIconKey): ImageVector = when (key) {
    BudgetCategoryIconKey.HOUSING -> Icons.Default.Home
    BudgetCategoryIconKey.FOOD -> Icons.Default.Fastfood
    BudgetCategoryIconKey.TRANSPORT -> Icons.Default.DirectionsCar
    BudgetCategoryIconKey.UTILITIES -> Icons.Default.Receipt
    BudgetCategoryIconKey.HEALTH -> Icons.Default.LocalHospital
    BudgetCategoryIconKey.ENTERTAINMENT -> Icons.Default.Movie
    BudgetCategoryIconKey.EDUCATION -> Icons.Default.School
    BudgetCategoryIconKey.SHOPPING -> Icons.Default.ShoppingBag
    BudgetCategoryIconKey.OTHER -> Icons.Default.Category
}

@Composable
fun BudgetCategoryEditorDialog(
    initialCategory: BudgetCategoryEntity?,
    yearMonthJalali: String,
    monthTitleFa: String,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        iconKey: BudgetCategoryIconKey,
        monthlyLimitToman: Long,
        actualSpentToman: Long,
        notes: String
    ) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val isEditing = initialCategory != null

    var selectedIcon by remember(initialCategory) {
        mutableStateOf(initialCategory?.iconKeyEnum ?: BudgetCategoryIconKey.HOUSING)
    }
    var nameInput by remember(initialCategory) {
        mutableStateOf(initialCategory?.name ?: "")
    }
    var limitInput by remember(initialCategory) {
        mutableStateOf(initialCategory?.monthlyLimitToman?.toString() ?: "")
    }
    var spentInput by remember(initialCategory) {
        mutableStateOf(initialCategory?.actualSpentToman?.takeIf { it > 0L }?.toString() ?: "0")
    }
    var notesInput by remember(initialCategory) {
        mutableStateOf(initialCategory?.notes ?: "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (isEditing) "ویرایش دسته بودجه" else "تعریف دسته بودجه جدید",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "بودجه ماهانه برای $monthTitleFa ($yearMonthJalali)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "انتخاب نوع دسته و آیکون:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BudgetCategoryIconKey.entries.forEach { preset ->
                        val isSelected = selectedIcon == preset
                        val accent = Color(preset.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedIcon = preset
                                if (!isEditing && nameInput.isBlank()) {
                                    nameInput = preset.defaultNameFa
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = budgetCategoryIconVector(preset),
                                    contentDescription = preset.defaultNameFa,
                                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = preset.defaultNameFa.substringBefore(" و "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.2f),
                                selectedLabelColor = accent
                            ),
                            modifier = Modifier.testTag("budget_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMsg = null
                    },
                    label = { Text("نام دسته‌بندی (مثلاً مسکن، خوراک)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_category_name_input")
                )

                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { raw ->
                        limitInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        errorMsg = null
                    },
                    label = { Text("سقف بودجه ماهانه (تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_category_limit_input")
                )

                OutlinedTextField(
                    value = spentInput,
                    onValueChange = { raw ->
                        spentInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        errorMsg = null
                    },
                    label = { Text("هزینه انجام‌شده تا این لحظه (تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_category_spent_input")
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("یادداشت اختیاری") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_category_notes_input")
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
                    val parsedLimit = limitInput.toLongOrNull() ?: 0L
                    val parsedSpent = spentInput.toLongOrNull() ?: 0L
                    val validation = MonthlyBudgetTrackerEngine.validateCategoryInput(
                        name = nameInput,
                        monthlyLimitToman = parsedLimit,
                        actualSpentToman = parsedSpent
                    )
                    if (!validation.isValid) {
                        errorMsg = validation.errorMessageFa
                    } else {
                        onSave(
                            initialCategory?.id ?: 0L,
                            nameInput.trim(),
                            selectedIcon,
                            parsedLimit,
                            parsedSpent,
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
                    .testTag("budget_editor_save_btn")
            ) {
                Text(
                    text = if (isEditing) "ذخیره تغییرات" else "افزودن به بودجه",
                    fontWeight = FontWeight.Bold
                )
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
fun LogCategorySpendingDialog(
    item: BudgetCategoryProgressItem,
    currencyUnit: CurrencyUnit,
    onDismiss: () -> Unit,
    onConfirmAddDelta: (deltaToman: Long) -> Unit,
    onConfirmSetExactSpent: (newSpentToman: Long) -> Unit
) {
    val ext = LocalTarazinoColors.current
    var isAddMode by remember { mutableStateOf(true) }
    var amountInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedAmount = amountInput.toLongOrNull() ?: 0L
    val previewSpent = if (isAddMode) item.spentToman + parsedAmount else parsedAmount
    val previewPct = ((previewSpent.toDouble() / item.limitToman.coerceAtLeast(1L).toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 999)
    val previewOver = previewSpent > item.limitToman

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
                        imageVector = budgetCategoryIconVector(item.entity.iconKeyEnum),
                        contentDescription = item.entity.name,
                        tint = Color(item.entity.colorHex),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "ثبت هزینه: ${item.entity.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "فعلی: ${PersianCurrencyEngine.formatAmount(item.spentToman, currencyUnit)} از ${
                            PersianCurrencyEngine.formatAmount(item.limitToman, currencyUnit)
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
                // Mode switch: Add to spent vs Set exact spent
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
                            Icon(
                                imageVector = Icons.Default.AddCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("افزودن هزینه جدید", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("budget_spend_mode_add")
                    )
                    FilterChip(
                        selected = !isAddMode,
                        onClick = {
                            isAddMode = false
                            amountInput = item.spentToman.toString()
                            errorMsg = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("ویرایش کل هزینه", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("budget_spend_mode_set")
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        amountInput = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                        errorMsg = null
                    },
                    label = {
                        Text(
                            if (isAddMode) "مبلغ خرید / هزینه جدید (تومان)" else "کل مبلغ هزینه‌شده جدید (تومان)"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_log_spending_amount_input")
                )

                if (isAddMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            200_000L to "+۲۰۰ هزار",
                            500_000L to "+۵۰۰ هزار",
                            1_000_000L to "+۱ میلیون",
                            2_500_000L to "+۲.۵ میلیون"
                        ).forEach { (presetAmt, label) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.positive.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        amountInput = (parsedAmount + presetAmt).toString()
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

                // Live Preview Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (previewOver) ext.danger else ext.positive).copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        (if (previewOver) ext.danger else ext.positive).copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "وضعیت جدید پس از ثبت:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(previewPct.toString())}٪ (${
                                formatCompactPersianToman(previewSpent, privacyMasked = false)
                            })",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (previewOver) ext.danger else ext.positive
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
                        if (parsedAmount <= 0L) {
                            errorMsg = "لطفاً مبلغ هزینه جدید را بیشتر از صفر وارد کنید."
                        } else {
                            onConfirmAddDelta(parsedAmount)
                        }
                    } else {
                        onConfirmSetExactSpent(parsedAmount)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("budget_log_spending_confirm_btn")
            ) {
                Text(
                    text = if (isAddMode) "ثبت هزینه" else "به‌روزرسانی",
                    fontWeight = FontWeight.Bold
                )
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
