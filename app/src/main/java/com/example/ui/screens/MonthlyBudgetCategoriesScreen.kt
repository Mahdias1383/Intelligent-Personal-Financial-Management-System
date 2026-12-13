package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import com.example.data.SavingsGoalCategory
import com.example.data.SavingsGoalEntity
import com.example.domain.BudgetCategoryFilter
import com.example.domain.BudgetCategoryProgressItem
import com.example.domain.BudgetCategoryStatus
import com.example.domain.MonthlyBudgetSummaryReport
import com.example.domain.MonthlyBudgetTrackerEngine
import com.example.ui.animation.LocalAnimationController
import com.example.ui.animation.standardAnimateItem
import com.example.ui.components.BudgetCategoryEditorDialog
import com.example.ui.components.CustomSavingsGoalsSection
import com.example.ui.components.LogCategorySpendingDialog
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.budgetCategoryIconVector
import com.example.ui.components.formatCompactPersianToman
import com.example.ui.components.rememberSpringFloatAnimatable
import com.example.ui.components.tarazinoAmbientBackdrop
import com.example.ui.theme.LocalTarazinoColors

/**
 * Full-screen Jetpack Compose Monthly Budget Categories & Spending Tracker.
 * Allows users to define monthly budget categories (e.g., housing, food, transport),
 * log actual expenses against each limit, and monitor real-time utilization with
 * spring-animated progress bars per Persian (Jalali) month.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyBudgetCategoriesScreen(
    categories: List<BudgetCategoryEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveCategory: (
        id: Long,
        name: String,
        iconKey: BudgetCategoryIconKey,
        yearMonthJalali: String,
        monthlyLimitToman: Long,
        actualSpentToman: Long,
        notes: String
    ) -> Unit,
    onAddCategorySpending: (categoryId: Long, deltaToman: Long) -> Unit,
    onSetCategorySpent: (categoryId: Long, newSpentToman: Long) -> Unit,
    onDeleteCategory: (categoryId: Long) -> Unit,
    onCreateStarterTemplates: (yearMonthJalali: String) -> Unit,
    savingsGoals: List<SavingsGoalEntity> = emptyList(),
    monthlyIncomeToman: Long = 0L,
    monthlySavingsTargetToman: Long = 0L,
    monthlySavingsSavedToman: Long = 0L,
    currentMonthDebtDueToman: Long = 0L,
    obligations: List<com.example.data.ObligationEntity> = emptyList(),
    installments: List<com.example.data.InstallmentEntity> = emptyList(),
    counterparties: List<com.example.data.CounterpartyEntity> = emptyList(),
    events: List<com.example.data.EventEntity> = emptyList(),
    subRecords: List<com.example.data.LedgerSubRecordEntity> = emptyList(),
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
    onParseAndAutoSaveVoiceExpense: (
        transcript: String,
        yearMonthJalali: String,
        onSaved: (com.example.domain.VoiceExpenseAutoSavedRecord) -> Unit,
        onInvalidAmount: (com.example.domain.ParsedVoiceExpenseResult) -> Unit
    ) -> Unit = { _, _, _, _ -> },
    recurringBills: List<RecurringBillEntity> = emptyList(),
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
    recurringPatternReport: com.example.domain.RecurringPatternDetectionReport =
        com.example.domain.RecurringPatternDetectionReport(),
    onAcceptRecurringPatternSuggestion: (com.example.domain.RecurringTransactionPatternSuggestion, String) -> Unit = { _, _ -> },
    onAcceptAllRecurringPatternSuggestions: (String) -> Unit = {},
    onDismissRecurringPatternSuggestion: (String) -> Unit = {},
    onRestoreDismissedRecurringPatterns: () -> Unit = {},
    voiceExpenseUiState: com.example.domain.VoiceExpenseUiState = com.example.domain.VoiceExpenseUiState.Idle,
    onResetVoiceExpenseState: () -> Unit = {},
    onApplyZeroBasedBudgetPlan: (com.example.domain.ZeroBasedBudgetPlan) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current
    val todayParsed = remember { JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali()) }

    var activeYear by remember { mutableIntStateOf(todayParsed.year) }
    var activeMonth by remember { mutableIntStateOf(todayParsed.month) }
    var activeFilter by remember { mutableStateOf(BudgetCategoryFilter.ALL) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var showTopBarVoiceDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<BudgetCategoryEntity?>(null) }
    var loggingSpendingItem by remember { mutableStateOf<BudgetCategoryProgressItem?>(null) }

    val report: MonthlyBudgetSummaryReport = remember(activeYear, activeMonth, categories, activeFilter) {
        MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = activeYear,
            month = activeMonth,
            categories = categories,
            filter = activeFilter
        )
    }

    val grossProjectedBudgetToman = remember(report.totalLimitToman, monthlyIncomeToman) {
        if (report.totalLimitToman > 0L) {
            report.totalLimitToman
        } else if (monthlyIncomeToman > 0L) {
            monthlyIncomeToman / 2L
        } else {
            25_000_000L
        }
    }

    val recurringBillsImpact = remember(
        report.yearMonthJalali,
        recurringBills,
        grossProjectedBudgetToman,
        report.totalSpentToman,
        todayParsed.day
    ) {
        com.example.domain.RecurringMonthlyBillsEngine.buildBudgetImpactReport(
            yearMonthJalali = report.yearMonthJalali,
            bills = recurringBills,
            grossProjectedBudgetToman = grossProjectedBudgetToman,
            actualVariableCategorySpentToman = report.totalSpentToman,
            todayDayOfMonth = todayParsed.day
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .tarazinoAmbientBackdrop(
                backgroundColor = MaterialTheme.colorScheme.background,
                auroraPrimary = ext.auroraPrimary,
                auroraSecondary = ext.auroraSecondary,
                auroraTertiary = ext.auroraTertiary
            )
            .testTag("monthly_budget_categories_screen")
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("budget_screen_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "بازگشت",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "بودجه‌بندی ماهانه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "تعریف سقف هزینه‌ها و پیگیری مصرف واقعی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showTopBarVoiceDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("budget_top_bar_voice_mic_btn")
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.AutoAwesome,
                                contentDescription = "ثبت صوتی هزینه با میکروفون و هوش مصنوعی",
                                tint = ext.positive
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingCategory = null
                        showEditorDialog = true
                    },
                    containerColor = ext.positive,
                    contentColor = ext.onPositive,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("budget_add_category_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "افزودن دسته بودجه"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "دسته بودجه جدید",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .testTag("budget_categories_lazy_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Persian Month Switcher Strip
                    item(key = "budget_month_switcher") {
                        BudgetMonthSwitcherBar(
                            monthTitleFa = report.monthTitleFa,
                            isCurrentMonth = activeYear == todayParsed.year && activeMonth == todayParsed.month,
                            onPrevMonth = {
                                val (py, pm) = JalaliCalendarEngine.shiftJalaliYearMonth(activeYear, activeMonth, -1)
                                activeYear = py
                                activeMonth = pm
                            },
                            onNextMonth = {
                                val (ny, nm) = JalaliCalendarEngine.shiftJalaliYearMonth(activeYear, activeMonth, 1)
                                activeYear = ny
                                activeMonth = nm
                            },
                            onJumpToday = {
                                activeYear = todayParsed.year
                                activeMonth = todayParsed.month
                            }
                        )
                    }

                    // 2. Hero Overall Monthly Budget Summary Card with Animated Progress Bar & Auto-Subtracted Recurring Bills
                    item(key = "budget_hero_summary_card") {
                        MonthlyBudgetHeroSummaryCard(
                            report = report,
                            recurringBillsImpact = recurringBillsImpact,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }

                    // 2.1. Automated Zero-Based Budgeting Calculator (Needs / Wants / Debt Repayment)
                    item(
                        key = "budget_zero_based_calculator_card",
                        contentType = "budget_zbb_card"
                    ) {
                        com.example.ui.components.ZeroBasedBudgetCalculatorCard(
                            savedMonthlyIncomeToman = monthlyIncomeToman,
                            obligations = obligations,
                            installments = installments,
                            recurringBills = recurringBills,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onApplyZeroBasedPlan = onApplyZeroBasedBudgetPlan
                        )
                    }

                    // 2.2. Circular Progress Chart (Current Month Total Spending vs Monthly Budget Limit)
                    item(key = "budget_circular_progress_chart_card") {
                        val fallbackMonthlyBudgetLimit = remember(monthlyIncomeToman) {
                            if (monthlyIncomeToman > 0L) (monthlyIncomeToman / 2L) else 25_000_000L
                        }
                        com.example.ui.components.MonthlyBudgetCircularProgressChartCard(
                            report = report,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            fallbackMonthlyBudgetLimitToman = fallbackMonthlyBudgetLimit,
                            fallbackSpentToman = currentMonthDebtDueToman,
                            onCreateStarterTemplates = {
                                onCreateStarterTemplates(report.yearMonthJalali)
                            }
                        )
                    }

                    // 2.25. Dynamic Monthly Spending by Category Pie Chart & Biggest Expense Drivers
                    item(
                        key = "budget_spending_category_pie_chart_card",
                        contentType = "budget_spending_pie_chart"
                    ) {
                        com.example.ui.components.MonthlySpendingCategoryPieChartCard(
                            budgetCategories = categories,
                            recurringBills = recurringBills,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            year = activeYear,
                            month = activeMonth,
                            onCreateStarterCategories = {
                                onCreateStarterTemplates(report.yearMonthJalali)
                            }
                        )
                    }

                    // 2.26. Proactive Budget Coach (Rolling 30-Day Spending Behavior -> Daily Limits for Savings Goal)
                    item(
                        key = "budget_proactive_daily_coach_card",
                        contentType = "budget_proactive_daily_coach"
                    ) {
                        com.example.ui.components.ProactiveBudgetCoachCard(
                            budgetCategories = categories,
                            obligations = obligations,
                            installments = installments,
                            counterparties = counterparties,
                            recurringBills = recurringBills,
                            events = events,
                            subRecords = subRecords,
                            savingsGoals = savingsGoals,
                            monthlyIncomeToman = monthlyIncomeToman,
                            monthlySavingsTargetToman = monthlySavingsTargetToman,
                            monthlySavingsSavedToman = monthlySavingsSavedToman,
                            fallbackCurrentMonthDebtDueToman = currentMonthDebtDueToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            initiallyExpanded = true,
                            onApplySuggestedCategoryLimits = { suggestions ->
                                val byId = categories.associateBy { it.id }
                                suggestions.forEach { sug ->
                                    val existing = byId[sug.categoryId] ?: return@forEach
                                    val updatedMonthlyLimit = sug.suggestedMonthlyLimitToman.coerceAtLeast(100_000L)
                                    onSaveCategory(
                                        existing.id,
                                        existing.name,
                                        existing.iconKeyEnum,
                                        existing.yearMonthJalali,
                                        updatedMonthlyLimit,
                                        existing.actualSpentToman,
                                        existing.notes
                                    )
                                }
                            }
                        )
                    }

                    // 2.28. AI-Driven Remaining-Month Budget Forecasting Tool (Historical Patterns + Gemini AI)
                    item(
                        key = "budget_ai_remaining_month_forecast_card",
                        contentType = "budget_ai_remaining_month_forecast"
                    ) {
                        com.example.ui.components.AiRemainingMonthBudgetForecastCard(
                            budgetCategories = categories,
                            recurringBills = recurringBills,
                            monthlyIncomeToman = monthlyIncomeToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            targetYear = activeYear,
                            targetMonth = activeMonth
                        )
                    }

                    // 2.3. Automated 50% / 80% / 100% Monthly Spending Limit Notification System Card
                    item(
                        key = "budget_50_80_100_alert_notification_card",
                        contentType = "budget_milestone_alert_card"
                    ) {
                        com.example.ui.components.MonthlyBudgetSpendingAlertCard(
                            categories = categories,
                            activeYear = activeYear,
                            activeMonth = activeMonth,
                            fallbackMonthlyLimitToman = grossProjectedBudgetToman,
                            fallbackMonthlySpentToman = recurringBillsImpact.autoDeductedRecurringBillsToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }

                    // 2.4. Recurring Monthly Bills Manager Section (Rent, Subscriptions, Fixed Utilities)
                    item(
                        key = "budget_recurring_monthly_bills_section",
                        contentType = "recurring_monthly_bills_section"
                    ) {
                        com.example.ui.components.RecurringMonthlyBillsSection(
                            yearMonthJalali = report.yearMonthJalali,
                            recurringBills = recurringBills,
                            grossProjectedBudgetToman = grossProjectedBudgetToman,
                            actualVariableCategorySpentToman = report.totalSpentToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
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
                                    report.yearMonthJalali,
                                    notes
                                )
                            },
                            onToggleBillAutoDeduct = onToggleRecurringBillAutoDeduct,
                            onToggleBillActive = onToggleRecurringBillActive,
                            onToggleBillPaidForMonth = onToggleRecurringBillPaidForMonth,
                            onDeleteRecurringBill = onDeleteRecurringBill,
                            onCreateStarterRecurringBills = onCreateStarterRecurringBills,
                            patternReport = recurringPatternReport,
                            onAcceptPatternSuggestion = { suggestion ->
                                onAcceptRecurringPatternSuggestion(suggestion, report.yearMonthJalali)
                            },
                            onAcceptAllPatternSuggestions = {
                                onAcceptAllRecurringPatternSuggestions(report.yearMonthJalali)
                            },
                            onDismissPatternSuggestion = onDismissRecurringPatternSuggestion,
                            onRestoreDismissedPatterns = onRestoreDismissedRecurringPatterns
                        )
                    }

                    // 2.5. Voice Expense Microphone & Firebase AI Logic Parser Card
                    item(key = "budget_voice_expense_mic_card") {
                        com.example.ui.components.VoiceExpenseMicrophoneCard(
                            yearMonthJalali = report.yearMonthJalali,
                            monthTitleFa = report.monthTitleFa,
                            currencyUnit = currencyUnit,
                            onParseAndAutoSaveVoiceExpense = onParseAndAutoSaveVoiceExpense,
                            voiceUiState = voiceExpenseUiState,
                            onResetVoiceState = onResetVoiceExpenseState
                        )
                    }

                    // 3. Status Filter Chips
                    if (report.allItems.isNotEmpty()) {
                        item(key = "budget_status_filter_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BudgetCategoryFilter.entries.forEach { filter ->
                                    val selected = activeFilter == filter
                                    FilterChip(
                                        selected = selected,
                                        onClick = { activeFilter = filter },
                                        label = {
                                            Text(
                                                text = filter.labelFa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                                            selectedLabelColor = ext.positive
                                        ),
                                        modifier = Modifier.testTag("budget_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // 4. Budget Category Cards or Empty State
                    if (report.allItems.isEmpty()) {
                        item(key = "budget_empty_state") {
                            EmptyMonthlyBudgetStateCard(
                                monthTitleFa = report.monthTitleFa,
                                onAddCustom = {
                                    editingCategory = null
                                    showEditorDialog = true
                                },
                                onCreateStarterTemplates = {
                                    onCreateStarterTemplates(report.yearMonthJalali)
                                }
                            )
                        }
                    } else if (report.filteredItems.isEmpty()) {
                        item(key = "budget_filter_empty") {
                            TarazinoGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "هیچ دسته‌ای با این فیلتر وضعیت وجود ندارد.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    TextButton(onClick = { activeFilter = BudgetCategoryFilter.ALL }) {
                                        Text("نمایش همه دسته‌ها", color = ext.positive, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = report.filteredItems,
                            key = { "budget_cat_${it.entity.id}" },
                            contentType = { "budget_category_card" }
                        ) { item ->
                            BudgetCategoryTrackingCard(
                                item = item,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onLogSpending = { loggingSpendingItem = item },
                                onEdit = {
                                    editingCategory = item.entity
                                    showEditorDialog = true
                                },
                                onDelete = { onDeleteCategory(item.entity.id) },
                                modifier = standardAnimateItem(animController)
                            )
                        }
                    }

                    // 5. Custom Savings Goals Section Integrated with Active Monthly Budget Surplus
                    item(
                        key = "budget_custom_savings_goals_section",
                        contentType = "custom_savings_goals_section"
                    ) {
                        CustomSavingsGoalsSection(
                            savingsGoals = savingsGoals,
                            budgetReport = report,
                            budgetCategories = categories,
                            monthlyIncomeToman = monthlyIncomeToman,
                            currentMonthDebtDueToman = currentMonthDebtDueToman,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onSaveGoal = onSaveSavingsGoal,
                            onAddContribution = onAddSavingsGoalContribution,
                            onSetSavedAmount = onSetSavingsGoalSavedAmount,
                            onDeleteGoal = onDeleteSavingsGoal
                        )
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        BudgetCategoryEditorDialog(
            initialCategory = editingCategory,
            yearMonthJalali = report.yearMonthJalali,
            monthTitleFa = report.monthTitleFa,
            onDismiss = {
                showEditorDialog = false
                editingCategory = null
            },
            onSave = { id, name, iconKey, limit, spent, notes ->
                onSaveCategory(
                    id,
                    name,
                    iconKey,
                    editingCategory?.yearMonthJalali ?: report.yearMonthJalali,
                    limit,
                    spent,
                    notes
                )
                showEditorDialog = false
                editingCategory = null
            }
        )
    }

    loggingSpendingItem?.let { target ->
        LogCategorySpendingDialog(
            item = target,
            currencyUnit = currencyUnit,
            onDismiss = { loggingSpendingItem = null },
            onConfirmAddDelta = { delta ->
                onAddCategorySpending(target.entity.id, delta)
                loggingSpendingItem = null
            },
            onConfirmSetExactSpent = { newSpent ->
                onSetCategorySpent(target.entity.id, newSpent)
                loggingSpendingItem = null
            }
        )
    }

    if (showTopBarVoiceDialog) {
        com.example.ui.components.VoiceExpenseMicrophoneDialog(
            yearMonthJalali = report.yearMonthJalali,
            monthTitleFa = report.monthTitleFa,
            currencyUnit = currencyUnit,
            voiceUiState = voiceExpenseUiState,
            onResetVoiceState = onResetVoiceExpenseState,
            onDismiss = { showTopBarVoiceDialog = false },
            onParseAndAutoSave = { transcript, onSaved, onInvalid ->
                onParseAndAutoSaveVoiceExpense(
                    transcript,
                    report.yearMonthJalali,
                    onSaved,
                    onInvalid
                )
            }
        )
    }
}

@Composable
private fun BudgetMonthSwitcherBar(
    monthTitleFa: String,
    isCurrentMonth: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevMonth,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("budget_prev_month_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "ماه قبل",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = monthTitleFa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("budget_active_month_title")
                )
                Text(
                    text = if (isCurrentMonth) "دوره بودجه ماه جاری" else "برنامه بودجه ماه انتخاب‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isCurrentMonth) {
                    TextButton(
                        onClick = onJumpToday,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Today,
                            contentDescription = "ماه جاری",
                            tint = ext.positive,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("امروز", color = ext.positive, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_next_month_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "ماه بعد",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyBudgetHeroSummaryCard(
    report: MonthlyBudgetSummaryReport,
    recurringBillsImpact: com.example.domain.RecurringMonthlyBillsBudgetImpactReport? = null,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val animatedFraction = rememberSpringFloatAnimatable(
        targetValue = report.overallProgressFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val statusColor = when (report.overallStatus) {
        BudgetCategoryStatus.OVER_BUDGET -> ext.danger
        BudgetCategoryStatus.WARNING -> ext.warning
        BudgetCategoryStatus.HEALTHY -> ext.positive
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = statusColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_budget_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PieChart,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "خلاصه کل بودجه ${report.monthTitleFa}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(report.allItems.size.toString())} دسته فعال",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TarazinoStatusPill(
                    text = "${PersianCurrencyEngine.toPersianDigits(report.overallUtilizationPercent.toString())}٪ مصرف",
                    accentColor = statusColor
                )
            }

            // Overall Animated Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("monthly_budget_overall_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(statusColor.copy(alpha = 0.85f), statusColor)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "هزینه‌شده: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(report.totalSpentToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = "سقف کل: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(report.totalLimitToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Automatic Recurring Monthly Bills Subtraction Strip
            if (recurringBillsImpact != null && recurringBillsImpact.autoDeductedRecurringBillsToman > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hero_recurring_bills_auto_deduction_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "کسر خودکار قبوض و اجاره ثابت ماهانه:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "− " + PersianCurrencyEngine.formatAmount(
                                    amountToman = recurringBillsImpact.autoDeductedRecurringBillsToman,
                                    unit = currencyUnit,
                                    privacyMasked = privacyMasked
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFDAB978)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "بودجه خالص پیش‌بینی‌شده پس از قبوض ثابت:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = PersianCurrencyEngine.formatAmount(
                                    amountToman = recurringBillsImpact.netProjectedBudgetAfterBillsToman,
                                    unit = currencyUnit,
                                    privacyMasked = privacyMasked
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Remaining vs Overspent Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (report.totalOverspentToman > 0L) "میزان عبور از سقف بودجه ماهانه:" else "باقی‌مانده قابل خرج در این ماه:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (privacyMasked) {
                            "••••"
                        } else if (report.totalOverspentToman > 0L) {
                            PersianCurrencyEngine.formatAmount(report.totalOverspentToman, currencyUnit)
                        } else {
                            PersianCurrencyEngine.formatAmount(report.totalRemainingToman, currencyUnit)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = statusColor
                    )
                }
            }

            // Status Counts Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BudgetStatusCountChip(
                    label = "امن",
                    count = report.healthyCount,
                    accentColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                BudgetStatusCountChip(
                    label = "نزدیک سقف",
                    count = report.warningCount,
                    accentColor = ext.warning,
                    modifier = Modifier.weight(1f)
                )
                BudgetStatusCountChip(
                    label = "عبور از سقف",
                    count = report.overBudgetCount,
                    accentColor = ext.danger,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BudgetStatusCountChip(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = PersianCurrencyEngine.toPersianDigits(count.toString()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BudgetCategoryTrackingCard(
    item: BudgetCategoryProgressItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onLogSpending: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val animatedProgress = rememberSpringFloatAnimatable(
        targetValue = item.progressBarFraction,
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val categoryAccent = Color(item.entity.colorHex)
    val barColor = when (item.status) {
        BudgetCategoryStatus.OVER_BUDGET -> ext.danger
        BudgetCategoryStatus.WARNING -> ext.warning
        BudgetCategoryStatus.HEALTHY -> categoryAccent
    }

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        accentBorderColor = if (item.status == BudgetCategoryStatus.OVER_BUDGET) ext.danger else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("budget_category_card_${item.entity.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Icon + Title + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(categoryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = budgetCategoryIconVector(item.entity.iconKeyEnum),
                        contentDescription = item.entity.name,
                        tint = categoryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.entity.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.entity.notes.isNotBlank()) {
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
                    text = "${PersianCurrencyEngine.toPersianDigits(item.utilizationPercent.toString())}٪",
                    accentColor = barColor
                )
            }

            // Spring-Animated Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("budget_category_progress_${item.entity.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خرج‌شده: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(item.spentToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                    Text(
                        text = "سقف: ${
                            if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(item.limitToman, currencyUnit)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Remaining / Overspent Status Line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.status == BudgetCategoryStatus.OVER_BUDGET) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "عبور از سقف",
                            tint = ext.danger,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = if (item.overspentToman > 0L) {
                            "عبور از سقف: ${formatCompactPersianToman(item.overspentToman, privacyMasked)}"
                        } else {
                            "باقی‌مانده: ${formatCompactPersianToman(item.remainingToman, privacyMasked)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (item.overspentToman > 0L) ext.danger else ext.positive
                    )
                }

                Text(
                    text = item.status.labelFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = barColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            // Action Controls Row (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onLogSpending,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.positive.copy(alpha = 0.16f),
                        contentColor = ext.positive
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_log_spend_btn_${item.entity.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "ثبت هزینه",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ثبت هزینه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("budget_edit_btn_${item.entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش دسته بودجه",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("budget_delete_btn_${item.entity.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف دسته بودجه",
                            tint = ext.danger.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMonthlyBudgetStateCard(
    monthTitleFa: String,
    onAddCustom: () -> Unit,
    onCreateStarterTemplates: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    TarazinoGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = "بدون بودجه ماهانه",
                tint = ext.positive.copy(alpha = 0.8f),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "هنوز دسته‌بندی بودجه‌ای برای $monthTitleFa تعریف نشده است",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "دسته‌هایی مانند مسکن، خوراک، حمل‌ونقل و قبوض را تعریف کنید تا مصرف واقعی خود را با نوار پیشرفت پیگیری نمایید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onCreateStarterTemplates,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("budget_empty_starter_templates_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ایجاد دسته‌های پیشنهادی (مسکن، خوراک، حمل‌ونقل، قبوض)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onAddCustom,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("budget_empty_add_custom_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تعریف دسته بودجه دلخواه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
