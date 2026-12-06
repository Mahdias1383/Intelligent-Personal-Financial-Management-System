package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.CalculatorDebtItem
import com.example.domain.DebtStrategyCalculatorEngine
import com.example.domain.ExtraPaymentTierComparison
import com.example.domain.SingleDebtExtraPaymentEngine
import com.example.domain.SingleDebtExtraPaymentInput
import com.example.domain.SingleDebtExtraPaymentReport
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToLong

/**
 * Interactive Single-Debt Extra Monthly Payment Time & Interest Savings Calculator.
 *
 * Lets users pick any specific debt directly from their live Room portfolio or enter a custom
 * debt (balance, annual interest rate %, minimum monthly payment), specify an extra fixed monthly
 * payment above the minimum, and instantly inspect exact time saved, interest saved, dual-curve
 * balance trajectory, extra-payment sensitivity ladder, and month-by-month amortization breakdown.
 */
@Composable
fun SingleDebtExtraPaymentToolCard(
    obligations: List<ObligationEntity> = emptyList(),
    installments: List<InstallmentEntity> = emptyList(),
    counterparties: List<CounterpartyEntity> = emptyList(),
    preloadedDebts: List<CalculatorDebtItem>? = null,
    currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    privacyMasked: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }

    val portfolioDebts = remember(preloadedDebts, obligations, installments, counterparties) {
        preloadedDebts ?: DebtStrategyCalculatorEngine.importFromPortfolio(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties
        )
    }

    val initialDebt = remember(portfolioDebts) {
        portfolioDebts.firstOrNull() ?: CalculatorDebtItem(
            id = "custom_default",
            name = "وام بانکی نمونه",
            balanceToman = 100_000_000L,
            annualInterestRatePercent = 23.0,
            minimumPaymentToman = 4_000_000L,
            isFromPortfolio = false
        )
    }

    var selectedDebtId by remember { mutableStateOf(if (portfolioDebts.isNotEmpty()) initialDebt.id else "custom") }
    var debtName by remember { mutableStateOf(initialDebt.name) }
    var balanceText by remember { mutableStateOf(initialDebt.balanceToman.toString()) }
    var aprText by remember { mutableStateOf(formatAprString(initialDebt.annualInterestRatePercent)) }
    var minPaymentText by remember { mutableStateOf(initialDebt.minimumPaymentToman.toString()) }
    var extraPaymentText by remember { mutableStateOf("1500000") }
    var showSchedule by remember { mutableStateOf(false) }
    var scheduleShowBaseline by remember { mutableStateOf(false) }

    // Sync first portfolio debt automatically if portfolio finishes loading and user hasn't customized
    LaunchedEffect(portfolioDebts) {
        if (selectedDebtId == "custom" && portfolioDebts.isNotEmpty() && debtName == "وام بانکی نمونه") {
            val first = portfolioDebts.first()
            selectedDebtId = first.id
            debtName = first.name
            balanceText = first.balanceToman.toString()
            aprText = formatAprString(first.annualInterestRatePercent)
            minPaymentText = first.minimumPaymentToman.toString()
        }
    }

    val parsedBalance = parseLongDigits(balanceText)
    val parsedApr = parseDoubleValue(aprText)
    val parsedMin = parseLongDigits(minPaymentText)
    val parsedExtra = parseLongDigits(extraPaymentText)

    val report: SingleDebtExtraPaymentReport = remember(
        debtName,
        parsedBalance,
        parsedApr,
        parsedMin,
        parsedExtra,
        todayJalali
    ) {
        SingleDebtExtraPaymentEngine.calculate(
            SingleDebtExtraPaymentInput(
                debtName = debtName.ifBlank { "بدهی انتخابی" },
                principalBalanceToman = parsedBalance,
                annualInterestRatePercent = parsedApr,
                minimumMonthlyPaymentToman = parsedMin,
                extraMonthlyPaymentToman = parsedExtra,
                startDateJalali = todayJalali
            )
        )
    }

    val sliderMaxExtra = remember(parsedBalance, parsedMin) {
        maxOf(
            parsedMin * 2L,
            (parsedBalance / 6L).coerceAtLeast(2_000_000L),
            5_000_000L
        ).coerceAtMost(maxOf(parsedBalance, 5_000_000L))
    }

    val heroGradient = Brush.linearGradient(
        colors = listOf(
            ext.positive.copy(alpha = 0.16f),
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("single_debt_extra_payment_tool_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.28f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = "محاسبه‌گر پرداخت مازاد ماهانه بدهی",
                        tint = ext.positive,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "محاسبه‌گر صرفه‌جویی پرداخت مازاد بدهی",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "تأثیر پرداخت مبلغ ثابت ماهانه مازاد بر حداقل قسط روی زمان و سود یک بدهی خاص",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Specific Debt Picker Chips (Live Portfolio Debts + Custom Entry)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "انتخاب بدهی هدف:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    portfolioDebts.forEach { debtItem ->
                        val isSelected = selectedDebtId == debtItem.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedDebtId = debtItem.id
                                debtName = debtItem.name
                                balanceText = debtItem.balanceToman.toString()
                                aprText = formatAprString(debtItem.annualInterestRatePercent)
                                minPaymentText = debtItem.minimumPaymentToman.toString()
                            },
                            label = {
                                Text(
                                    text = debtItem.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                                selectedLabelColor = ext.positive,
                                selectedLeadingIconColor = ext.positive
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("extra_pay_debt_chip_${debtItem.id}")
                        )
                    }

                    FilterChip(
                        selected = selectedDebtId == "custom",
                        onClick = {
                            selectedDebtId = "custom"
                            if (debtName.isBlank()) debtName = "بدهی دلخواه"
                        },
                        label = {
                            Text(
                                text = "ورود دستی دلخواه",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectedDebtId == "custom") FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AddCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("extra_pay_debt_chip_custom")
                    )
                }
            }

            // 3. Debt Parameters Input Grid (Balance, APR %, Minimum Payment)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { raw ->
                        balanceText = filterDigits(raw)
                        selectedDebtId = "custom"
                    },
                    label = { Text("مانده بدهی (${currencyUnit.labelFa})", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag("extra_pay_balance_input")
                )
                OutlinedTextField(
                    value = aprText,
                    onValueChange = { raw ->
                        aprText = filterDecimal(raw)
                        selectedDebtId = "custom"
                    },
                    label = { Text("سود سالانه ٪", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("extra_pay_apr_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minPaymentText,
                    onValueChange = { raw ->
                        minPaymentText = filterDigits(raw)
                        selectedDebtId = "custom"
                    },
                    label = { Text("حداقل قسط ماهانه", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("extra_pay_min_payment_input")
                )
                OutlinedTextField(
                    value = extraPaymentText,
                    onValueChange = { raw ->
                        extraPaymentText = filterDigits(raw)
                    },
                    label = { Text("پرداخت مازاد ثابت ماهانه", maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("extra_pay_extra_amount_input")
                )
            }

            // Quick Extra Payment Presets + Live Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPresets = listOf(
                        500_000L to "+۵۰۰ هزار",
                        1_000_000L to "+۱ میلیون",
                        2_000_000L to "+۲ میلیون",
                        5_000_000L to "+۵ میلیون"
                    )
                    quickPresets.forEach { (presetVal, labelFa) ->
                        val isPresetActive = parsedExtra == presetVal
                        FilterChip(
                            selected = isPresetActive,
                            onClick = { extraPaymentText = presetVal.toString() },
                            label = {
                                Text(
                                    text = labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isPresetActive) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("extra_pay_preset_$presetVal")
                        )
                    }
                }

                Slider(
                    value = parsedExtra.toFloat().coerceIn(0f, sliderMaxExtra.toFloat().coerceAtLeast(1f)),
                    onValueChange = { sliderVal ->
                        // Snap cleanly to 100,000 Toman steps for crisp UX
                        val snapped = ((sliderVal / 100_000f).roundToLong() * 100_000L).coerceAtLeast(0L)
                        extraPaymentText = snapped.toString()
                    },
                    valueRange = 0f..sliderMaxExtra.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = ext.positive,
                        activeTrackColor = ext.positive
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extra_pay_amount_slider")
                )
            }

            // Negative Amortization Warning Banner (if minimum payment <= monthly interest)
            if (report.baseline.isNegativeAmortization && parsedBalance > 0L) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (report.breaksNegativeAmortizationTrap) {
                        ext.positive.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (report.breaksNegativeAmortizationTrap) ext.positive.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (report.breaksNegativeAmortizationTrap) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = if (report.breaksNegativeAmortizationTrap) ext.positive else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.summaryHeadlineFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "سود ماه اول این بدهی ${PersianCurrencyEngine.formatAmount(report.baseline.firstMonthInterestToman, currencyUnit, privacyMasked)} است؛ حداقل پرداخت برای کاهش اصل بدهی باید بیش از این عدد باشد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Hero Twin Savings Spotlight (Time Saved & Interest Saved)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Time Saved Hero Tile
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("extra_pay_time_saved_tile"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "صرفه‌جویی زمان",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (report.monthsSaved > 0) "${report.timeSavedLabelFa} زودتر" else "۰ ماه",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "پایان جدید: ${report.accelerated.payoffMonthLabelFa}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Interest Saved Hero Tile
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("extra_pay_interest_saved_tile"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(0.75.dp, ext.positive.copy(alpha = 0.30f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Savings,
                                        contentDescription = null,
                                        tint = ext.positive,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "صرفه‌جویی سود",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = PersianCurrencyEngine.formatCompactAmount(
                                        report.interestSavedToman,
                                        currencyUnit,
                                        privacyMasked
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = ext.positive,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (report.interestReductionPercent > 0) {
                                        "حذف ${PersianCurrencyEngine.toPersianDigits(report.interestReductionPercent.toString())}٪ از کل سود"
                                    } else {
                                        "نرخ سود ۰٪ یا بدون تغییر"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.positive,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = report.summaryDetailFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 5. Side-by-Side Comparison Matrix (Minimum Only vs. Minimum + Extra)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "شاخص مقایسه",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "حداقل قسط",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.warning,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "با پرداخت مازاد",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.positive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    ComparisonMatrixRow(
                        label = "پرداخت ماهانه",
                        baselineValue = PersianCurrencyEngine.formatCompactAmount(report.baseline.monthlyPaymentToman, currencyUnit, privacyMasked),
                        acceleratedValue = PersianCurrencyEngine.formatCompactAmount(report.accelerated.monthlyPaymentToman, currencyUnit, privacyMasked),
                        highlightAccent = ext.positive
                    )
                    ComparisonMatrixRow(
                        label = "مدت تسویه",
                        baselineValue = if (report.baseline.isNegativeAmortization) "تسویه نمی‌شود" else SingleDebtExtraPaymentEngine.formatDurationFa(report.baseline.monthsToPayoff),
                        acceleratedValue = if (report.accelerated.isNegativeAmortization) "تسویه نمی‌شود" else SingleDebtExtraPaymentEngine.formatDurationFa(report.accelerated.monthsToPayoff),
                        highlightAccent = ext.positive
                    )
                    ComparisonMatrixRow(
                        label = "کل سود پرداختی",
                        baselineValue = PersianCurrencyEngine.formatCompactAmount(report.baseline.totalInterestPaidToman, currencyUnit, privacyMasked),
                        acceleratedValue = PersianCurrencyEngine.formatCompactAmount(report.accelerated.totalInterestPaidToman, currencyUnit, privacyMasked),
                        highlightAccent = ext.positive
                    )
                    ComparisonMatrixRow(
                        label = "مجموع پرداخت کل",
                        baselineValue = PersianCurrencyEngine.formatCompactAmount(report.baseline.totalAmountPaidToman, currencyUnit, privacyMasked),
                        acceleratedValue = PersianCurrencyEngine.formatCompactAmount(report.accelerated.totalAmountPaidToman, currencyUnit, privacyMasked),
                        highlightAccent = ext.positive
                    )
                }
            }

            // 6. Dual-Curve Balance Payoff Canvas Chart
            SingleDebtExtraPaymentChartCanvas(
                report = report,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )

            // 7. Extra Monthly Payment Sensitivity Ladder (Click any tier to apply!)
            if (report.extraPaymentSensitivityLadder.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "مقایسه سریع مبالغ مختلف پرداخت مازاد (برای اعمال لمس کنید):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    report.extraPaymentSensitivityLadder.forEach { tier ->
                        ExtraPaymentTierRow(
                            tier = tier,
                            isActive = tier.extraMonthlyPaymentToman == parsedExtra,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            positiveAccent = ext.positive,
                            onSelect = { extraPaymentText = tier.extraMonthlyPaymentToman.toString() }
                        )
                    }
                }
            }

            // 8. Expandable Month-by-Month Amortization Schedule
            if (report.accelerated.schedule.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showSchedule = !showSchedule },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("extra_pay_toggle_schedule_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.TableRows,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showSchedule) "بستن جدول استهلاک ماهانه" else "مشاهده جدول استهلاک ماهانه (${PersianCurrencyEngine.toPersianDigits(report.accelerated.schedule.size.toString())} قسط)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (showSchedule) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showSchedule,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !scheduleShowBaseline,
                                onClick = { scheduleShowBaseline = false },
                                label = { Text("جدول با پرداخت مازاد", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            FilterChip(
                                selected = scheduleShowBaseline,
                                onClick = { scheduleShowBaseline = true },
                                label = { Text("جدول حداقل قسط", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }

                        val activeRows = if (scheduleShowBaseline) report.baseline.schedule else report.accelerated.schedule
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("ماه", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                                    Text("سود", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.95f))
                                    Text("اصل بدهی", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.05f))
                                    Text("مانده", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                activeRows.take(24).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${PersianCurrencyEngine.toPersianDigits(row.monthIndex.toString())} • ${row.monthLabelFa}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                        Text(
                                            text = PersianCurrencyEngine.formatCompactAmount(row.interestPaidToman, currencyUnit, privacyMasked),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            modifier = Modifier.weight(0.95f)
                                        )
                                        Text(
                                            text = PersianCurrencyEngine.formatCompactAmount(row.principalPaidToman, currencyUnit, privacyMasked),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.positive,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1.05f)
                                        )
                                        Text(
                                            text = PersianCurrencyEngine.formatCompactAmount(row.endingBalanceToman, currencyUnit, privacyMasked),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1.1f)
                                        )
                                    }
                                }
                                if (activeRows.size > 24) {
                                    Text(
                                        text = "نمایش ۲۴ قسط اول از ${PersianCurrencyEngine.toPersianDigits(activeRows.size.toString())} قسط (تسویه نهایی: ${activeRows.last().monthLabelFa})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun ComparisonMatrixRow(
    label: String,
    baselineValue: String,
    acceleratedValue: String,
    highlightAccent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = baselineValue,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = acceleratedValue,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = highlightAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ExtraPaymentTierRow(
    tier: ExtraPaymentTierComparison,
    isActive: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    positiveAccent: Color,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .minimumInteractiveComponentSize()
            .testTag("extra_pay_tier_row_${tier.extraMonthlyPaymentToman}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) positiveAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActive) 1.25.dp else 0.75.dp,
            color = if (isActive) positiveAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "+${PersianCurrencyEngine.formatCompactAmount(tier.extraMonthlyPaymentToman, currencyUnit, privacyMasked)} / ماه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isActive) positiveAccent else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "تسویه: ${tier.payoffMonthLabelFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (tier.monthsSaved > 0) {
                        "${SingleDebtExtraPaymentEngine.formatDurationFa(tier.monthsSaved)} زودتر"
                    } else if (tier.breaksDebtTrap) {
                        "خروج از تله سود ✓"
                    } else {
                        "بدون تغییر زمان"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "صرفه‌جویی سود: ${PersianCurrencyEngine.formatCompactAmount(tier.interestSavedToman, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = positiveAccent
                )
            }
        }
    }
}

private fun filterDigits(raw: String): String {
    val ascii = PersianCurrencyEngine.toEnglishDigits(raw)
    return ascii.filter { it.isDigit() }.take(12)
}

private fun filterDecimal(raw: String): String {
    val ascii = PersianCurrencyEngine.toEnglishDigits(raw).replace('٫', '.').replace(',', '.')
    val sb = StringBuilder()
    var hasDot = false
    for (ch in ascii) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString().take(6)
}

private fun parseLongDigits(raw: String): Long {
    val digits = filterDigits(raw)
    return digits.toLongOrNull() ?: 0L
}

private fun parseDoubleValue(raw: String): Double {
    val cleaned = filterDecimal(raw)
    return cleaned.toDoubleOrNull() ?: 0.0
}

private fun formatAprString(apr: Double): String {
    val rounded = (apr * 10.0).roundToLong() / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}
