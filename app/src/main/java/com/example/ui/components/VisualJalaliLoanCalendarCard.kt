package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.JalaliActiveLoansCalendarEngine
import com.example.domain.JalaliLoanCalendarDayCell
import com.example.domain.LoanCustomCategoryEngine
import com.example.domain.LoanDueMilestoneItem
import com.example.domain.LoanDueMilestoneType
import com.example.domain.ScheduledLoanPaymentItem
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive Visual Jalali Calendar View specifically highlighting scheduled payment dates
 * and due milestones (50% Halfway, 75%, Final Payoff, Custom Target Dates) across all active loans.
 */
@Composable
fun VisualJalaliLoanCalendarCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    debtPayoffGoals: List<DebtPayoffGoalEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onOpenObligationInTree: (ObligationEntity) -> Unit,
    onExpandFullScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val today = remember { JalaliCalendarEngine.todayJalali() }
    val parsedToday = remember(today) { JalaliCalendarEngine.parseJalali(today) }

    var displayYear by remember { mutableIntStateOf(parsedToday.year) }
    var displayMonth by remember { mutableIntStateOf(parsedToday.month) }
    var selectedObligationFilterId by remember { mutableStateOf<Long?>(null) }
    var selectedDateJalali by remember { mutableStateOf<String?>(today) }

    val calendar = remember(
        displayYear,
        displayMonth,
        obligations,
        installments,
        counterparties,
        loanCategories,
        debtPayoffGoals,
        selectedObligationFilterId,
        today
    ) {
        JalaliActiveLoansCalendarEngine.buildMonthCalendar(
            year = displayYear,
            month = displayMonth,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories,
            debtPayoffGoals = debtPayoffGoals,
            filterObligationId = selectedObligationFilterId,
            todayJalali = today
        )
    }

    val effectiveSelectedCell: JalaliLoanCalendarDayCell? = remember(calendar, selectedDateJalali) {
        calendar.days.firstOrNull { it.dateJalali == selectedDateJalali }
            ?: calendar.days.firstOrNull { it.isToday && it.hasAnyActivity }
            ?: calendar.days.firstOrNull { it.hasOverdue }
            ?: calendar.days.firstOrNull { it.hasMajorMilestone }
            ?: calendar.days.firstOrNull { it.hasAnyActivity }
            ?: calendar.days.firstOrNull { it.isToday }
            ?: calendar.days.firstOrNull()
    }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        modifier = modifier.testTag("visual_jalali_loan_calendar_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Default.CalendarMonth,
                        accentColor = MaterialTheme.colorScheme.primary,
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تقویم شمسی اقساط و مایلستون‌های وام",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "تاریخ‌های پرداخت و نقاط عطف تسویه همه وام‌های فعال",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onExpandFullScreen != null) {
                    IconButton(
                        onClick = onExpandFullScreen,
                        modifier = Modifier.testTag("visual_jalali_loan_cal_expand_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "نمای تمام‌صفحه تقویم وام‌ها",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Month KPI strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalendarSummaryPill(
                    title = "مانده اقساط این ماه",
                    value = PersianCurrencyEngine.formatAmount(
                        calendar.monthUnpaidDueToman,
                        currencyUnit,
                        privacyMasked = privacyMasked
                    ),
                    accent = if (calendar.monthOverduePaymentsCount > 0) ext.danger else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                CalendarSummaryPill(
                    title = "مایلستون‌های این ماه",
                    value = "${PersianCurrencyEngine.toPersianDigits(calendar.monthMilestones.size.toString())} رویداد کلیدی",
                    accent = ext.warning,
                    modifier = Modifier.weight(1f)
                )
            }

            // Active Loan Filter Chips
            if (calendar.activeLoanFilterOptions.isNotEmpty()) {
                ActiveLoansCalendarFilterRow(
                    options = calendar.activeLoanFilterOptions,
                    selectedObligationId = selectedObligationFilterId,
                    onSelectObligationId = { selectedObligationFilterId = it }
                )
            }

            // Month Switcher Header
            JalaliLoanCalendarMonthHeader(
                monthTitleFa = calendar.monthTitleFa,
                activeLoansCount = calendar.activeLoansCount,
                monthScheduledPaymentsCount = calendar.monthScheduledPaymentsCount,
                onPreviousMonth = {
                    val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(displayYear, displayMonth, -1)
                    displayYear = y
                    displayMonth = m
                    selectedDateJalali = null
                },
                onJumpToday = {
                    displayYear = parsedToday.year
                    displayMonth = parsedToday.month
                    selectedDateJalali = today
                },
                onNextMonth = {
                    val (y, m) = JalaliCalendarEngine.shiftJalaliYearMonth(displayYear, displayMonth, 1)
                    displayYear = y
                    displayMonth = m
                    selectedDateJalali = null
                }
            )

            // Color & Milestone Legend
            JalaliLoanCalendarLegendRow()

            // Visual Jalali Month Grid
            JalaliLoanCalendarMonthGrid(
                calendar = calendar,
                selectedDateJalali = effectiveSelectedCell?.dateJalali,
                onSelectDay = { cell -> selectedDateJalali = cell.dateJalali }
            )

            // Selected Day Scheduled Payments & Due Milestones Inspector
            if (effectiveSelectedCell != null) {
                HorizontalDivider(color = ext.cardBorderTop.copy(alpha = 0.55f))
                SelectedJalaliDayDetailPanel(
                    cell = effectiveSelectedCell,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    onQuickPayInstallment = onQuickPayInstallment,
                    onOpenObligationInTree = onOpenObligationInTree
                )
            }

            // Upcoming Key Milestones Strip Across All Active Loans (Jump-to-Date)
            if (calendar.allUpcomingMilestones.isNotEmpty()) {
                HorizontalDivider(color = ext.cardBorderTop.copy(alpha = 0.55f))
                UpcomingLoanMilestonesStrip(
                    milestones = calendar.allUpcomingMilestones,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    onJumpToMilestone = { ms ->
                        displayYear = ms.year
                        displayMonth = ms.month
                        selectedDateJalali = ms.dateJalali
                    }
                )
            }
        }
    }
}

@Composable
private fun CalendarSummaryPill(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(0.85.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedJalaliDayDetailPanel(
    cell: JalaliLoanCalendarDayCell,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onOpenObligationInTree: (ObligationEntity) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val verboseDate = remember(cell.dateJalali) {
        JalaliCalendarEngine.formatJalaliVerbose(cell.dateJalali)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("jalali_loan_cal_day_detail_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = verboseDate,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (cell.totalDueToman > 0L) {
                Text(
                    text = PersianCurrencyEngine.formatAmount(
                        cell.totalDueToman,
                        currencyUnit,
                        privacyMasked = privacyMasked
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (cell.hasOverdue) ext.danger else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (!cell.hasAnyActivity) {
            Text(
                text = "در این تاریخ هیچ قسط یا مایلستون سررسیدی برای وام‌های فعال ثبت نشده است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // Render Milestones on this date first
            cell.milestones.forEach { ms ->
                MilestoneHighlightRow(milestone = ms)
            }

            // Render Scheduled Payments on this date
            cell.payments.forEach { payment ->
                ScheduledPaymentDetailRow(
                    payment = payment,
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    onQuickPay = { onQuickPayInstallment(payment.installment) },
                    onOpenLoan = { onOpenObligationInTree(payment.obligation) }
                )
            }
        }
    }
}

@Composable
private fun MilestoneHighlightRow(milestone: LoanDueMilestoneItem) {
    val ext = LocalTarazinoColors.current
    val accent = if (milestone.isAchieved) ext.positive else ext.warning
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.18f else 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = when (milestone.milestoneType) {
                    LoanDueMilestoneType.FINAL_PAYOFF -> Icons.Default.EmojiEvents
                    LoanDueMilestoneType.CUSTOM_GOAL_TARGET -> Icons.Default.Flag
                    else -> Icons.Default.Star
                },
                contentDescription = milestone.milestoneType.labelFa,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${milestone.milestoneType.labelFa} — ${milestone.obligationTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (ext.isDark) Color.White else accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = milestone.subtitleFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScheduledPaymentDetailRow(
    payment: ScheduledLoanPaymentItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPay: () -> Unit,
    onOpenLoan: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val catColor = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(payment.category.colorHex))
    val statusText = when {
        payment.isPaid -> "تسویه‌شده"
        payment.isOverdue -> "${PersianCurrencyEngine.toPersianDigits(kotlin.math.abs(payment.daysFromToday).toString())} روز معوقه"
        payment.isDueToday -> "سررسید امروز"
        else -> "${PersianCurrencyEngine.toPersianDigits(payment.daysFromToday.toString())} روز دیگر"
    }
    val statusColor = when {
        payment.isPaid -> ext.positive
        payment.isOverdue -> ext.danger
        payment.isDueToday -> ext.warning
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.36f else 0.52f),
        border = BorderStroke(0.9.dp, catColor.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("jalali_loan_cal_payment_row_${payment.installment.id}")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = payment.obligation.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${payment.counterpartyName} • قسط ${
                            PersianCurrencyEngine.toPersianDigits(payment.installmentNumber.toString())
                        } از ${PersianCurrencyEngine.toPersianDigits(payment.totalInstallmentsCount.toString())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PersianCurrencyEngine.formatAmount(
                            payment.amountToman,
                            currencyUnit,
                            privacyMasked = privacyMasked
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoanCategoryColorBadge(category = payment.category, compact = true)

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenLoan,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("پرونده", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (!payment.isPaid) {
                        Button(
                            onClick = onQuickPay,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.positive),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("jalali_loan_cal_quick_pay_${payment.installment.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payment,
                                contentDescription = null,
                                tint = ext.onPositive,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "پرداخت سریع",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ext.onPositive
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "تسویه‌شده",
                                tint = ext.positive,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "پرداخت شد",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingLoanMilestonesStrip(
    milestones: List<LoanDueMilestoneItem>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onJumpToMilestone: (LoanDueMilestoneItem) -> Unit
) {
    val ext = LocalTarazinoColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "مایلستون‌های کلیدی پیش‌رو (لمس برای پرش روی تقویم):",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("jalali_loan_cal_milestones_strip")
        ) {
            milestones.take(10).forEach { ms ->
                val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(ms.category.colorHex))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.40f else 0.56f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .width(196.dp)
                        .tarazinoPressScale(scaleDown = 0.96f, onClick = { onJumpToMilestone(ms) })
                        .testTag("jalali_loan_cal_milestone_chip_${ms.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when (ms.milestoneType) {
                                    LoanDueMilestoneType.FINAL_PAYOFF -> Icons.Default.EmojiEvents
                                    LoanDueMilestoneType.CUSTOM_GOAL_TARGET -> Icons.Default.Flag
                                    else -> Icons.Default.Star
                                },
                                contentDescription = null,
                                tint = ext.warning,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ms.milestoneType.shortBadgeFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.warning,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                        Text(
                            text = ms.obligationTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${JalaliCalendarEngine.formatJalaliShortText(ms.dateJalali)} • ${
                                PersianCurrencyEngine.formatAmount(ms.amountToman, currencyUnit, privacyMasked = privacyMasked)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen RTL modal wrapper around [VisualJalaliLoanCalendarCard] launchable directly
 * from the Portfolio screen or expanded from the Dashboard Calendar tab.
 */
@Composable
fun VisualJalaliLoanCalendarDialog(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    debtPayoffGoals: List<DebtPayoffGoalEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onOpenObligationInTree: (ObligationEntity) -> Unit,
    onDismiss: () -> Unit
) {
    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp)
                .testTag("visual_jalali_loan_calendar_fullscreen_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تقویم جامع پرداخت و مایلستون‌های وام‌ها",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن تقویم وام‌ها"
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "fullscreen_loan_calendar_card") {
                        VisualJalaliLoanCalendarCard(
                            obligations = obligations,
                            installments = installments,
                            counterparties = counterparties,
                            loanCategories = loanCategories,
                            debtPayoffGoals = debtPayoffGoals,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onQuickPayInstallment = onQuickPayInstallment,
                            onOpenObligationInTree = { ob ->
                                onDismiss()
                                onOpenObligationInTree(ob)
                            }
                        )
                    }
                }
            }
        }
    }
}
