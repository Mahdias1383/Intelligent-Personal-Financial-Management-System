package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.SavingsGoalCategory
import com.example.data.SavingsGoalEntity
import com.example.domain.CustomSavingsGoalProgress
import com.example.domain.CustomSavingsGoalsEngine
import com.example.domain.CustomSavingsGoalsPortfolioReport
import com.example.domain.MonthlyBudgetSummaryReport
import com.example.domain.SaveToReachCadenceMode
import com.example.domain.SavingsBudgetAlignmentStatus
import com.example.domain.SavingsGoalTargetFeasibility
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors

/**
 * Reusable Jetpack Compose UI component for defining and tracking specific Savings Goals
 * with Target Amounts and Target Jalali Dates, automatically calculating daily or monthly
 * 'save-to-reach' requirements based on current available funds.
 */
@Composable
fun CustomSavingsGoalsSection(
    savingsGoals: List<SavingsGoalEntity>,
    budgetReport: MonthlyBudgetSummaryReport?,
    budgetCategories: List<BudgetCategoryEntity>,
    monthlyIncomeToman: Long,
    currentMonthDebtDueToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveGoal: (
        id: Long,
        title: String,
        category: SavingsGoalCategory,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionTargetToman: Long,
        linkedBudgetCategoryId: Long?,
        notes: String,
        targetDateJalali: String
    ) -> Unit,
    onAddContribution: (goalId: Long, deltaToman: Long) -> Unit,
    onSetSavedAmount: (goalId: Long, newSavedToman: Long) -> Unit,
    onDeleteGoal: (goalId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var contributingGoal by remember { mutableStateOf<CustomSavingsGoalProgress?>(null) }
    var cadenceMode by remember { mutableStateOf(SaveToReachCadenceMode.MONTHLY) }

    val portfolio: CustomSavingsGoalsPortfolioReport = remember(
        savingsGoals,
        budgetReport,
        budgetCategories,
        monthlyIncomeToman,
        currentMonthDebtDueToman
    ) {
        CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = savingsGoals,
            budgetReport = budgetReport,
            budgetCategories = budgetCategories,
            monthlyIncomeToman = monthlyIncomeToman,
            currentMonthDebtDueToman = currentMonthDebtDueToman
        )
    }

    val overallAnimProgress = rememberSpringFloatAnimatable(
        targetValue = portfolio.overallProgressFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val alignmentColor = when (portfolio.budgetAlignmentStatus) {
        SavingsBudgetAlignmentStatus.FULLY_COVERED -> ext.positive
        SavingsBudgetAlignmentStatus.PARTIAL_COVERAGE -> ext.warning
        SavingsBudgetAlignmentStatus.OVER_ALLOCATED -> ext.danger
        SavingsBudgetAlignmentStatus.NO_ALLOCATION -> ext.info
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("custom_savings_goals_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Section Header & Add Goal Button
            TarazinoSectionHeader(
                title = "اهداف پس‌انداز و برنامه‌ریز تاریخ هدف",
                subtitle = "محاسبه پس‌انداز روزانه و ماهانه لازم بر اساس وجوه در دسترس",
                icon = Icons.Default.Savings,
                accentColor = MaterialTheme.colorScheme.secondary,
                trailing = {
                    Button(
                        onClick = {
                            editingGoal = null
                            showEditorDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.positive,
                            contentColor = ext.onPositive
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("savings_goals_add_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "افزودن هدف پس‌انداز",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "هدف جدید",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            )

            // 2. Daily vs. Monthly 'Save-to-Reach' Cadence Switcher & Available Funds Overview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = alignmentColor.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, alignmentColor.copy(alpha = 0.34f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("savings_goals_budget_integration_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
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
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = alignmentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "تحلیل وجوه آزاد و نرخ پس‌انداز تا سررسید",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TarazinoStatusPill(
                            text = portfolio.budgetAlignmentStatus.labelFa,
                            accentColor = alignmentColor
                        )
                    }

                    // Segmented Daily / Monthly Cadence Switcher
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("savings_goals_cadence_switcher")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SaveToReachCadenceMode.entries.forEach { mode ->
                                val isSelected = cadenceMode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { cadenceMode = mode }
                                        .testTag("savings_goals_cadence_${mode.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (mode == SaveToReachCadenceMode.DAILY) {
                                                Icons.Default.Today
                                            } else {
                                                Icons.Default.CalendarMonth
                                            },
                                            contentDescription = mode.labelFa,
                                            tint = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = mode.labelFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isDaily = cadenceMode == SaveToReachCadenceMode.DAILY
                        SavingsBudgetKpiMini(
                            label = if (isDaily) "پس‌انداز روزانه لازم کل اهداف" else "پس‌انداز ماهانه لازم کل اهداف",
                            value = if (isDaily) {
                                "${formatCompactPersianToman(portfolio.totalRequiredDailySaveToReachToman, privacyMasked)} / روز"
                            } else {
                                "${formatCompactPersianToman(portfolio.totalRequiredMonthlySaveToReachToman, privacyMasked)} / ماه"
                            },
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        SavingsBudgetKpiMini(
                            label = if (isDaily) "ظرفیت آزاد روزانه فعلی" else "وجوه آزاد قابل تخصیص ماه",
                            value = if (isDaily) {
                                "${formatCompactPersianToman(portfolio.availableDailySavingsCapacityToman, privacyMasked)} / روز"
                            } else {
                                formatCompactPersianToman(portfolio.effectiveMonthlySavingsCapacityToman, privacyMasked)
                            },
                            accentColor = ext.positive,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (portfolio.goals.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "پیشرفت کل سبد اهداف (${
                                        PersianCurrencyEngine.toPersianDigits(portfolio.overallProgressPercent.toString())
                                    }٪)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatCompactPersianToman(portfolio.totalSavedToman, privacyMasked)} / ${
                                        formatCompactPersianToman(portfolio.totalTargetToman, privacyMasked)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .testTag("savings_goals_overall_progress_bar")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(overallAnimProgress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(ext.positive, MaterialTheme.colorScheme.secondary)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Individual Custom Savings Goal Cards OR Clean Empty State
            if (portfolio.goals.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = "بدون هدف پس‌انداز",
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "هنوز هدف پس‌انداز اختصاصی تعریف نکرده‌اید",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "با تعیین مبلغ هدف و تاریخ سررسید، برنامه به‌طور خودکار مبلغ پس‌انداز روزانه یا ماهانه لازم را بر اساس وجوه آزاد شما محاسبه می‌کند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    portfolio.goals.forEach { goalItem ->
                        CustomSavingsGoalCard(
                            item = goalItem,
                            cadenceMode = cadenceMode,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onDeposit = { contributingGoal = goalItem },
                            onSweepAvailableFunds = { sweepAmount ->
                                onAddContribution(goalItem.entity.id, sweepAmount)
                            },
                            onEdit = {
                                editingGoal = goalItem.entity
                                showEditorDialog = true
                            },
                            onDelete = { onDeleteGoal(goalItem.entity.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        CustomSavingsGoalEditorDialog(
            initialGoal = editingGoal,
            budgetCategories = budgetCategories,
            availableBudgetSurplusToman = portfolio.availableBudgetSurplusToman,
            onDismiss = {
                showEditorDialog = false
                editingGoal = null
            },
            onSave = { id, title, cat, target, saved, monthly, linkedBudgetId, notes, targetDateJalali ->
                onSaveGoal(id, title, cat, target, saved, monthly, linkedBudgetId, notes, targetDateJalali)
                showEditorDialog = false
                editingGoal = null
            }
        )
    }

    contributingGoal?.let { target ->
        SavingsGoalContributionDialog(
            item = target,
            availableBudgetSurplusToman = portfolio.availableBudgetSurplusToman,
            currencyUnit = currencyUnit,
            onDismiss = { contributingGoal = null },
            onConfirmAddContribution = { delta ->
                onAddContribution(target.entity.id, delta)
                contributingGoal = null
            },
            onConfirmSetSavedAmount = { newSaved ->
                onSetSavedAmount(target.entity.id, newSaved)
                contributingGoal = null
            }
        )
    }
}

@Composable
private fun SavingsBudgetKpiMini(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomSavingsGoalCard(
    item: CustomSavingsGoalProgress,
    cadenceMode: SaveToReachCadenceMode,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDeposit: () -> Unit,
    onSweepAvailableFunds: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val goalColor = if (item.isAchieved) ext.positive else Color(item.entity.colorHex)
    val feasibilityColor = when (item.feasibilityStatus) {
        SavingsGoalTargetFeasibility.ACHIEVED -> ext.positive
        SavingsGoalTargetFeasibility.COVERED_BY_FUNDS -> ext.positive
        SavingsGoalTargetFeasibility.ON_TRACK -> MaterialTheme.colorScheme.primary
        SavingsGoalTargetFeasibility.NEEDS_ACCELERATION -> ext.warning
        SavingsGoalTargetFeasibility.PAST_DUE -> ext.danger
    }

    val animatedFill = rememberSpringFloatAnimatable(
        targetValue = item.progressFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.76f),
        border = BorderStroke(
            1.dp,
            if (item.isAchieved) ext.positive.copy(alpha = 0.55f) else goalColor.copy(alpha = 0.30f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_card_${item.entity.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(goalColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isAchieved) Icons.Default.CheckCircle else savingsGoalIconVector(item.entity.categoryEnum),
                        contentDescription = item.entity.title,
                        tint = goalColor,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.entity.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "تاریخ هدف",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (item.isAchieved) {
                                "سررسید هدف: ${item.targetDateFormattedFa}"
                            } else {
                                "تاریخ هدف: ${item.targetDateFormattedFa} (${
                                    PersianCurrencyEngine.toPersianDigits(item.daysRemainingToTargetDate.toString())
                                } روز مانده)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.linkedBudgetCategoryName != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "متصل به بودجه «${item.linkedBudgetCategoryName}»",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.positive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    TarazinoStatusPill(
                        text = if (item.isAchieved) {
                            "تکمیل شد ✨"
                        } else {
                            "${PersianCurrencyEngine.toPersianDigits(item.progressPercent.toString())}٪"
                        },
                        accentColor = goalColor
                    )
                    Text(
                        text = item.feasibilityStatus.badgeFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = feasibilityColor
                    )
                }
            }

            // Progress Bar towards Target Amount
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("savings_goal_progress_${item.entity.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFill.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(goalColor)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ذخیره‌شده: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(item.savedAmountToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = goalColor
                    )
                    Text(
                        text = "هدف: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(item.targetAmountToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Daily & Monthly 'Save-to-Reach' Requirement Box (Based on Current Available Funds & Target Date)
            if (!item.isAchieved) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, feasibilityColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_save_to_reach_box_${item.entity.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val highlightDaily = cadenceMode == SaveToReachCadenceMode.DAILY
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (highlightDaily) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                                },
                                border = if (highlightDaily) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                                } else null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(
                                        text = "پس‌انداز روزانه لازم",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${formatCompactPersianToman(item.requiredDailySaveToReachToman, privacyMasked)} / روز",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (highlightDaily) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (!highlightDaily) {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                                },
                                border = if (!highlightDaily) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                                } else null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(
                                        text = "پس‌انداز ماهانه لازم",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${formatCompactPersianToman(item.requiredMonthlySaveToReachToman, privacyMasked)} / ماه",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (!highlightDaily) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Available Funds Smart Adjustment Hint + 1-Tap Sweep Action
                        if (item.allocatedAvailableFundsToman > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (item.netGapAfterAvailableFundsToman == 0L) {
                                        "با تخصیص ${formatCompactPersianToman(item.allocatedAvailableFundsToman, privacyMasked)} وجه آزاد فعلی، هدف کامل می‌شود!"
                                    } else {
                                        "با کسر وجه آزاد (${formatCompactPersianToman(item.allocatedAvailableFundsToman, privacyMasked)}): روزی ${
                                            formatCompactPersianToman(item.requiredDailyAfterAvailableFundsToman, privacyMasked)
                                        }"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = ext.positive,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ext.positive.copy(alpha = 0.18f),
                                    border = BorderStroke(0.8.dp, ext.positive.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSweepAvailableFunds(item.allocatedAvailableFundsToman) }
                                        .testTag("savings_goal_quick_sweep_${item.entity.id}")
                                ) {
                                    Text(
                                        text = "تخصیص آنی",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ext.positive,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Remaining Amount & Projected Completion Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (item.isAchieved) {
                        "تبریک! این هدف پس‌انداز به طور کامل محقق شده است."
                    } else {
                        "مانده تا هدف: ${formatCompactPersianToman(item.remainingToTargetToman, privacyMasked)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                item.projectedCompletionMonthFa?.let { monthFa ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "تخمین زمان تحقق",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "سررسید: $monthFa",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDeposit,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = goalColor.copy(alpha = 0.16f),
                        contentColor = goalColor
                    ),
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("savings_goal_deposit_btn_${item.entity.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "واریز به هدف",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "واریز به هدف",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("savings_goal_edit_btn_${item.entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش هدف پس‌انداز",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("savings_goal_delete_btn_${item.entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف هدف پس‌انداز",
                            tint = ext.danger.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
