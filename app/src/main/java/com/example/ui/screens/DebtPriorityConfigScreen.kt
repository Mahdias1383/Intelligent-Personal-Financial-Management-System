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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.DebtPriorityConfig
import com.example.domain.DebtPriorityPrimaryRule
import com.example.domain.DebtPriorityRulesEngine
import com.example.domain.DebtPriorityTieBreakerRule
import com.example.domain.DebtStrategyCalculatorEngine
import com.example.ui.components.FormattedMoneyText
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Full-screen **Debt Priority Configuration Screen**.
 *
 * Allows users to configure automated prioritization rules (Smallest Balance, Highest Interest Rate,
 * Highest Monthly Payment, Weighted Hybrid Score, Largest Balance), conditional override thresholds
 * (Quick-Win small-debt booster & High-APR alert override), tie-breakers, and automatic Snowball
 * rollover — with a live side-by-side preview showing how the configured rules dynamically reshape
 * the Debt Snowball payoff order, payoff timeline, and total interest paid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtPriorityConfigScreen(
    currentConfig: DebtPriorityConfig,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    extraMonthlyBudgetToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSaveAndApplyConfig: (DebtPriorityConfig) -> Unit,
    onResetToDefault: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val tealAccent = ext.positive
    val goldAccent = MaterialTheme.colorScheme.secondary

    var draftConfig by remember(currentConfig) { mutableStateOf(currentConfig) }

    val previewDebts = remember(obligations, installments, counterparties) {
        val live = DebtStrategyCalculatorEngine.importFromPortfolio(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties
        )
        if (live.isNotEmpty()) live else DebtStrategyCalculatorEngine.createSampleScenarioDebts()
    }
    val isUsingSamplePreview = remember(obligations, installments, counterparties) {
        DebtStrategyCalculatorEngine.importFromPortfolio(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties
        ).isEmpty()
    }

    val liveReport = remember(previewDebts, extraMonthlyBudgetToman, draftConfig) {
        DebtStrategyCalculatorEngine.compareStrategies(
            debts = previewDebts,
            extraMonthlyPaymentToman = extraMonthlyBudgetToman,
            priorityConfig = draftConfig
        )
    }

    val orderedPreviewDebts = remember(previewDebts, draftConfig) {
        DebtPriorityRulesEngine.orderCalculatorDebts(previewDebts, draftConfig)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "پیکربندی قوانین اولویت‌بندی بدهی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "تنظیم منطق خودکار ترتیب تسویه در نمودار گلوله برفی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("debt_priority_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draftConfig = DebtPriorityConfig()
                            onResetToDefault()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.38f)
                            .height(48.dp)
                            .testTag("debt_priority_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("پیش‌فرض", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onSaveAndApplyConfig(draftConfig) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tealAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(0.62f)
                            .height(48.dp)
                            .testTag("debt_priority_save_apply_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ذخیره و اعمال در گلوله برفی",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("debt_priority_config_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Snowball Simulation Impact Card
            item(key = "priority_live_impact_banner") {
                val customProj = liveReport.snowball
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, tealAccent.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    tealAccent.copy(alpha = 0.14f),
                                    goldAccent.copy(alpha = 0.10f)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .testTag("debt_priority_live_impact_card")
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AcUnit,
                                    contentDescription = null,
                                    tint = tealAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "تأثیر لحظه‌ای روی نمودار گلوله برفی",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            TarazinoStatusPill(
                                text = "${PersianCurrencyEngine.toPersianDigits(customProj.monthsToDebtFree.toString())} ماه تا آزادی",
                                accentColor = tealAccent
                            )
                        }

                        TarazinoStatusPill(
                            text = DebtPriorityRulesEngine.activeRuleSummaryBadgeFa(draftConfig),
                            accentColor = goldAccent
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "تاریخ آزادی از بدهی",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = customProj.debtFreeMonthLabelFa,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = tealAccent
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "صرفه‌جویی سود کل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FormattedMoneyText(
                                        amountToman = customProj.interestSavedVsMinimumOnlyToman,
                                        unit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        style = MaterialTheme.typography.labelLarge,
                                        numberColor = goldAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Primary Automated Priority Rule Selector
            item(key = "priority_primary_rule_card") {
                TarazinoGlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TarazinoSectionHeader(
                            title = "قانون اصلی اولویت‌بندی خودکار",
                            subtitle = "معیار اصلی برای تعیین ترتیب هدف‌گذاری بدهی‌ها در گلوله برفی",
                            icon = Icons.AutoMirrored.Filled.Sort,
                            accentColor = tealAccent
                        )

                        DebtPriorityPrimaryRule.entries.forEach { rule ->
                            val isSelected = draftConfig.primaryRule == rule
                            val accent = Color(rule.accentColorHex)
                            val ruleIcon = when (rule) {
                                DebtPriorityPrimaryRule.SMALLEST_BALANCE_FIRST -> Icons.Default.AcUnit
                                DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST -> Icons.Default.LocalFireDepartment
                                DebtPriorityPrimaryRule.HIGHEST_MONTHLY_PAYMENT_FIRST -> Icons.Default.Payments
                                DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE -> Icons.Default.AutoAwesome
                                DebtPriorityPrimaryRule.LARGEST_BALANCE_FIRST -> Icons.Default.Bolt
                            }
                            Surface(
                                shape = RoundedCornerShape(15.dp),
                                color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 0.75.dp,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .clickable { draftConfig = draftConfig.copy(primaryRule = rule) }
                                    .testTag("debt_priority_rule_${rule.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.20f))
                                    ) {
                                        Icon(
                                            imageVector = ruleIcon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.labelFa,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = rule.descriptionFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { draftConfig = draftConfig.copy(primaryRule = rule) },
                                        colors = RadioButtonDefaults.colors(selectedColor = accent)
                                    )
                                }
                            }
                        }

                        // Hybrid Weight Slider when HYBRID_BALANCED_SCORE is chosen
                        if (draftConfig.primaryRule == DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE.accentColorHex).copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "وزن نرخ سود: ${PersianCurrencyEngine.toPersianDigits(draftConfig.hybridInterestWeightPercent.toString())}٪",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "وزن مانده کوچک: ${PersianCurrencyEngine.toPersianDigits(draftConfig.hybridBalanceWeightPercent.toString())}٪",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Slider(
                                        value = draftConfig.hybridInterestWeightPercent.toFloat(),
                                        onValueChange = { value ->
                                            draftConfig = draftConfig.copy(
                                                hybridInterestWeightPercent = (value / 5f).roundToInt() * 5
                                            )
                                        },
                                        valueRange = 10f..90f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = goldAccent,
                                            activeTrackColor = goldAccent
                                        ),
                                        modifier = Modifier.testTag("debt_priority_hybrid_weight_slider")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Automated Conditional Override Rules & Rollover Settings
            item(key = "priority_automated_overrides_card") {
                TarazinoGlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarazinoSectionHeader(
                            title = "قوانین شرطی و شتاب‌دهنده‌های خودکار",
                            subtitle = "استثناهای هوشمند برای اولویت‌دهی سریع‌تر بدهی‌های خاص",
                            icon = Icons.Default.Tune,
                            accentColor = goldAccent
                        )

                        // Override 1: Quick-Win Small Balance Booster
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "قانون پیروزی سریع (بدهی‌های زیر سقف)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "بدهی‌هایی با مانده کمتر از سقف تعیین‌شده، بدون توجه به قانون اصلی در اولویت اول قرار می‌گیرند.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = draftConfig.boostSmallQuickWinDebts,
                                        onCheckedChange = { enabled ->
                                            draftConfig = draftConfig.copy(boostSmallQuickWinDebts = enabled)
                                        },
                                        modifier = Modifier.testTag("debt_priority_quick_win_switch")
                                    )
                                }

                                if (draftConfig.boostSmallQuickWinDebts) {
                                    Text(
                                        text = "سقف پیروزی سریع: ${
                                            PersianCurrencyEngine.formatAmount(
                                                draftConfig.quickWinThresholdToman,
                                                currencyUnit,
                                                includeUnit = true,
                                                privacyMasked = privacyMasked
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = tealAccent
                                    )
                                    Slider(
                                        value = (draftConfig.quickWinThresholdToman / 1_000_000f).coerceIn(1f, 25f),
                                        onValueChange = { millions ->
                                            draftConfig = draftConfig.copy(
                                                quickWinThresholdToman = millions.roundToLong().coerceIn(1L, 25L) * 1_000_000L
                                            )
                                        },
                                        valueRange = 1f..25f,
                                        modifier = Modifier.testTag("debt_priority_quick_win_slider")
                                    )
                                }
                            }
                        }

                        // Override 2: High-APR Emergency Override
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "قانون هشدار سود بالا (انتقال به صدر)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "بدهی‌هایی با نرخ سود سالانه بیشتر از آستانه، خودکار به ابتدای صف تسویه منتقل می‌شوند.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = draftConfig.prioritizeHighAprAlertDebts,
                                        onCheckedChange = { enabled ->
                                            draftConfig = draftConfig.copy(prioritizeHighAprAlertDebts = enabled)
                                        },
                                        modifier = Modifier.testTag("debt_priority_high_apr_switch")
                                    )
                                }

                                if (draftConfig.prioritizeHighAprAlertDebts) {
                                    Text(
                                        text = "آستانه نرخ سود بالا: ${
                                            PersianCurrencyEngine.toPersianDigits(draftConfig.highAprThresholdPercent.roundToInt().toString())
                                        }٪ سالانه",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ext.warning
                                    )
                                    Slider(
                                        value = draftConfig.highAprThresholdPercent.toFloat().coerceIn(10f, 36f),
                                        onValueChange = { pct ->
                                            draftConfig = draftConfig.copy(
                                                highAprThresholdPercent = pct.roundToInt().toDouble()
                                            )
                                        },
                                        valueRange = 10f..36f,
                                        modifier = Modifier.testTag("debt_priority_high_apr_slider")
                                    )
                                }
                            }
                        }

                        // Override 3: Auto Rollover Freed Minimum Payments
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = "سرریز خودکار اقساط تسویه‌شده (اثر گلوله برفی)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "پس از تسویه هر بدهی، مبلغ قسط آزادشده به‌صورت خودکار به قسط بدهی بعدی اضافه شود.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = draftConfig.autoRolloverFreedPayments,
                                    onCheckedChange = { enabled ->
                                        draftConfig = draftConfig.copy(autoRolloverFreedPayments = enabled)
                                    },
                                    modifier = Modifier.testTag("debt_priority_rollover_switch")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Tie-Breaker Rule Chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "قانون دوم در صورت برابری اولویت (Tie-Breaker):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DebtPriorityTieBreakerRule.entries.forEach { tie ->
                                    val selected = draftConfig.tieBreakerRule == tie
                                    FilterChip(
                                        selected = selected,
                                        onClick = { draftConfig = draftConfig.copy(tieBreakerRule = tie) },
                                        label = {
                                            Text(
                                                text = tie.labelFa,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tealAccent.copy(alpha = 0.20f),
                                            selectedLabelColor = tealAccent
                                        ),
                                        modifier = Modifier.testTag("debt_priority_tie_${tie.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Live Ranked Debt Queue Preview Header
            item(key = "priority_live_queue_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پیش‌نمایش زنده صف تسویه گلوله برفی",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isUsingSamplePreview) {
                        TarazinoStatusPill(
                            text = "سناریوی نمونه",
                            accentColor = goldAccent
                        )
                    }
                }
            }

            // Live Ordered Debt Queue Items
            itemsIndexed(
                items = orderedPreviewDebts,
                key = { _, item -> "priority_preview_${item.id}" }
            ) { idx, debt ->
                val rank = idx + 1
                val reason = DebtPriorityRulesEngine.explainRuleReasonForDebt(
                    debt = debt,
                    rank = rank,
                    config = draftConfig
                )
                val isFirst = rank == 1
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isFirst) 1.5.dp else 0.85.dp,
                        color = if (isFirst) goldAccent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_priority_preview_rank_$rank")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFirst) goldAccent.copy(alpha = 0.22f)
                                    else tealAccent.copy(alpha = 0.16f)
                                )
                        ) {
                            Text(
                                text = "#${PersianCurrencyEngine.toPersianDigits(rank.toString())}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = if (isFirst) goldAccent else tealAccent
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = debt.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFirst) goldAccent else tealAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "نرخ سود: ${PersianCurrencyEngine.toPersianDigits(debt.annualInterestRatePercent.roundToInt().toString())}٪ • قسط پایه: ${
                                    PersianCurrencyEngine.formatAmount(
                                        debt.minimumPaymentToman,
                                        currencyUnit,
                                        includeUnit = true,
                                        privacyMasked = privacyMasked
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "مانده",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FormattedMoneyText(
                                amountToman = debt.balanceToman,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked,
                                style = MaterialTheme.typography.labelLarge,
                                numberColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
