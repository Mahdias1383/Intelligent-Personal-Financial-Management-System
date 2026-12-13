package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.CalculatorDebtItem
import com.example.domain.DebtPayoffStrategy
import com.example.domain.DebtSortCriterion
import com.example.domain.DebtStrategyCalculatorEngine
import com.example.domain.DebtStrategyComparisonReport
import com.example.domain.DebtStrategyPayoffMilestone
import com.example.domain.SingleStrategyProjection
import com.example.ui.animation.LocalAnimationController
import com.example.ui.animation.standardAnimateItem
import com.example.ui.components.DebtPayoffComparisonChartCard
import com.example.ui.components.DebtStrategyItemEditorDialog
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.formatCompactPersianToman
import com.example.ui.components.tarazinoAmbientBackdrop
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Dedicated full-screen **Debt Snowball / Avalanche Calculator Screen**.
 *
 * Allows users to:
 * 1. Input, edit, and remove multiple debts (or import active obligations with 1 tap)
 * 2. Sort debts dynamically by annual interest rate or remaining balance
 * 3. Adjust extra monthly payoff budget and switch between Avalanche and Snowball
 * 4. Visualize projected total interest savings, Persian (Jalali) debt-free date,
 *    dual-strategy balance curves, and prioritized payoff milestones
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtStrategyCalculatorScreen(
    portfolioObligations: List<ObligationEntity>,
    portfolioInstallments: List<InstallmentEntity>,
    portfolioCounterparties: List<CounterpartyEntity>,
    initialExtraBudgetToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onBack: () -> Unit,
    portfolioSubRecords: List<com.example.data.LedgerSubRecordEntity> = emptyList(),
    onLogPartialPaymentForDebt: (obligationId: Long, amountToman: Long, paymentDateJalali: String, note: String) -> Unit = { _, _, _, _ -> },
    debtPriorityConfig: com.example.domain.DebtPriorityConfig = com.example.domain.DebtPriorityConfig(),
    onOpenDebtPriorityConfig: (() -> Unit)? = null,
    debtPayoffGoals: List<com.example.data.DebtPayoffGoalEntity> = emptyList(),
    onSaveDebtPayoffGoal: (obligationId: Long, targetDateJalali: String, monthlyCommitmentToman: Long, note: String) -> Unit = { _, _, _, _ -> },
    onDeleteDebtPayoffGoal: (obligationId: Long) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val portfolioDebts = remember(portfolioObligations, portfolioInstallments, portfolioCounterparties) {
        DebtStrategyCalculatorEngine.importFromPortfolio(
            obligations = portfolioObligations,
            installments = portfolioInstallments,
            counterparties = portfolioCounterparties
        )
    }

    var debts by remember {
        mutableStateOf(
            if (portfolioDebts.isNotEmpty()) portfolioDebts else DebtStrategyCalculatorEngine.createSampleScenarioDebts()
        )
    }
    var hasCustomEdits by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(portfolioDebts) {
        if (!hasCustomEdits && portfolioDebts.isNotEmpty()) {
            debts = portfolioDebts
        }
    }
    var activeStrategy by remember { mutableStateOf(DebtPayoffStrategy.SNOWBALL) }
    var sortCriterion by remember { mutableStateOf(DebtSortCriterion.BALANCE_ASC) }
    var extraBudgetToman by remember { mutableLongStateOf(initialExtraBudgetToman.coerceAtLeast(0L)) }
    var extraBudgetInput by remember { mutableStateOf(initialExtraBudgetToman.coerceAtLeast(0L).toString()) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<CalculatorDebtItem?>(null) }

    val sortedDebts = remember(debts, sortCriterion) {
        DebtStrategyCalculatorEngine.sortDebts(debts, sortCriterion)
    }

    val report: DebtStrategyComparisonReport = remember(debts, extraBudgetToman, debtPriorityConfig) {
        DebtStrategyCalculatorEngine.compareStrategies(
            debts = debts,
            extraMonthlyPaymentToman = extraBudgetToman,
            priorityConfig = debtPriorityConfig
        )
    }

    val activeProjection: SingleStrategyProjection = remember(report, activeStrategy) {
        if (activeStrategy == DebtPayoffStrategy.AVALANCHE) report.avalanche else report.snowball
    }
    val milestoneByDebtId = remember(activeProjection.milestones) {
        activeProjection.milestones.associateBy { it.debt.id }
    }
    val activeAccent = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) ext.positive else ext.info

    Box(
        modifier = Modifier
            .fillMaxSize()
            .tarazinoAmbientBackdrop(
                backgroundColor = MaterialTheme.colorScheme.background,
                auroraPrimary = ext.auroraPrimary,
                auroraSecondary = ext.auroraSecondary,
                auroraTertiary = ext.auroraTertiary
            )
            .testTag("debt_strategy_calculator_screen")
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
                                .testTag("debt_strategy_back_btn")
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
                                text = "محاسبه‌گر بهمن و گلوله برفی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "مقایسه صرفه‌جویی سود و تاریخ آزادی از بدهی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (portfolioDebts.isNotEmpty()) {
                            TextButton(
                                onClick = { debts = portfolioDebts },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("debt_strategy_import_portfolio_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "ورود بدهی‌های ثبت‌شده",
                                    tint = ext.positive,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "بدهی‌های من",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.positive
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingDebt = null
                        showEditorDialog = true
                    },
                    containerColor = activeAccent,
                    contentColor = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) ext.onPositive else Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("debt_strategy_add_debt_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "افزودن بدهی جدید"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "افزودن بدهی", fontWeight = FontWeight.ExtraBold)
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
                        .testTag("debt_strategy_lazy_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Strategy Selector & Extra Monthly Payment Controls
                    item(key = "debt_strategy_controls_card") {
                        StrategySelectorAndBudgetCard(
                            activeStrategy = activeStrategy,
                            extraBudgetToman = extraBudgetToman,
                            extraBudgetInput = extraBudgetInput,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onSelectStrategy = { nextStrategy ->
                                activeStrategy = nextStrategy
                                sortCriterion = if (nextStrategy == DebtPayoffStrategy.AVALANCHE) {
                                    DebtSortCriterion.INTEREST_RATE_DESC
                                } else {
                                    DebtSortCriterion.BALANCE_ASC
                                }
                            },
                            onChangeExtraBudget = { nextValue ->
                                extraBudgetToman = nextValue.coerceAtLeast(0L)
                                extraBudgetInput = extraBudgetToman.toString()
                            },
                            onChangeExtraBudgetInput = { raw ->
                                val cleaned = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                                extraBudgetInput = cleaned
                                extraBudgetToman = cleaned.toLongOrNull() ?: 0L
                            }
                        )
                    }

                    // 2. Hero Summary Card: Projected Debt-Free Date & Total Interest Savings
                    if (report.debtsCount > 0) {
                        item(key = "debt_strategy_hero_summary") {
                            DebtStrategyHeroSummaryCard(
                                report = report,
                                activeProjection = activeProjection,
                                activeAccent = activeAccent,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        // 3. Interactive Multi-Chart Snowball vs. Avalanche Studio (Area, Cumulative Interest, Grouped Bars)
                        item(key = "debt_strategy_visual_chart") {
                            com.example.ui.components.DebtSnowballVsAvalancheChartCard(
                                report = report,
                                activeStrategy = activeStrategy,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        // 3.5. Dedicated Debt Snowball Payoff Order & Rollover Cascade Visualization Tool
                        item(key = "debt_snowball_payoff_order_visualization") {
                            com.example.ui.components.DebtSnowballPayoffOrderVisualizationCard(
                                report = report,
                                activeStrategy = activeStrategy,
                                onSelectStrategy = { nextStrategy ->
                                    activeStrategy = nextStrategy
                                    sortCriterion = if (nextStrategy == DebtPayoffStrategy.AVALANCHE) {
                                        DebtSortCriterion.INTEREST_RATE_DESC
                                    } else {
                                        DebtSortCriterion.BALANCE_ASC
                                    }
                                },
                                priorityConfig = debtPriorityConfig,
                                onOpenPriorityConfig = onOpenDebtPriorityConfig,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        // 3.52. Visual Debt Payoff Simulator (Extra Monthly Payments & Accelerated Timelines)
                        item(key = "debt_strategy_visual_payoff_simulator") {
                            com.example.ui.components.VisualDebtPayoffSimulatorCard(
                                obligations = portfolioObligations,
                                installments = portfolioInstallments,
                                extraMonthlyPaymentToman = extraBudgetToman,
                                onExtraMonthlyPaymentChange = { nextExtra ->
                                    extraBudgetToman = nextExtra
                                    extraBudgetInput = nextExtra.toString()
                                },
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        // 3.55. Debt Payoff Goal Tracker (Target Dates & Progress Bars)
                        if (portfolioObligations.any { !it.categoryEnum.isReceivable }) {
                            item(key = "debt_strategy_payoff_goal_tracker") {
                                com.example.ui.components.DebtPayoffGoalTrackerCard(
                                    goals = debtPayoffGoals,
                                    obligations = portfolioObligations,
                                    installments = portfolioInstallments,
                                    counterparties = portfolioCounterparties,
                                    subRecords = portfolioSubRecords,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    onSaveDebtPayoffGoal = onSaveDebtPayoffGoal,
                                    onDeleteDebtPayoffGoal = onDeleteDebtPayoffGoal,
                                    onLogQuickPayment = { obId, amount, dateJalali, note ->
                                        hasCustomEdits = false
                                        onLogPartialPaymentForDebt(obId, amount, dateJalali, note)
                                    }
                                )
                            }
                        }

                        // 3.6. Live Debt Payoff Progress Tracker & Manual Partial Payment Logger
                        if (portfolioObligations.any { !it.categoryEnum.isReceivable }) {
                            item(key = "debt_strategy_payoff_progress_tracker") {
                                com.example.ui.components.DebtPayoffProgressTrackerSection(
                                    obligations = portfolioObligations,
                                    installments = portfolioInstallments,
                                    counterparties = portfolioCounterparties,
                                    subRecords = portfolioSubRecords,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    onLogPartialPayment = { obId, amount, dateJalali, note ->
                                        hasCustomEdits = false
                                        onLogPartialPaymentForDebt(obId, amount, dateJalali, note)
                                    },
                                    priorityConfig = debtPriorityConfig
                                )
                            }
                        }
                    }

                    // 3.9. Standalone EMI (Equated Monthly Installment) Calculator Component
                    item(
                        key = "debt_strategy_standalone_emi_calculator",
                        contentType = "standalone_emi_calculator"
                    ) {
                        com.example.ui.components.LoanEmiCalculatorCard(
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }

                    // 4. Multi-Debt List Header + Sort by Interest Rate / Balance Chips
                    item(
                        key = "debt_strategy_single_debt_extra_payment_tool",
                        contentType = "single_debt_extra_payment_tool"
                    ) {
                        com.example.ui.components.SingleDebtExtraPaymentToolCard(
                            preloadedDebts = debts,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }

                    item(key = "debt_strategy_sort_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "فهرست بدهی‌ها (${PersianCurrencyEngine.toPersianDigits(debts.size.toString())})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                if (debts.isNotEmpty()) {
                                    TextButton(
                                        onClick = { debts = emptyList() },
                                        modifier = Modifier.testTag("debt_strategy_clear_all_btn")
                                    ) {
                                        Text(
                                            text = "پاک کردن همه",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.danger
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DebtSortCriterion.entries.forEach { criterion ->
                                    val selected = sortCriterion == criterion
                                    FilterChip(
                                        selected = selected,
                                        onClick = { sortCriterion = criterion },
                                        label = {
                                            Text(
                                                text = criterion.labelFa,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = activeAccent.copy(alpha = 0.20f),
                                            selectedLabelColor = activeAccent
                                        ),
                                        modifier = Modifier.testTag("debt_sort_${criterion.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // 5. Debt Cards or Empty State
                    if (sortedDebts.isEmpty()) {
                        item(key = "debt_strategy_empty_state") {
                            EmptyDebtStrategyCard(
                                hasPortfolioDebts = portfolioDebts.isNotEmpty(),
                                onAddDebt = {
                                    editingDebt = null
                                    showEditorDialog = true
                                },
                                onImportPortfolio = { debts = portfolioDebts },
                                onLoadSample = { debts = DebtStrategyCalculatorEngine.createSampleScenarioDebts() }
                            )
                        }
                    } else {
                        items(
                            items = sortedDebts,
                            key = { "calc_debt_${it.id}" },
                            contentType = { "calculator_debt_card" }
                        ) { debt ->
                            val milestone = milestoneByDebtId[debt.id]
                            CalculatorDebtItemCard(
                                debt = debt,
                                milestone = milestone,
                                accentColor = activeAccent,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onEdit = {
                                    editingDebt = debt
                                    showEditorDialog = true
                                },
                                onDelete = {
                                    debts = debts.filterNot { it.id == debt.id }
                                },
                                modifier = standardAnimateItem(animController)
                            )
                        }
                    }

                    // 6. Prioritized Payoff Timeline Sequence Card
                    if (activeProjection.milestones.isNotEmpty()) {
                        item(key = "debt_strategy_payoff_timeline") {
                            PayoffSequenceTimelineCard(
                                projection = activeProjection,
                                accentColor = activeAccent,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        DebtStrategyItemEditorDialog(
            initialDebt = editingDebt,
            onDismiss = {
                showEditorDialog = false
                editingDebt = null
            },
            onSave = { id, name, balance, apr, minPay ->
                val updated = CalculatorDebtItem(
                    id = id,
                    name = name,
                    balanceToman = balance,
                    annualInterestRatePercent = apr,
                    minimumPaymentToman = minPay,
                    isFromPortfolio = editingDebt?.isFromPortfolio ?: false
                )
                debts = if (debts.any { it.id == id }) {
                    debts.map { if (it.id == id) updated else it }
                } else {
                    debts + updated
                }
                showEditorDialog = false
                editingDebt = null
            }
        )
    }
}

@Composable
private fun StrategySelectorAndBudgetCard(
    activeStrategy: DebtPayoffStrategy,
    extraBudgetToman: Long,
    extraBudgetInput: String,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSelectStrategy: (DebtPayoffStrategy) -> Unit,
    onChangeExtraBudget: (Long) -> Unit,
    onChangeExtraBudgetInput: (String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val activeAccent = if (activeStrategy == DebtPayoffStrategy.AVALANCHE) ext.positive else ext.info

    TarazinoGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Symmetrical 2-Option Strategy Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StrategyToggleTile(
                    title = "روش بهمن",
                    subtitle = "بیشترین نرخ سود اول",
                    icon = Icons.Default.Bolt,
                    selected = activeStrategy == DebtPayoffStrategy.AVALANCHE,
                    accentColor = ext.positive,
                    onClick = { onSelectStrategy(DebtPayoffStrategy.AVALANCHE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("debt_strategy_tab_avalanche")
                )
                StrategyToggleTile(
                    title = "گلوله برفی",
                    subtitle = "کمترین مانده اول",
                    icon = Icons.Default.AcUnit,
                    selected = activeStrategy == DebtPayoffStrategy.SNOWBALL,
                    accentColor = ext.info,
                    onClick = { onSelectStrategy(DebtPayoffStrategy.SNOWBALL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("debt_strategy_tab_snowball")
                )
            }

            Text(
                text = activeStrategy.subtitleFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            // Extra Monthly Payment Slider + Direct Input + Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "بودجه مازاد ماهانه برای تسویه سریع‌تر:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(extraBudgetToman, currencyUnit),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = activeAccent
                )
            }

            Slider(
                value = extraBudgetToman.coerceIn(0L, 25_000_000L).toFloat(),
                onValueChange = { raw ->
                    val snapped = ((raw / 500_000f).roundToLong() * 500_000L).coerceAtLeast(0L)
                    onChangeExtraBudget(snapped)
                },
                valueRange = 0f..25_000_000f,
                colors = SliderDefaults.colors(
                    thumbColor = activeAccent,
                    activeTrackColor = activeAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_strategy_extra_budget_slider")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0L, 2_000_000L, 5_000_000L, 10_000_000L, 15_000_000L).forEach { preset ->
                    FilterChip(
                        selected = extraBudgetToman == preset,
                        onClick = { onChangeExtraBudget(preset) },
                        label = {
                            Text(
                                text = if (preset == 0L) "بدون مازاد" else formatCompactPersianToman(preset, false),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeAccent.copy(alpha = 0.18f),
                            selectedLabelColor = activeAccent
                        )
                    )
                }
            }

            OutlinedTextField(
                value = extraBudgetInput,
                onValueChange = onChangeExtraBudgetInput,
                label = { Text("مبلغ دقیق بودجه مازاد ماهانه (تومان)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debt_strategy_extra_budget_input")
            )
        }
    }
}

@Composable
private fun StrategyToggleTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (selected) 0.24f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DebtStrategyHeroSummaryCard(
    report: DebtStrategyComparisonReport,
    activeProjection: SingleStrategyProjection,
    activeAccent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = activeAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_strategy_hero_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Projected Debt-Free Date Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(activeAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "تاریخ آزادی از بدهی",
                            tint = activeAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "تاریخ پیش‌بینی‌شده آزادی از بدهی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = activeProjection.debtFreeMonthLabelFa,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = activeAccent,
                            modifier = Modifier.testTag("debt_strategy_debt_free_date")
                        )
                    }
                }

                TarazinoStatusPill(
                    text = "${PersianCurrencyEngine.toPersianDigits(activeProjection.monthsToDebtFree.toString())} ماه",
                    accentColor = activeAccent
                )
            }

            // Projected Total Interest Savings Spotlight Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.positive.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.34f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = "صرفه‌جویی سود",
                            tint = ext.positive,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "مجموع صرفه‌جویی سود نسبت به حداقل قسط",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(activeProjection.monthsSavedVsMinimumOnly.toString())} ماه زودتر از پرداخت حداقلی (${report.minimumOnlyDebtFreeMonthLabelFa})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(
                            activeProjection.interestSavedVsMinimumOnlyToman,
                            currencyUnit
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = ext.positive,
                        modifier = Modifier.testTag("debt_strategy_interest_saved_value")
                    )
                }
            }

            // 2x2 Key Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatBox(
                    label = "کل بدهی فعلی",
                    value = formatCompactPersianToman(report.totalStartingBalanceToman, privacyMasked),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                HeroStatBox(
                    label = "میانگین وزنی سود",
                    value = "${PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.1f", report.weightedAverageAprPercent))}٪",
                    valueColor = ext.warning,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatBox(
                    label = "کل سود پرداختی (${activeProjection.strategy.shortLabelFa.substringBefore(" ")})",
                    value = formatCompactPersianToman(activeProjection.totalInterestPaidToman, privacyMasked),
                    valueColor = activeAccent,
                    modifier = Modifier.weight(1f)
                )
                HeroStatBox(
                    label = "برتری بهمن بر گلوله برفی",
                    value = if (report.avalancheInterestAdvantageOverSnowballToman > 0L) {
                        "+${formatCompactPersianToman(report.avalancheInterestAdvantageOverSnowballToman, privacyMasked)}"
                    } else {
                        "مساوی"
                    },
                    valueColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
            }

            // Strategy Recommendation Advice
            Text(
                text = report.recommendationSummaryFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeroStatBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalculatorDebtItemCard(
    debt: CalculatorDebtItem,
    milestone: DebtStrategyPayoffMilestone?,
    accentColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    TarazinoGlassCard(
        cornerRadius = 20.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_calc_item_${debt.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = PersianCurrencyEngine.toPersianDigits((milestone?.rank ?: 0).toString()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = accentColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = debt.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    milestone?.let { m ->
                        Text(
                            text = "تسویه در ماه ${PersianCurrencyEngine.toPersianDigits(m.payoffMonthIndex.toString())} (${m.payoffMonthLabelFa})",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                TarazinoStatusPill(
                    text = "${PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.1f", debt.annualInterestRatePercent).removeSuffix(".0"))}٪ سود",
                    accentColor = if (debt.annualInterestRatePercent >= 20.0) ext.danger else ext.warning
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "مانده فعلی",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(debt.balanceToman, currencyUnit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "حداقل قسط ماهانه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(debt.minimumPaymentToman, currencyUnit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                milestone?.let { m ->
                    Text(
                        text = "سود این بدهی: ${formatCompactPersianToman(m.totalInterestPaidToman, privacyMasked)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } ?: Spacer(modifier = Modifier.width(1.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("debt_calc_edit_${debt.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش بدهی",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("debt_calc_delete_${debt.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف بدهی",
                            tint = ext.danger.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PayoffSequenceTimelineCard(
    projection: SingleStrategyProjection,
    accentColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_strategy_payoff_timeline_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TarazinoSectionHeader(
                title = "ترتیب زمانی تسویه (${projection.strategy.shortLabelFa})",
                subtitle = "انتقال خودکار اقساط آزادشده به بدهی بعدی تا آزادی کامل",
                icon = Icons.Default.AutoAwesome,
                accentColor = accentColor
            )

            projection.milestones.forEachIndexed { idx, milestone ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = PersianCurrencyEngine.toPersianDigits(milestone.rank.toString()),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = accentColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = milestone.debt.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "آزادسازی قسط ماهانه: ${
                                if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(
                                    milestone.rolloverFreedPaymentToman,
                                    currencyUnit
                                )
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = milestone.payoffMonthLabelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                        Text(
                            text = "ماه ${PersianCurrencyEngine.toPersianDigits(milestone.payoffMonthIndex.toString())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (idx < projection.milestones.lastIndex) {
                    HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.28f))
                }
            }
        }
    }
}

@Composable
private fun EmptyDebtStrategyCard(
    hasPortfolioDebts: Boolean,
    onAddDebt: () -> Unit,
    onImportPortfolio: () -> Unit,
    onLoadSample: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    TarazinoGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = ext.positive,
                modifier = Modifier.size(42.dp)
            )
            Text(
                text = "هنوز بدهی‌ای در محاسبه‌گر وارد نشده است",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "چند بدهی با نرخ سود و مانده متفاوت وارد کنید تا صرفه‌جویی سود و تاریخ دقیق آزادی از بدهی در روش‌های بهمن و گلوله برفی مقایسه شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddDebt,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ext.positive, contentColor = ext.onPositive),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("افزودن اولین بدهی", fontWeight = FontWeight.Bold)
            }
            if (hasPortfolioDebts) {
                OutlinedButton(
                    onClick = onImportPortfolio,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text("ورود خودکار از بدهی‌های ثبت‌شده من", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = onLoadSample,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text("بارگذاری سناریوی نمونه ۴ بدهی", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
