package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
import com.example.data.InstallmentEntity
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.domain.DebtPayoffGoalCandidate
import com.example.domain.DebtPayoffGoalEngine
import com.example.domain.DebtPayoffGoalItem
import com.example.domain.DebtPayoffGoalPaceStatus
import com.example.domain.DebtPayoffGoalPortfolioSummary
import com.example.ui.theme.LocalTarazinoColors

private data class GoalEditorDraft(
    val obligationId: Long,
    val debtTitle: String,
    val remainingToman: Long,
    val initialTargetDateJalali: String,
    val initialNote: String,
    val isEditingExisting: Boolean
)

/**
 * Interactive **Debt Payoff Goal Tracker** allowing users to assign target payoff dates
 * for clearing specific debts and visualize real-time payoff progress with animated
 * progress bars, time-pace markers, and required monthly payment guidance.
 */
@Composable
fun DebtPayoffGoalTrackerCard(
    goals: List<DebtPayoffGoalEntity>,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    subRecords: List<LedgerSubRecordEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveDebtPayoffGoal: (obligationId: Long, targetDateJalali: String, monthlyCommitmentToman: Long, note: String) -> Unit,
    onDeleteDebtPayoffGoal: (obligationId: Long) -> Unit,
    onLogQuickPayment: ((obligationId: Long, amountToman: Long, dateJalali: String, note: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalTarazinoColors.current

    val summary: DebtPayoffGoalPortfolioSummary = remember(
        goals,
        obligations,
        installments,
        counterparties,
        subRecords,
        currencyUnit,
        privacyMasked
    ) {
        DebtPayoffGoalEngine.buildSummary(
            goals = goals,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            subRecords = subRecords,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    var editorDraft by remember { mutableStateOf<GoalEditorDraft?>(null) }
    var showDebtPickerDialog by remember { mutableStateOf(false) }

    val animatedOverallProgress by animateFloatAsState(
        targetValue = summary.overallProgressFraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "debt_payoff_goals_overall_progress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_payoff_goal_tracker_card"),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.positive.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "اهداف تسویه بدهی",
                            tint = ext.positive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "اهداف زمان‌بندی‌شده تسویه بدهی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "تعیین تاریخ هدف برای پاکسازی هر بدهی و پایش نوار پیشرفت",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (summary.availableDebtsWithoutGoal.isNotEmpty()) {
                    Button(
                        onClick = { showDebtPickerDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("debt_payoff_goal_add_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("هدف جدید", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Portfolio Overall Progress Banner (when at least 1 goal is active)
            if (summary.goals.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerHigh,
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "پیشرفت کل اهداف تسویه (${PersianCurrencyEngine.toPersianDigits(summary.goals.size.toString())} بدهی)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.positive.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(summary.overallProgressPercent.toString())}٪ تسویه شده",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.positive,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        DebtGoalProgressBar(
                            progressFraction = animatedOverallProgress,
                            expectedTimeFraction = null,
                            barColor = ext.positive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .testTag("debt_payoff_goals_overall_progress_bar")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "پرداخت‌شده: ${PersianCurrencyEngine.formatCompactAmount(summary.totalPaidTowardGoalsToman, currencyUnit, privacyMasked)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.positive,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "مانده تا پاکسازی: ${PersianCurrencyEngine.formatCompactAmount(summary.totalRemainingTowardGoalsToman, currencyUnit, privacyMasked)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Individual Debt Goal Progress Cards
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary.goals.forEach { item ->
                        DebtPayoffGoalRowCard(
                            item = item,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onEditTargetDate = {
                                editorDraft = GoalEditorDraft(
                                    obligationId = item.obligationId,
                                    debtTitle = item.debtTitle,
                                    remainingToman = item.remainingToman,
                                    initialTargetDateJalali = item.targetPayoffDateJalali,
                                    initialNote = item.note,
                                    isEditingExisting = true
                                )
                            },
                            onDeleteGoal = { onDeleteDebtPayoffGoal(item.obligationId) },
                            onQuickPay = if (onLogQuickPayment != null && item.remainingToman > 0L) {
                                {
                                    val suggestedPay = item.requiredMonthlyPayoffToman
                                        .coerceAtLeast(1L)
                                        .coerceAtMost(item.remainingToman)
                                    onLogQuickPayment(
                                        item.obligationId,
                                        suggestedPay,
                                        JalaliCalendarEngine.todayJalali(),
                                        "پرداخت در مسیر هدف تسویه (${item.targetPayoffDateShortFa})"
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }
            } else {
                // Empty State
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditCalendar,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = if (summary.availableDebtsWithoutGoal.isNotEmpty()) {
                                "برای بدهی‌های خود تاریخ هدف تسویه تعیین کنید"
                            } else {
                                "همه بدهی‌های شما تسویه شده‌اند یا هنوز بدهی ثبت نشده است"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "با انتخاب تاریخ هدف برای هر وام یا قسط، نوار پیشرفت، سرعت بازپرداخت و مبلغ ماهانه مورد نیاز به‌صورت زنده محاسبه می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick-Assign Chips for Unassigned Active Debts
            if (summary.availableDebtsWithoutGoal.isNotEmpty()) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "افزودن سریع تاریخ هدف برای بدهی‌های بدون هدف:",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summary.availableDebtsWithoutGoal.forEach { candidate ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    editorDraft = GoalEditorDraft(
                                        obligationId = candidate.obligationId,
                                        debtTitle = candidate.debtTitle,
                                        remainingToman = candidate.remainingToman,
                                        initialTargetDateJalali = candidate.suggestedTargetDateJalali,
                                        initialNote = "",
                                        isEditingExisting = false
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${candidate.debtTitle} (${PersianCurrencyEngine.formatCompactAmount(candidate.remainingToman, currencyUnit, privacyMasked)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("debt_payoff_goal_quick_assign_${candidate.obligationId}")
                            )
                        }
                    }
                }
            }
        }
    }

    // Debt Picker Dialog (when tapping "هدف جدید")
    if (showDebtPickerDialog) {
        DebtGoalCandidatePickerDialog(
            candidates = summary.availableDebtsWithoutGoal,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { showDebtPickerDialog = false },
            onSelectCandidate = { candidate ->
                showDebtPickerDialog = false
                editorDraft = GoalEditorDraft(
                    obligationId = candidate.obligationId,
                    debtTitle = candidate.debtTitle,
                    remainingToman = candidate.remainingToman,
                    initialTargetDateJalali = candidate.suggestedTargetDateJalali,
                    initialNote = "",
                    isEditingExisting = false
                )
            }
        )
    }

    // Target Date & Note Editor Dialog
    editorDraft?.let { draft ->
        DebtPayoffGoalEditorDialog(
            draft = draft,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { editorDraft = null },
            onConfirmSave = { targetDateJalali, monthlyCommitment, note ->
                onSaveDebtPayoffGoal(draft.obligationId, targetDateJalali, monthlyCommitment, note)
                editorDraft = null
            }
        )
    }
}

@Composable
private fun DebtPayoffGoalRowCard(
    item: DebtPayoffGoalItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onEditTargetDate: () -> Unit,
    onDeleteGoal: () -> Unit,
    onQuickPay: (() -> Unit)?
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalTarazinoColors.current

    val statusColor = when (item.paceStatus) {
        DebtPayoffGoalPaceStatus.CLEARED -> ext.positive
        DebtPayoffGoalPaceStatus.AHEAD_OF_SCHEDULE -> ext.positive
        DebtPayoffGoalPaceStatus.ON_TRACK -> ext.info
        DebtPayoffGoalPaceStatus.BEHIND_SCHEDULE -> ext.warning
        DebtPayoffGoalPaceStatus.PAST_TARGET_DATE -> ext.danger
    }

    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "goal_progress_${item.obligationId}"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_payoff_goal_item_${item.obligationId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Title + Pace Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.debtTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.counterpartyName} • ${item.categoryLabelFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (item.paceStatus == DebtPayoffGoalPaceStatus.CLEARED) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                        }
                        Text(
                            text = item.paceStatus.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            // Progress Bar with Time-Pace Benchmark Marker
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پیشرفت تسویه: ${PersianCurrencyEngine.toPersianDigits(item.progressPercent.toString())}٪",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = "${PersianCurrencyEngine.formatCompactAmount(item.paidToman, currencyUnit, privacyMasked)} از ${PersianCurrencyEngine.formatCompactAmount(item.totalDebtToman, currencyUnit, privacyMasked)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }

                DebtGoalProgressBar(
                    progressFraction = animatedProgress,
                    expectedTimeFraction = if (item.paceStatus == DebtPayoffGoalPaceStatus.CLEARED) null else item.expectedTimeProgressFraction,
                    barColor = statusColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .testTag("debt_payoff_goal_progress_bar_${item.obligationId}")
                )
            }

            // Target Date & Required Monthly Pace Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "تاریخ هدف: ${item.targetPayoffDateShortFa}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                    }
                    Text(
                        text = DebtPayoffGoalEngine.formatDaysCountdownFa(item.daysRemaining),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "قسط هدف ماهانه",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = if (item.remainingToman <= 0L) {
                            "تسویه‌شده"
                        } else {
                            PersianCurrencyEngine.formatCompactAmount(
                                item.requiredMonthlyPayoffToman,
                                currencyUnit,
                                privacyMasked
                            )
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = cs.primary
                    )
                }
            }

            // Actionable Tip & Optional Note
            Text(
                text = item.actionableTipFa,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onQuickPay != null) {
                    Button(
                        onClick = onQuickPay,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("debt_payoff_goal_pay_btn_${item.obligationId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("پرداخت هدف", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onEditTargetDate,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("debt_payoff_goal_edit_btn_${item.obligationId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditCalendar,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("تغییر تاریخ", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(
                    onClick = onDeleteGoal,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debt_payoff_goal_delete_btn_${item.obligationId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "حذف هدف تسویه",
                        tint = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DebtGoalProgressBar(
    progressFraction: Float,
    expectedTimeFraction: Float?,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    val markerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)

    Canvas(modifier = modifier) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        // Track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
        // Filled progress
        val fillWidth = (size.width * progressFraction.coerceIn(0f, 1f))
            .coerceAtLeast(if (progressFraction > 0f) size.height else 0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(barColor.copy(alpha = 0.85f), barColor)
                ),
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = corner
            )
        }
        // Expected time-pace vertical benchmark marker
        if (expectedTimeFraction != null && expectedTimeFraction in 0.03f..0.97f) {
            val markerX = size.width * expectedTimeFraction
            drawLine(
                color = markerColor,
                start = Offset(markerX, 0f),
                end = Offset(markerX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
private fun DebtGoalCandidatePickerDialog(
    candidates: List<DebtPayoffGoalCandidate>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onSelectCandidate: (DebtPayoffGoalCandidate) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "انتخاب بدهی برای هدف تسویه",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                candidates.forEach { cand ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectCandidate(cand) }
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cand.debtTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${cand.counterpartyName} • ${cand.categoryLabelFa}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = PersianCurrencyEngine.formatCompactAmount(cand.remainingToman, currencyUnit, privacyMasked),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن")
            }
        }
    )
}

@Composable
private fun DebtPayoffGoalEditorDialog(
    draft: GoalEditorDraft,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onConfirmSave: (targetDateJalali: String, monthlyCommitmentToman: Long, note: String) -> Unit
) {
    val today = remember { JalaliCalendarEngine.todayJalali() }
    var targetDateJalali by remember(draft) { mutableStateOf(draft.initialTargetDateJalali) }
    var noteText by remember(draft) { mutableStateOf(draft.initialNote) }
    var showDatePicker by remember { mutableStateOf(false) }

    val daysRemaining = remember(today, targetDateJalali) {
        JalaliCalendarEngine.diffJalaliDays(today, targetDateJalali)
    }
    val requiredMonthly = remember(draft.remainingToman, daysRemaining) {
        DebtPayoffGoalEngine.computeRequiredMonthlyPayment(draft.remainingToman, daysRemaining)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (draft.isEditingExisting) "ویرایش تاریخ هدف تسویه" else "تعیین تاریخ هدف تسویه",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${draft.debtTitle} • مانده: ${PersianCurrencyEngine.formatCompactAmount(draft.remainingToman, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick Target Horizon Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(3 to "۳ ماهه", 6 to "۶ ماهه", 9 to "۹ ماهه", 12 to "۱ ساله").forEach { (months, label) ->
                        val presetDate = JalaliCalendarEngine.addJalaliMonths(today, months)
                        FilterChip(
                            selected = targetDateJalali == presetDate,
                            onClick = { targetDateJalali = presetDate },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                // Selected Target Date Button -> Opens JalaliDatePickerModal
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("debt_payoff_goal_pick_date_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "تاریخ هدف: ${JalaliCalendarEngine.formatJalaliShortText(targetDateJalali)} (${PersianCurrencyEngine.toPersianDigits(targetDateJalali)})",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Live Pace Preview Box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "پرداخت ماهانه مورد نیاز تا تاریخ هدف:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PersianCurrencyEngine.formatAmount(
                                requiredMonthly,
                                currencyUnit,
                                includeUnit = true,
                                privacyMasked = privacyMasked
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = DebtPayoffGoalEngine.formatDaysCountdownFa(daysRemaining),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(80) },
                    label = { Text("یادداشت انگیزشی (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_payoff_goal_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(targetDateJalali, requiredMonthly, noteText) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("debt_payoff_goal_save_confirm_btn")
            ) {
                Text("ثبت هدف تسویه")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )

    if (showDatePicker) {
        JalaliDatePickerModal(
            initialDateJalali = targetDateJalali,
            onDismiss = { showDatePicker = false },
            onConfirmDate = { picked ->
                targetDateJalali = picked
                showDatePicker = false
            }
        )
    }
}
