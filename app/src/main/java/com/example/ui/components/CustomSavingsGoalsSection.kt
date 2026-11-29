package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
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
import com.example.domain.SavingsBudgetAlignmentStatus
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors

/**
 * Reusable Jetpack Compose UI component for defining and tracking custom Savings Goals
 * integrated with Tarazino's monthly budget tracking logic ([MonthlyBudgetSummaryReport]).
 *
 * Displays:
 * - Live budget-to-savings alignment banner (unspent monthly budget surplus vs. planned monthly contributions)
 * - Overall savings portfolio progress bar animated via [LocalAnimationController]
 * - Individual goal cards with target progress bars, projected Persian completion month,
 *   linked budget category tag, and 1-tap contribution / budget-surplus sweep dialogs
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
        notes: String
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
                title = "اهداف پس‌انداز اختصاصی",
                subtitle = "متصل به مازاد بودجه ماهانه و پیگیری پیشرفت هدف",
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

            // 2. Budget Tracking Integration Banner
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
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = alignmentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "همگام‌سازی با بودجه ماهانه",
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SavingsBudgetKpiMini(
                            label = "مازاد قابل انتقال بودجه",
                            value = formatCompactPersianToman(portfolio.availableBudgetSurplusToman, privacyMasked),
                            accentColor = ext.positive,
                            modifier = Modifier.weight(1f)
                        )
                        SavingsBudgetKpiMini(
                            label = "سهم ماهانه اهداف",
                            value = formatCompactPersianToman(portfolio.totalMonthlyContributionTargetToman, privacyMasked),
                            accentColor = MaterialTheme.colorScheme.secondary,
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
                        text = "اهدافی مانند صندوق اضطراری، سفر یا خرید مسکن تعریف کنید تا مازاد بودجه ماهانه خود را مستقیم به سمت آن‌ها هدایت کنید.",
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
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onDeposit = { contributingGoal = goalItem },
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
            onDismiss = {
                showEditorDialog = false
                editingGoal = null
            },
            onSave = { id, title, cat, target, saved, monthly, linkedBudgetId, notes ->
                onSaveGoal(id, title, cat, target, saved, monthly, linkedBudgetId, notes)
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
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDeposit: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val goalColor = if (item.isAchieved) ext.positive else Color(item.entity.colorHex)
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
                    if (item.linkedBudgetCategoryName != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "متصل به بودجه «${item.linkedBudgetCategoryName}»",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.positive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (item.entity.notes.isNotBlank()) {
                        Text(
                            text = item.entity.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TarazinoStatusPill(
                    text = if (item.isAchieved) {
                        "تکمیل شد ✨"
                    } else {
                        "${PersianCurrencyEngine.toPersianDigits(item.progressPercent.toString())}٪"
                    },
                    accentColor = goalColor
                )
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
                            text = "تحقق: $monthFa",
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
