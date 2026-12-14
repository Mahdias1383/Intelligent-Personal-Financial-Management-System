package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillingCycle
import com.example.data.SavingsGoalCategory
import com.example.domain.MonthlyBudgetTrackerEngine
import com.example.ui.TarazinoUiState
import com.example.ui.components.CustomSavingsGoalsSection
import com.example.ui.components.DebtAmortizationCalculatorSection
import com.example.ui.components.DebtConsolidationSimulatorSection
import com.example.ui.components.DebtFreeAcceleratorSliderCard
import com.example.ui.components.DebtPayoffProgressTrackerSection
import com.example.ui.components.DebtSnowballCalculatorSection
import com.example.ui.components.FinancialHealthRadarChartCard
import com.example.ui.components.FormattedMoneyText
import com.example.ui.components.LiquidWaveHealthOrb
import com.example.ui.components.MlFinancialForecastSection
import com.example.ui.components.MoneyInputField
import com.example.ui.components.OfflineCurrencyDebtConverterSection
import com.example.ui.components.PersianInstallmentHeatmapSection
import com.example.ui.components.RecurringCashflowHealthSection
import com.example.ui.components.TarazinoAutoSizeText
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoIconBadge
import com.example.ui.components.TarazinoLuminousProgressBar
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.formatCompactPersianToman
import com.example.ui.components.tarazinoPressScale
import com.example.ui.components.tourSpotlightTarget
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun IntelligenceScreen(
    uiState: TarazinoUiState,
    onUpdateExtraPayoffBudget: (Long) -> Unit,
    onChangeHeatmapMonth: (Int) -> Unit,
    onUpdateBudgetPlannerSettings: (monthlyIncomeToman: Long, livingExpensePercent: Int, alertDays: Int) -> Unit,
    onQuickPayInstallment: ((InstallmentEntity) -> Unit)? = null,
    onSaveSavingsGoal: (
        id: Long,
        title: String,
        category: SavingsGoalCategory,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionTargetToman: Long,
        linkedBudgetCategoryId: Long?,
        notes: String,
        targetDateJalali: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAddSavingsGoalContribution: (goalId: Long, deltaToman: Long) -> Unit = { _, _ -> },
    onSetSavingsGoalSavedAmount: (goalId: Long, newSavedToman: Long) -> Unit = { _, _ -> },
    onDeleteSavingsGoal: (goalId: Long) -> Unit = {},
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
        yearMonthJalali: String,
        notes: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onToggleRecurringBillAutoDeduct: (billId: Long, autoDeduct: Boolean) -> Unit = { _, _ -> },
    onToggleRecurringBillActive: (billId: Long, active: Boolean) -> Unit = { _, _ -> },
    onToggleRecurringBillPaidForMonth: (billId: Long, yearMonthJalali: String, markPaid: Boolean) -> Unit = { _, _, _ -> },
    onDeleteRecurringBill: (billId: Long) -> Unit = {},
    onCreateStarterRecurringBills: (yearMonthJalali: String) -> Unit = {},
    onAcceptRecurringPatternSuggestion: (com.example.domain.RecurringTransactionPatternSuggestion, String) -> Unit = { _, _ -> },
    onAcceptAllRecurringPatternSuggestions: (String) -> Unit = {},
    onDismissRecurringPatternSuggestion: (String) -> Unit = {},
    onRestoreDismissedRecurringPatterns: () -> Unit = {},
    onOpenDebtStrategyCalculator: (() -> Unit)? = null,
    onOpenLoanCalculator: (() -> Unit)? = null,
    onLogPartialPaymentForDebt: (obligationId: Long, amountToman: Long, paymentDateJalali: String, note: String) -> Unit = { _, _, _, _ -> },
    onOpenCurrencyConverter: (() -> Unit)? = null,
    onOpenDebtPriorityConfig: (() -> Unit)? = null,
    onOpenInflationCalculator: (() -> Unit)? = null,
    onSaveDebtPayoffGoal: (obligationId: Long, targetDateJalali: String, monthlyCommitmentToman: Long, note: String) -> Unit = { _, _, _, _ -> },
    onDeleteDebtPayoffGoal: (obligationId: Long) -> Unit = {},
    onUpdateManualFxRate: (com.example.domain.ForeignDebtCurrency, Long) -> Unit = { _, _ -> },
    onResetManualFxRate: (com.example.domain.ForeignDebtCurrency) -> Unit = {},
    onSaveNetWorthSnapshot: (
        yearMonthJalali: String,
        cashAndBankToman: Long,
        investmentsAndGoldToman: Long,
        propertyAndOtherAssetsToman: Long,
        extraLiabilitiesToman: Long,
        note: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onApplyZeroBasedBudgetPlan: (com.example.domain.ZeroBasedBudgetPlan) -> Unit = {},
    debtAchievementReport: com.example.domain.DebtAchievementProgressReport =
        com.example.domain.DebtAchievementProgressReport(),
    onShowToast: (String) -> Unit = {},
    tourScrollIndex: Int? = null
) {
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled
    val ext = LocalTarazinoColors.current
    val listState = rememberLazyListState()

    val currentMonthBudgetReport = remember(uiState.budgetCategories) {
        val todayParsed = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
        MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = todayParsed.year,
            month = todayParsed.month,
            categories = uiState.budgetCategories
        )
    }

    var selectedForwardBarIndex by remember { mutableIntStateOf(0) }
    var showBudgetConfigModal by remember { mutableStateOf(false) }
    var showAiHealthAdvisorModal by remember { mutableStateOf(false) }
    var selectedStrategyTab by remember { mutableIntStateOf(0) } // 0 = Avalanche, 1 = Snowball

    LaunchedEffect(tourScrollIndex) {
        if (tourScrollIndex != null && tourScrollIndex >= 0) {
            listState.animateScrollToItem(tourScrollIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("intelligence_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =========================================================================
        // -1. AI-POWERED FINANCIAL HEALTH SCORE & DTI ADVISOR (FIREBASE AI LOGIC)
        // =========================================================================
        item(key = "intel_ai_financial_health_advisor_card", contentType = "intel_hero_card") {
            com.example.ui.components.AiFinancialHealthAdvisorCard(
                uiState = uiState,
                currencyUnit = unit,
                privacyMasked = masked,
                onOpenFullAdvisorModal = { showAiHealthAdvisorModal = true },
                onOpenBudgetConfig = { showBudgetConfigModal = true }
            )
        }

        // =========================================================================
        // -0.75. AI-DRIVEN SMART DEBT PAYOFF RECOMMENDATION ENGINE (FIREBASE AI LOGIC)
        // =========================================================================
        item(key = "intel_ai_smart_debt_payoff_card", contentType = "intel_ai_payoff_card") {
            com.example.ui.components.AiSmartDebtPayoffCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                defaultExtraBudgetToman = uiState.extraPayoffBudgetToman,
                anonymizeNames = uiState.preferences.connectivityPrivacy.anonymizeAiPayloads,
                currencyUnit = unit,
                privacyMasked = masked,
                onShowToast = onShowToast
            )
        }

        // =========================================================================
        // -0.5. DYNAMIC CATEGORY-WISE DEBT & INSTALLMENT DISTRIBUTION PIE CHART
        // =========================================================================
        item(key = "intel_debt_category_pie_chart_card", contentType = "intel_chart_card") {
            com.example.ui.components.DebtCategoryDistributionPieChartCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                loanCategories = uiState.loanCategories,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // -0.25. AUTOMATED ZERO-BASED BUDGETING CALCULATOR (NEEDS / WANTS / DEBT)
        // =========================================================================
        item(key = "intel_zero_based_budget_card", contentType = "intel_zbb_card") {
            com.example.ui.components.ZeroBasedBudgetCalculatorCard(
                savedMonthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                obligations = uiState.obligations,
                installments = uiState.installments,
                recurringBills = uiState.recurringBills,
                currencyUnit = unit,
                privacyMasked = masked,
                onApplyZeroBasedPlan = onApplyZeroBasedBudgetPlan,
                onShowToast = onShowToast
            )
        }

        // =========================================================================
        // -0.1. GAMIFIED DEBT PAYOFF ACHIEVEMENT BADGES & TROPHY ROOM
        // =========================================================================
        item(key = "intel_debt_achievement_badges_card", contentType = "intel_achievement_card") {
            com.example.ui.components.DebtAchievementBadgesCard(
                report = debtAchievementReport,
                currencyUnit = unit,
                privacyMasked = masked,
                onShowToast = onShowToast
            )
        }

        // =========================================================================
        // 0. PERIODIC FINANCIAL HEALTH CHECK & SPENDING DEVIATION ADVISOR
        // =========================================================================
        item(key = "intel_financial_health_check_card", contentType = "intel_hero_card") {
            com.example.ui.components.FinancialHealthCheckCard(
                uiState = uiState,
                currencyUnit = unit,
                privacyMasked = masked,
                onShowToast = onShowToast
            )
        }

        // =========================================================================
        // 1. MONTHLY BUDGET PLANNER & SAFE NEW INSTALLMENT CAPACITY
        // =========================================================================
        uiState.dtiHealthReport?.let { dti ->
            item(key = "intel_dti_health_card", contentType = "intel_hero_card") {
                val hasCapacity = dti.safeNewInstallmentCapacityToman > 0L
                val capAccent = if (hasCapacity) ext.positive else ext.danger
                val statusColor = Color(dti.statusColorHex)

                val incomeSafe = dti.monthlyIncomeToman.coerceAtLeast(1L).toFloat()
                val livingFrac = com.example.ui.components.rememberSpringFloatAnimatable(
                    targetValue = (dti.essentialLivingExpenseToman / incomeSafe).coerceIn(0f, 1f),
                    springSpec = com.example.ui.components.TarazinoMotionSpecs.chartSweepSpring()
                ).value
                val debtFrac = com.example.ui.components.rememberSpringFloatAnimatable(
                    targetValue = (dti.currentMonthDebtDueToman / incomeSafe).coerceIn(0f, (1f - livingFrac).coerceAtLeast(0f)),
                    springSpec = com.example.ui.components.TarazinoMotionSpecs.chartSweepSpring()
                ).value
                val safeCapFrac = (1f - livingFrac - debtFrac).coerceIn(0f, 1f)

                TarazinoGlassCard(
                    modifier = Modifier
                        .tourSpotlightTarget("intel_budget_planner")
                        .testTag("intel_budget_planner_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TarazinoSectionHeader(
                            title = "برنامه‌ریز بودجه و سقف قسط جدید",
                            subtitle = "${dti.currentMonthYearLabelFa} • ${dti.statusBadgeFa}",
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = MaterialTheme.colorScheme.primary,
                            trailing = {
                                OutlinedButton(
                                    onClick = { showBudgetConfigModal = true },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("edit_budget_planner_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "تنظیم درآمد و بودجه",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "تنظیم بودجه",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Signature 220-Degree Semi-Circular Financial Health Speedometer Gauge
                        FinancialHealthSpeedometerGauge(
                            score = dti.obligationCoverageScore,
                            statusBadgeFa = dti.statusBadgeFa,
                            dtiPercent = dti.dtiPercent,
                            statusColor = statusColor
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Highlight Capacity Spotlight Panel with 60fps Liquid Wave Orb
                        val safeCapPct = if (dti.safeMaxTotalDebtBudgetToman > 0L) {
                            ((dti.safeNewInstallmentCapacityToman.toFloat() / dti.safeMaxTotalDebtBudgetToman.toFloat()) * 100f)
                                .toInt().coerceIn(0, 100)
                        } else 0
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = capAccent.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, capAccent.copy(alpha = 0.38f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TarazinoAutoSizeText(
                                            text = "سقف امن قسط جدید",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            minFontSize = 10.sp,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        TarazinoStatusPill(
                                            text = if (hasCapacity) "ظرفیت باز" else "تکمیل",
                                            accentColor = capAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FormattedMoneyText(
                                        amountToman = dti.safeNewInstallmentCapacityToman,
                                        unit = unit,
                                        privacyMasked = masked,
                                        style = MaterialTheme.typography.headlineMedium,
                                        numberColor = capAccent,
                                        unitColor = capAccent.copy(alpha = 0.8f),
                                        minFontSize = 13.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!masked && dti.safeNewInstallmentCapacityToman > 0L) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        TarazinoAutoSizeText(
                                            text = PersianCurrencyEngine.amountToPersianWords(
                                                dti.safeNewInstallmentCapacityToman,
                                                unit
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            minFontSize = 8.5.sp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                LiquidWaveHealthOrb(
                                    progress = (safeCapPct / 100f).coerceIn(0.06f, 1f),
                                    accentColor = capAccent,
                                    centerPrimaryText = "${PersianCurrencyEngine.toPersianDigits(safeCapPct.toString())}٪",
                                    centerSubText = "ظرفیت",
                                    size = 60.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Visual Stacked Horizontal Budget Allocation Bar
                        Text(
                            text = "نوار تفکیک بودجه ماهانه:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                        ) {
                            val totalW = size.width
                            val livingW = totalW * livingFrac
                            val debtW = totalW * debtFrac
                            val capW = (totalW - livingW - debtW).coerceAtLeast(0f)

                            // Draw right-to-left visually for Persian readers
                            drawRect(
                                color = ext.info,
                                topLeft = Offset(totalW - livingW, 0f),
                                size = Size(livingW, size.height)
                            )
                            drawRect(
                                color = statusColor,
                                topLeft = Offset(totalW - livingW - debtW, 0f),
                                size = Size(debtW, size.height)
                            )
                            if (capW > 0f) {
                                drawRect(
                                    color = ext.positive,
                                    topLeft = Offset(0f, 0f),
                                    size = Size(capW, size.height)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Spacious 2x2 Budget Metrics Grid (Zero truncation on compact phones)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricMiniCard(
                                    label = "درآمد ماهانه",
                                    value = PersianCurrencyEngine.formatAmount(dti.monthlyIncomeToman, unit, privacyMasked = masked),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    dotColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMiniCard(
                                    label = "معیشت (${PersianCurrencyEngine.toPersianDigits(dti.livingExpensePercent.toString())}٪)",
                                    value = PersianCurrencyEngine.formatAmount(dti.essentialLivingExpenseToman, unit, privacyMasked = masked),
                                    color = ext.info,
                                    dotColor = ext.info,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricMiniCard(
                                    label = "اقساط این ماه (${PersianCurrencyEngine.toPersianDigits(dti.dtiPercent.toString())}٪)",
                                    value = PersianCurrencyEngine.formatAmount(dti.currentMonthDebtDueToman, unit, privacyMasked = masked),
                                    color = statusColor,
                                    dotColor = statusColor,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMiniCard(
                                    label = "حاشیه امن (${PersianCurrencyEngine.toPersianDigits((safeCapFrac * 100f).roundToInt().toString())}٪)",
                                    value = PersianCurrencyEngine.formatAmount(dti.safeNewInstallmentCapacityToman, unit, privacyMasked = masked),
                                    color = capAccent,
                                    dotColor = capAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        Spacer(modifier = Modifier.height(12.dp))

                        // Peak Crunch Windows (دهه‌های اوج فشار مالی ماه شمسی)
                        Text(
                            text = "توزیع فشار اقساط در دهه‌های ماه شمسی:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        dti.decadeSlices.forEach { slice ->
                            val isPeak = slice.decadeIndex == dti.peakDecadeIndex && slice.amountToman > 0L
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        TarazinoAutoSizeText(
                                            text = "${slice.labelFa} (${slice.rangeLabelFa})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isPeak) ext.warning else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            minFontSize = 9.sp,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isPeak) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            TarazinoStatusPill(
                                                text = "اوج فشار",
                                                accentColor = ext.warning
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TarazinoAutoSizeText(
                                        text = "${PersianCurrencyEngine.formatAmount(slice.amountToman, unit, privacyMasked = masked)} (${
                                            PersianCurrencyEngine.toPersianDigits(slice.sharePercent.toString())
                                        }٪)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        minFontSize = 8.5.sp,
                                        modifier = Modifier.widthIn(max = 160.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                TarazinoLuminousProgressBar(
                                    progress = (slice.sharePercent / 100f).coerceIn(0f, 1f),
                                    color = if (isPeak) ext.warning else MaterialTheme.colorScheme.primary,
                                    height = 7.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Smart Heuristic Persian Advisories
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(
                                0.8.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lightbulb,
                                        contentDescription = null,
                                        tint = ext.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "توصیه‌های موتور تصمیم‌یار ترازینو:",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                dti.smartPersianAdvisories.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 1A. D3 FINANCIAL HEALTH RADAR (DEBT CATEGORIES & MONTHLY BUDGET CAPACITY IMPACT)
        // =========================================================================
        item(key = "intel_radar_chart_card", contentType = "intel_chart_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 1) {
                FinancialHealthRadarChartCard(
                    obligations = uiState.obligations,
                    installments = uiState.installments,
                    counterparties = uiState.counterparties,
                    monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                    livingExpensePercent = uiState.preferences.livingExpensePercent,
                    currencyUnit = unit,
                    privacyMasked = masked
                )
            }
        }

        // =========================================================================
        // 1A2. MONTHLY EXPENSE TREND VISUALIZATION FROM ROOM PAYMENT MILESTONES
        // =========================================================================
        item(key = "intel_milestone_expense_trend_card", contentType = "intel_chart_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                com.example.ui.components.MonthlyExpenseTrendChartCard(
                    monthlyAggregates = uiState.monthlyMilestoneExpenses,
                    currencyUnit = unit,
                    privacyMasked = masked
                )
            }
        }

        // =========================================================================
        // 1A2.2. DYNAMIC MONTHLY SPENDING BY CATEGORY PIE CHART & BIGGEST EXPENSE DRIVERS
        // =========================================================================
        item(key = "intel_monthly_spending_category_pie_chart_card", contentType = "intel_chart_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                com.example.ui.components.MonthlySpendingCategoryPieChartCard(
                    budgetCategories = uiState.budgetCategories,
                    recurringBills = uiState.recurringBills,
                    currencyUnit = unit,
                    privacyMasked = masked,
                    onCreateStarterCategories = {
                        onCreateStarterRecurringBills(currentMonthBudgetReport.yearMonthJalali)
                    }
                )
            }
        }

        // =========================================================================
        // 1A2.3. AI-DRIVEN REMAINING-MONTH BUDGET FORECASTING TOOL
        // =========================================================================
        item(key = "intel_ai_remaining_month_budget_forecast_card", contentType = "intel_chart_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                com.example.ui.components.AiRemainingMonthBudgetForecastCard(
                    budgetCategories = uiState.budgetCategories,
                    recurringBills = uiState.recurringBills,
                    historicalMilestoneExpenses = uiState.monthlyMilestoneExpenses,
                    installments = uiState.installments,
                    obligations = uiState.obligations,
                    monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                    livingExpensePercent = uiState.preferences.livingExpensePercent,
                    currencyUnit = unit,
                    privacyMasked = masked,
                    onlineInputs = uiState.preferences.onlineInputs
                )
            }
        }

        // =========================================================================
        // 1A2.5. RECURRING MONTHLY BILLS (RENT, SUBSCRIPTIONS, FIXED UTILITIES)
        //        WITH AUTOMATIC SUBTRACTION FROM PROJECTED MONTHLY BUDGET
        // =========================================================================
        item(key = "intel_recurring_monthly_bills_section", contentType = "intel_section_card") {
            val grossProjectedBudget = remember(
                currentMonthBudgetReport.totalLimitToman,
                uiState.preferences.monthlyIncomeToman,
                uiState.preferences.livingExpensePercent
            ) {
                if (currentMonthBudgetReport.totalLimitToman > 0L) {
                    currentMonthBudgetReport.totalLimitToman
                } else if (uiState.preferences.monthlyIncomeToman > 0L) {
                    (uiState.preferences.monthlyIncomeToman * uiState.preferences.livingExpensePercent.coerceIn(10, 90)) / 100L
                } else {
                    25_000_000L
                }
            }
            com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                com.example.ui.components.RecurringMonthlyBillsSection(
                    yearMonthJalali = currentMonthBudgetReport.yearMonthJalali,
                    recurringBills = uiState.recurringBills,
                    grossProjectedBudgetToman = grossProjectedBudget,
                    actualVariableCategorySpentToman = currentMonthBudgetReport.totalSpentToman,
                    currencyUnit = unit,
                    privacyMasked = masked,
                    onSaveRecurringBill = { id, title, cat, amount, cycle, dueDay, isActive, autoDeduct, isPaid, notes ->
                        onSaveRecurringBill(
                            id,
                            title,
                            cat,
                            amount,
                            cycle,
                            dueDay,
                            isActive,
                            autoDeduct,
                            isPaid,
                            currentMonthBudgetReport.yearMonthJalali,
                            notes
                        )
                    },
                    onToggleBillAutoDeduct = onToggleRecurringBillAutoDeduct,
                    onToggleBillActive = onToggleRecurringBillActive,
                    onToggleBillPaidForMonth = onToggleRecurringBillPaidForMonth,
                    onDeleteRecurringBill = onDeleteRecurringBill,
                    onCreateStarterRecurringBills = onCreateStarterRecurringBills,
                    patternReport = uiState.recurringPatternReport,
                    onAcceptPatternSuggestion = { suggestion ->
                        onAcceptRecurringPatternSuggestion(
                            suggestion,
                            currentMonthBudgetReport.yearMonthJalali
                        )
                    },
                    onAcceptAllPatternSuggestions = {
                        onAcceptAllRecurringPatternSuggestions(currentMonthBudgetReport.yearMonthJalali)
                    },
                    onDismissPatternSuggestion = onDismissRecurringPatternSuggestion,
                    onRestoreDismissedPatterns = onRestoreDismissedRecurringPatterns
                )
            }
        }

        // =========================================================================
        // 1A3. CUSTOM SAVINGS GOALS INTEGRATED WITH MONTHLY BUDGET TRACKING
        // =========================================================================
        item(key = "intel_custom_savings_goals_section", contentType = "intel_section_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                CustomSavingsGoalsSection(
                    savingsGoals = uiState.savingsGoals,
                    budgetReport = currentMonthBudgetReport,
                    budgetCategories = uiState.budgetCategories,
                    monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                    currentMonthDebtDueToman = uiState.dtiHealthReport?.currentMonthDebtDueToman ?: 0L,
                    currencyUnit = unit,
                    privacyMasked = masked,
                    onSaveGoal = onSaveSavingsGoal,
                    onAddContribution = onAddSavingsGoalContribution,
                    onSetSavedAmount = onSetSavingsGoalSavedAmount,
                    onDeleteGoal = onDeleteSavingsGoal
                )
            }
        }

        // =========================================================================
        // 1B. MACHINE LEARNING FINANCIAL HEALTH FORECASTING & DEFICIT WARNINGS
        // =========================================================================
        uiState.mlForecastReport?.let { mlReport ->
            item(key = "intel_ml_forecast_card", contentType = "intel_chart_card") {
                com.example.ui.components.TarazinoStaggeredReveal(index = 2) {
                    MlFinancialForecastSection(
                        baselineReport = mlReport,
                        installments = uiState.installments,
                        obligations = uiState.obligations,
                        monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                        livingExpensePercent = uiState.preferences.livingExpensePercent,
                        unit = unit,
                        privacyMasked = masked
                    )
                }
            }
        }

        // =========================================================================
        // 1.9. RECURRING MONTHLY INCOME & NON-LOAN EXPENSE TRACKER (Holistic Financial Health)
        // =========================================================================
        item(key = "intel_recurring_cashflow_card", contentType = "intel_section_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 3) {
                RecurringCashflowHealthSection(
                    currencyUnit = unit,
                    privacyMasked = masked,
                    currentMonthLoanInstallmentsToman = uiState.dtiHealthReport?.currentMonthDebtDueToman ?: 0L,
                    monthlySavingsTargetToman = uiState.preferences.monthlySavingsTargetToman,
                    onSyncWithBudgetPlanner = { totalIncomeToman, livingExpensePercent ->
                        onUpdateBudgetPlannerSettings(
                            totalIncomeToman,
                            livingExpensePercent,
                            uiState.preferences.alertAdvanceDays
                        )
                    }
                )
            }
        }

        // =========================================================================
        // 2. INTERACTIVE PERSIAN (SHAMSI) INSTALLMENT INTENSITY CALENDAR HEATMAP
        //    (5-Tier Thermal Heat Scale, High-Pressure Period Detection & Decade Strips)
        // =========================================================================
        item(key = "intel_shamsi_heatmap_card", contentType = "intel_chart_card") {
            com.example.ui.components.TarazinoStaggeredReveal(index = 4) {
                PersianInstallmentHeatmapSection(
                    heatmapYear = uiState.heatmapYear,
                    heatmapMonth = uiState.heatmapMonth,
                    installments = uiState.installments,
                    obligations = uiState.obligations,
                    counterparties = uiState.counterparties,
                    monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                    currencyUnit = unit,
                    privacyMasked = masked,
                    onChangeHeatmapMonth = onChangeHeatmapMonth,
                    onQuickPay = onQuickPayInstallment
                )
            }
        }

        // =========================================================================
        // 3. INTERACTIVE DIRECT-TAP 12-MONTH FORWARD INSTALLMENT LOAD BAR CHART
        // =========================================================================
        if (uiState.forward12MonthBars.isNotEmpty()) {
            item(key = "intel_forward_12m_bars_card", contentType = "intel_chart_card") {
                val safeBarIdx = selectedForwardBarIndex.coerceIn(0, uiState.forward12MonthBars.lastIndex)
                val focusedBar = uiState.forward12MonthBars[safeBarIdx]

                var chartEntered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { chartEntered = true }
                val barEntranceAnim = com.example.ui.components.rememberSpringFloatAnimatable(
                    targetValue = if (chartEntered) 1f else 0f,
                    initialValue = 0f,
                    springSpec = com.example.ui.components.TarazinoMotionSpecs.chartSweepSpring()
                )

                TarazinoGlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TarazinoSectionHeader(
                            title = "چشم‌انداز بار اقساط ۱۲ ماه آینده",
                            subtitle = "مستقیماً روی هر ستون نمودار یا نام ماه لمس کنید",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Focused Month Readout Card
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(0.9.dp, ext.cardBorderTop),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    TarazinoAutoSizeText(
                                        text = "ماه ${focusedBar.monthLabelFa}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        minFontSize = 10.sp
                                    )
                                    TarazinoAutoSizeText(
                                        text = "کل بار ماه: ${
                                            PersianCurrencyEngine.formatCompactAmount(
                                                amountToman = focusedBar.totalDebtToman,
                                                unit = unit,
                                                includeUnit = true,
                                                privacyMasked = masked
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        minFontSize = 8.5.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "مانده",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        TarazinoAutoSizeText(
                                            text = formatCompactPersianToman(
                                                if (unit == CurrencyUnit.RIAL) focusedBar.unpaidToman * 10L else focusedBar.unpaidToman,
                                                masked
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ext.warning,
                                            maxLines = 1,
                                            minFontSize = 9.5.sp
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "پرداخت‌شده",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        TarazinoAutoSizeText(
                                            text = formatCompactPersianToman(
                                                if (unit == CurrencyUnit.RIAL) focusedBar.paidToman * 10L else focusedBar.paidToman,
                                                masked
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ext.positive,
                                            maxLines = 1,
                                            minFontSize = 9.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val maxMonthly = uiState.forward12MonthBars.maxOfOrNull { it.totalDebtToman }
                            ?.coerceAtLeast(1L) ?: 1L
                        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        val primaryHighlight = MaterialTheme.colorScheme.primary

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .pointerInput(uiState.forward12MonthBars) {
                                    detectTapGestures { offset ->
                                        val count = uiState.forward12MonthBars.size
                                        if (count > 0 && size.width > 0) {
                                            val slotW = size.width.toFloat() / count.toFloat()
                                            // RTL mapping: index 0 is on the far right
                                            val rtlIdx = ((size.width - offset.x) / slotW)
                                                .toInt()
                                                .coerceIn(0, count - 1)
                                            selectedForwardBarIndex = rtlIdx
                                        }
                                    }
                                }
                                .drawWithCache {
                                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                    val gridStrokePx = 1.dp.toPx()
                                    val barCornerR = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                                    val slotCornerR = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    val slotInsetPx = 2.dp.toPx()
                                    val focusedWarnBrush = Brush.verticalGradient(
                                        listOf(ext.warning, ext.warning.copy(alpha = 0.80f))
                                    )
                                    val regularWarnBrush = Brush.verticalGradient(
                                        listOf(ext.warning.copy(alpha = 0.62f), ext.warning.copy(alpha = 0.28f))
                                    )
                                    val focusedPosBrush = Brush.verticalGradient(
                                        listOf(ext.positive, ext.positive.copy(alpha = 0.80f))
                                    )
                                    val regularPosBrush = Brush.verticalGradient(
                                        listOf(ext.positive.copy(alpha = 0.78f), ext.positive.copy(alpha = 0.48f))
                                    )
                                    val maxBarWidthPx = 22.dp.toPx()

                                    onDrawBehind {
                                        val barEntrance = barEntranceAnim.value
                                        for (lineIdx in 0..3) {
                                            val y = size.height * (lineIdx / 3f)
                                            drawLine(
                                                color = gridColor,
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = gridStrokePx,
                                                pathEffect = dashEffect
                                            )
                                        }

                                        val barCount = uiState.forward12MonthBars.size
                                        if (barCount == 0) return@onDrawBehind
                                        val slotWidth = size.width / barCount
                                        val barWidth = (slotWidth * 0.54f).coerceAtMost(maxBarWidthPx)

                                        uiState.forward12MonthBars.forEachIndexed { idx, bar ->
                                            val isFocused = idx == safeBarIdx
                                            val slotLeft = size.width - ((idx + 1) * slotWidth)
                                            val x = slotLeft + (slotWidth - barWidth) / 2f

                                            if (isFocused) {
                                                drawRoundRect(
                                                    color = primaryHighlight.copy(alpha = 0.12f),
                                                    topLeft = Offset(slotLeft + slotInsetPx, 0f),
                                                    size = Size((slotWidth - slotInsetPx * 2f).coerceAtLeast(barWidth), size.height),
                                                    cornerRadius = slotCornerR
                                                )
                                            }

                                            val totalRatio = (bar.totalDebtToman.toFloat() / maxMonthly.toFloat()).coerceIn(0.05f, 1f)
                                            val paidRatio = (bar.paidToman.toFloat() / maxMonthly.toFloat()).coerceIn(0f, totalRatio)
                                            val totalH = size.height * totalRatio * barEntrance
                                            val paidH = size.height * paidRatio * barEntrance

                                            drawRoundRect(
                                                brush = if (isFocused) focusedWarnBrush else regularWarnBrush,
                                                topLeft = Offset(x, size.height - totalH),
                                                size = Size(barWidth, totalH),
                                                cornerRadius = barCornerR
                                            )
                                            if (paidH > 0f) {
                                                drawRoundRect(
                                                    brush = if (isFocused) focusedPosBrush else regularPosBrush,
                                                    topLeft = Offset(x, size.height - paidH),
                                                    size = Size(barWidth, paidH),
                                                    cornerRadius = barCornerR
                                                )
                                            }
                                        }
                                    }
                                }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Interactive Compact Horizontal Month Selector Pills
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            uiState.forward12MonthBars.forEachIndexed { idx, bar ->
                                val isSel = idx == safeBarIdx
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier.tarazinoPressScale(
                                        scaleDown = 0.94f,
                                        onClick = { selectedForwardBarIndex = idx }
                                    )
                                ) {
                                    Text(
                                        text = bar.monthLabelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (isSel) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 4. VISUAL DEBT PAYOFF SIMULATOR & ACCELERATED PAYOFF TIMELINES
        // =========================================================================
        item(key = "intel_visual_debt_payoff_simulator_card", contentType = "intel_simulator_card") {
            com.example.ui.components.VisualDebtPayoffSimulatorCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                extraMonthlyPaymentToman = uiState.extraPayoffBudgetToman,
                onExtraMonthlyPaymentChange = onUpdateExtraPayoffBudget,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        item(key = "intel_debt_free_accelerator_card", contentType = "intel_simulator_card") {
            DebtFreeAcceleratorSliderCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                extraMonthlyBudgetToman = uiState.extraPayoffBudgetToman,
                onExtraMonthlyBudgetChange = onUpdateExtraPayoffBudget,
                currencyUnit = unit,
                privacyMasked = masked,
                modifier = Modifier.tourSpotlightTarget("intel_payoff_simulator")
            )
        }

        uiState.payoffSimulation?.let { sim ->
            item(key = "intel_payoff_simulator_card", contentType = "intel_simulator_card") {
                TarazinoGlassCard(
                    modifier = Modifier.testTag("intel_payoff_simulator_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TarazinoSectionHeader(
                            title = "اولویت‌بندی تسویه بدهی‌ها (بهمن در برابر گلوله برفی)",
                            subtitle = "همگام با بودجه مازاد ماهانه انتخاب‌شده در اسلایدر بالا",
                            icon = Icons.Default.RocketLaunch,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            trailing = if (onOpenDebtStrategyCalculator != null) {
                                {
                                    OutlinedButton(
                                        onClick = onOpenDebtStrategyCalculator,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("intel_open_debt_strategy_calc_btn")
                                    ) {
                                        Text(
                                            text = "محاسبه‌گر کامل",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else null
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricMiniCard(
                                label = "زمان تسویه عادی",
                                value = "${PersianCurrencyEngine.toPersianDigits(sim.baselineMonthsToClear.toString())} ماه",
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniCard(
                                label = "با بودجه مازاد",
                                value = "${PersianCurrencyEngine.toPersianDigits(sim.avalancheMonthsToClear.toString())} ماه",
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniCard(
                                label = "صرفه‌جویی زمانی",
                                value = "${PersianCurrencyEngine.toPersianDigits(sim.monthsSavedAvalanche.toString())} ماه زودتر!",
                                color = ext.warning,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                0.8.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "تاریخ دقیق شمسی آزادی کامل از بدهی: «${
                                        JalaliCalendarEngine.formatJalaliVerbose(sim.projectedAcceleratedDateJalali)
                                    }»",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = sim.recommendationFa,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Symmetrical 2-Column Segmented Strategy Selector
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StrategySegmentButton(
                                    selected = selectedStrategyTab == 0,
                                    titleFa = "استراتژی بهمن",
                                    subtitleFa = "حداقل ریسک و هزینه",
                                    icon = Icons.Default.Shield,
                                    accentColor = ext.warning,
                                    onClick = { selectedStrategyTab = 0 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("strategy_segment_avalanche")
                                )
                                StrategySegmentButton(
                                    selected = selectedStrategyTab == 1,
                                    titleFa = "استراتژی گلوله برفی",
                                    subtitleFa = "حذف سریع خرده‌بدهی",
                                    icon = Icons.Default.Speed,
                                    accentColor = ext.positive,
                                    onClick = { selectedStrategyTab = 1 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("strategy_segment_snowball")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        com.example.ui.components.TarazinoSpringScreenTransition(
                            targetState = selectedStrategyTab,
                            channelKey = "nav_intelligence_strategy_tab",
                            slideOffsetPx = 22f,
                            directionResolver = { prev, curr -> if (curr >= prev) -1 else 1 }
                        ) { activeTab ->
                            val targetList = if (activeTab == 0) sim.avalancheOrder else sim.snowballOrder
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .testTag("intelligence_payoff_steps_lazy_list")
                            ) {
                                itemsIndexed(
                                    items = targetList,
                                    key = { _, step -> "payoff_step_${activeTab}_${step.obligationId}" },
                                    contentType = { _, _ -> "payoff_step_row" }
                                ) { idx, step ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring(),
                                                placementSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                                fadeOutSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring()
                                            )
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
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                ) {
                                                    Text(
                                                        text = PersianCurrencyEngine.toPersianDigits((idx + 1).toString()),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    TarazinoAutoSizeText(
                                                        text = step.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        minFontSize = 10.sp
                                                    )
                                                    TarazinoAutoSizeText(
                                                        text = "${step.counterpartyName} • تسویه کامل در ماه ${
                                                            PersianCurrencyEngine.toPersianDigits(step.estimatedClearMonthIndex.toString())
                                                        }",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        minFontSize = 8.5.sp
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            FormattedMoneyText(
                                                amountToman = step.remainingToman,
                                                unit = unit,
                                                privacyMasked = masked,
                                                style = MaterialTheme.typography.labelLarge,
                                                numberColor = MaterialTheme.colorScheme.onSurface,
                                                minFontSize = 9.sp,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.widthIn(max = 148.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 4.28. DYNAMIC NET WORTH TRACKER CHART (ASSETS VS LIABILITIES OVER TIME)
        // =========================================================================
        item(key = "intel_net_worth_tracker_chart_card", contentType = "intel_simulator_card") {
            com.example.ui.components.NetWorthTrackerChartCard(
                snapshots = uiState.netWorthSnapshots,
                obligations = uiState.obligations,
                installments = uiState.installments,
                subRecords = uiState.subRecords,
                savingsGoals = uiState.savingsGoals,
                currencyUnit = unit,
                privacyMasked = masked,
                onSaveSnapshot = onSaveNetWorthSnapshot
            )
        }

        // =========================================================================
        // 4.30. SIMPLE OFFLINE CURRENCY CONVERTER & CUSTOM EXCHANGE RATES
        // =========================================================================
        item(key = "intel_simple_offline_currency_converter_card", contentType = "intel_simulator_card") {
            com.example.ui.components.SimpleOfflineCurrencyConverterCard(
                manualRates = uiState.manualFxRates,
                currencyUnit = unit,
                privacyMasked = masked,
                domesticRemainingDebtToman = uiState.totalDebtRemainingToman,
                onUpdateBuiltInRate = onUpdateManualFxRate,
                onResetBuiltInRate = onResetManualFxRate,
                onShowToast = onShowToast
            )
        }

        // =========================================================================
        // 4.35. STANDALONE EMI (EQUATED MONTHLY INSTALLMENT) LOAN CALCULATOR
        // =========================================================================
        item(key = "intel_standalone_emi_calculator_card", contentType = "intel_simulator_card") {
            com.example.ui.components.LoanEmiCalculatorCard(
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 4.4. SINGLE-DEBT EXTRA MONTHLY PAYMENT TIME & INTEREST SAVINGS TOOL
        // =========================================================================
        item(key = "intel_single_debt_extra_payment_tool_card", contentType = "intel_simulator_card") {
            com.example.ui.components.SingleDebtExtraPaymentToolCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 4.45. INTERACTIVE DEBT SNOWBALL VS. AVALANCHE MULTI-CHART VISUALIZATION
        // =========================================================================
        item(key = "intel_snowball_vs_avalanche_multi_chart_card", contentType = "intel_simulator_card") {
            val vizDebts = remember(uiState.obligations, uiState.installments, uiState.counterparties) {
                val imported = com.example.domain.DebtStrategyCalculatorEngine.importFromPortfolio(
                    obligations = uiState.obligations,
                    installments = uiState.installments,
                    counterparties = uiState.counterparties
                )
                if (imported.isNotEmpty()) imported else com.example.domain.DebtStrategyCalculatorEngine.createSampleScenarioDebts()
            }
            var interactiveExtraBudget by remember(uiState.extraPayoffBudgetToman) {
                mutableLongStateOf(uiState.extraPayoffBudgetToman.coerceAtLeast(1_500_000L))
            }
            val interactiveReport = remember(vizDebts, interactiveExtraBudget, uiState.debtPriorityConfig) {
                com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
                    debts = vizDebts,
                    extraMonthlyPaymentToman = interactiveExtraBudget,
                    priorityConfig = uiState.debtPriorityConfig
                )
            }
            com.example.ui.components.DebtSnowballVsAvalancheChartCard(
                report = interactiveReport,
                activeStrategy = interactiveReport.recommendedStrategy,
                currencyUnit = unit,
                privacyMasked = masked,
                extraBudgetToman = interactiveExtraBudget,
                onChangeExtraBudget = { interactiveExtraBudget = it },
                onOpenFullCalculator = onOpenDebtStrategyCalculator
            )
        }

        // =========================================================================
        // 4.5. DEBT SNOWBALL PAYOFF ORDER & ROLLOVER CASCADE VISUALIZATION TOOL
        // =========================================================================
        item(key = "intel_debt_snowball_payoff_order_viz_card", contentType = "intel_simulator_card") {
            val snowballDebts = remember(uiState.obligations, uiState.installments, uiState.counterparties) {
                val imported = com.example.domain.DebtStrategyCalculatorEngine.importFromPortfolio(
                    obligations = uiState.obligations,
                    installments = uiState.installments,
                    counterparties = uiState.counterparties
                )
                if (imported.isNotEmpty()) imported else com.example.domain.DebtStrategyCalculatorEngine.createSampleScenarioDebts()
            }
            val snowballReport = remember(snowballDebts, uiState.extraPayoffBudgetToman, uiState.debtPriorityConfig) {
                com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
                    debts = snowballDebts,
                    extraMonthlyPaymentToman = uiState.extraPayoffBudgetToman,
                    priorityConfig = uiState.debtPriorityConfig
                )
            }
            var vizStrategy by remember {
                mutableStateOf(com.example.domain.DebtPayoffStrategy.SNOWBALL)
            }
            com.example.ui.components.DebtSnowballPayoffOrderVisualizationCard(
                report = snowballReport,
                activeStrategy = vizStrategy,
                onSelectStrategy = { vizStrategy = it },
                onOpenFullCalculator = onOpenDebtStrategyCalculator,
                priorityConfig = uiState.debtPriorityConfig,
                onOpenPriorityConfig = onOpenDebtPriorityConfig,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 4.55. DEBT PAYOFF GOALS (اهداف زمان‌بندی‌شده تسویه بدهی با نوار پیشرفت)
        // =========================================================================
        item(key = "intel_debt_payoff_goal_tracker_card", contentType = "intel_simulator_card") {
            com.example.ui.components.DebtPayoffGoalTrackerCard(
                goals = uiState.debtPayoffGoals,
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                subRecords = uiState.subRecords,
                currencyUnit = unit,
                privacyMasked = masked,
                onSaveDebtPayoffGoal = onSaveDebtPayoffGoal,
                onDeleteDebtPayoffGoal = onDeleteDebtPayoffGoal,
                onLogQuickPayment = onLogPartialPaymentForDebt
            )
        }

        // =========================================================================
        // 4.6. DEBT PAYOFF PROGRESS TRACKER (ردیاب پیشرفت تسویه و ثبت پرداخت جزئی)
        // =========================================================================
        item(key = "intel_debt_payoff_progress_tracker_card", contentType = "intel_simulator_card") {
            DebtPayoffProgressTrackerSection(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                subRecords = uiState.subRecords,
                currencyUnit = unit,
                privacyMasked = masked,
                onLogPartialPayment = onLogPartialPaymentForDebt,
                priorityConfig = uiState.debtPriorityConfig
            )
        }

        // =========================================================================
        // 5. DEDICATED DEBT SNOWBALL CALCULATOR MODULE (ماشین‌حساب استراتژی گلوله برفی)
        // =========================================================================
        item(key = "intel_snowball_calculator_card", contentType = "intel_simulator_card") {
            DebtSnowballCalculatorSection(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                initialExtraBudgetToman = uiState.extraPayoffBudgetToman,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 5.9. LOAN REFINANCING COMPARISON CALCULATOR (مقایسه‌گر بازتأمین مالی و تجمیع وام)
        // =========================================================================
        item(key = "intel_loan_refinancing_comparison_card", contentType = "intel_simulator_card") {
            com.example.ui.components.LoanRefinancingComparisonCard(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 6. DEBT CONSOLIDATION SIMULATOR (شبیه‌ساز تجمیع بدهی‌ها با وام کم‌بهره)
        // =========================================================================
        item(key = "intel_consolidation_simulator_card", contentType = "intel_simulator_card") {
            DebtConsolidationSimulatorSection(
                obligations = uiState.obligations,
                installments = uiState.installments,
                counterparties = uiState.counterparties,
                monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
                currencyUnit = unit,
                privacyMasked = masked
            )
        }

        // =========================================================================
        // 7. SHAMSI DEBT AMORTIZATION CALCULATOR (ماشین‌حساب استهلاک وام و اقساط شمسی)
        // =========================================================================
        item(key = "intel_amortization_calculator_card", contentType = "intel_simulator_card") {
            DebtAmortizationCalculatorSection(
                currencyUnit = unit,
                privacyMasked = masked,
                onOpenFullLoanCalculator = onOpenLoanCalculator
            )
        }

        // =========================================================================
        // 7B. INFLATION FUTURE VALUE & PURCHASING POWER ESTIMATOR (تخمین‌گر تورم)
        // =========================================================================
        item(key = "intel_inflation_estimator_card", contentType = "intel_simulator_card") {
            com.example.ui.components.InflationQuickEstimatorSection(
                currencyUnit = unit,
                privacyMasked = masked,
                onOpenFullInflationEstimator = onOpenInflationCalculator
            )
        }

        // =========================================================================
        // 7. OFFLINE MULTI-CURRENCY DEBT CONVERTER & TRACKER (مبدل آفلاین ارز و بدهی چندارزی)
        // =========================================================================
        item(key = "intel_fx_debt_converter_card", contentType = "intel_simulator_card") {
            OfflineCurrencyDebtConverterSection(
                currencyUnit = unit,
                privacyMasked = masked,
                domesticRemainingDebtToman = uiState.totalDebtRemainingToman,
                onOpenForeignTransactionRecorder = onOpenCurrencyConverter
            )
        }
    }

    if (showAiHealthAdvisorModal) {
        com.example.ui.components.AiFinancialHealthAdvisorFullScreenDialog(
            uiState = uiState,
            currencyUnit = unit,
            privacyMasked = masked,
            onDismiss = { showAiHealthAdvisorModal = false },
            onShowToast = onShowToast
        )
    }

    if (showBudgetConfigModal) {
        var newIncome by remember { mutableLongStateOf(uiState.preferences.monthlyIncomeToman) }
        var newLivingPct by remember { mutableFloatStateOf(uiState.preferences.livingExpensePercent.toFloat()) }
        var newAlertDays by remember { mutableFloatStateOf(uiState.preferences.alertAdvanceDays.toFloat()) }

        com.example.ui.components.TarazinoRtlDialog(
            onDismissRequest = { showBudgetConfigModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            TarazinoGlassCard(
                cornerRadius = 28.dp,
                accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .imePadding()
                    .padding(vertical = 16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "budget_config_form") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TarazinoIconBadge(
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = MaterialTheme.colorScheme.primary,
                            size = 42.dp,
                            iconSize = 21.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "تنظیم بودجه ماهانه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "محاسبه دقیق سقف قسط جدید و امتیاز سلامت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    MoneyInputField(
                        labelFa = "درآمد ماهانه خالص شما",
                        amountToman = newIncome,
                        currencyUnit = unit,
                        onAmountChange = { newIncome = it }
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سهم مخارج ضروری زندگی",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(newLivingPct.roundToInt().toString())}٪",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TarazinoAutoSizeText(
                            text = PersianCurrencyEngine.formatAmount(
                                (newIncome * newLivingPct.roundToInt()) / 100L,
                                unit
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Slider(
                            value = newLivingPct,
                            onValueChange = { newLivingPct = it },
                            valueRange = 25f..75f,
                            steps = 9
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "بازه هشدار پیش از سررسید",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(newAlertDays.roundToInt().toString())} روز",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.warning
                            )
                        }
                        Slider(
                            value = newAlertDays,
                            onValueChange = { newAlertDays = it },
                            valueRange = 1f..20f,
                            steps = 18
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBudgetConfigModal = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("انصراف", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onUpdateBudgetPlannerSettings(
                                    newIncome,
                                    newLivingPct.roundToInt(),
                                    newAlertDays.roundToInt()
                                )
                                showBudgetConfigModal = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("ذخیره بودجه", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialHealthSpeedometerGauge(
    score: Int,
    statusBadgeFa: String,
    dtiPercent: Int,
    statusColor: Color
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(score) { entered = true }

    val animatedFractionAnim = com.example.ui.components.rememberSpringFloatAnimatable(
        targetValue = if (entered) (score / 100f).coerceIn(0f, 1f) else 0f,
        initialValue = 0f,
        springSpec = com.example.ui.components.TarazinoMotionSpecs.chartSweepSpring()
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .height(206.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 210.dp, height = 168.dp)
                .padding(top = 6.dp)
                .drawWithCache {
                    val strokePx = 14.dp.toPx()
                    val auraExtraPx = 8.dp.toPx()
                    val safeInset = (strokePx + auraExtraPx) / 2f
                    val arcDiameter = (minOf(size.width, size.height * 1.15f) - safeInset * 2f).coerceAtLeast(80f)
                    val topLeft = Offset((size.width - arcDiameter) / 2f, safeInset)
                    val arcSize = Size(arcDiameter, arcDiameter)
                    val startAngle = 160f
                    val totalSweep = 220f
                    val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val auraStroke = Stroke(width = strokePx + auraExtraPx, cap = StrokeCap.Round)
                    val activeBrush = Brush.horizontalGradient(
                        listOf(
                            statusColor.copy(alpha = 0.65f),
                            statusColor,
                            statusColor.copy(alpha = 0.95f)
                        )
                    )
                    val radius = arcDiameter / 2f
                    val cx = topLeft.x + radius
                    val cy = topLeft.y + radius
                    val tipOuterR = 5.dp.toPx()
                    val tipInnerR = 2.8.dp.toPx()

                    onDrawBehind {
                        val activeSweep = totalSweep * animatedFractionAnim.value

                        drawArc(
                            color = trackColor,
                            startAngle = startAngle,
                            sweepAngle = totalSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = trackStroke
                        )

                        if (activeSweep > 2f) {
                            drawArc(
                                color = statusColor.copy(alpha = 0.22f),
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = auraStroke
                            )
                            drawArc(
                                brush = activeBrush,
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = trackStroke
                            )

                            val endRad = ((startAngle + activeSweep) * PI / 180.0)
                            val tipX = cx + (radius * cos(endRad)).toFloat()
                            val tipY = cy + (radius * sin(endRad)).toFloat()

                            drawCircle(color = Color.White, radius = tipOuterR, center = Offset(tipX, tipY))
                            drawCircle(color = statusColor, radius = tipInnerR, center = Offset(tipX, tipY))
                        }
                    }
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        ) {
            Text(
                text = "شاخص سلامت مالی",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = PersianCurrencyEngine.toPersianDigits(score.toString()),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = statusColor,
                    maxLines = 1
                )
                Text(
                    text = "/ ۱۰۰",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            TarazinoStatusPill(
                text = "$statusBadgeFa • فشار قسط ${PersianCurrencyEngine.toPersianDigits(dtiPercent.toString())}٪",
                accentColor = statusColor
            )
        }
    }
}

@Composable
private fun LegendDotLabel(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StrategySegmentButton(
    selected: Boolean,
    titleFa: String,
    subtitleFa: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = com.example.ui.components.rememberSpringColorAnimatable(
        targetColor = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent
    ).value
    val borderColor = com.example.ui.components.rememberSpringColorAnimatable(
        targetColor = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    ).value

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
            .border(
                width = if (selected) 1.4.dp else 0.85.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (selected) Icons.Default.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                TarazinoAutoSizeText(
                    text = titleFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    minFontSize = 9.5.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            TarazinoAutoSizeText(
                text = subtitleFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                minFontSize = 8.5.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    color: Color,
    dotColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(13.dp))
            .padding(horizontal = 9.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            TarazinoAutoSizeText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                minFontSize = 8.sp,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        TarazinoAutoSizeText(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            minFontSize = 8.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
