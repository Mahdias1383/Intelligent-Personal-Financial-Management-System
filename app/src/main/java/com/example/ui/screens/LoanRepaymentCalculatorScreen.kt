package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Savings
import androidx.core.content.FileProvider
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.LoanDurationUnit
import com.example.domain.LoanInterestCalculationMode
import com.example.domain.LoanRepaymentCalculatorEngine
import com.example.domain.LoanRepaymentSummary
import com.example.domain.LoanScheduleRow
import com.example.ui.animation.LocalAnimationController
import com.example.ui.animation.standardAnimateItem
import com.example.ui.components.AmortizationCurveChartCard
import com.example.ui.components.AmortizationScheduleControlsBar
import com.example.ui.components.AmortizationViewMode
import com.example.ui.components.DetailedAmortizationMonthRow
import com.example.ui.components.DetailedAmortizationYearRow
import com.example.ui.components.JalaliDatePickerModal
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.rememberSpringFloatAnimatable
import com.example.ui.components.tarazinoAmbientBackdrop
import com.example.ui.theme.LocalTarazinoColors
import java.io.File
import java.util.Locale

/**
 * Dedicated Loan Interest & Monthly Payment Schedule Calculator screen allowing users
 * to input principal amount, annual interest rate, duration (in months or years),
 * calculation formula mode, and start Jalali date, then immediately calculate total
 * interest paid, monthly payment amount, and the full month-by-month payment schedule.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanRepaymentCalculatorScreen(
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onCreateLoanInWizard: (() -> Unit)? = null,
    onOpenDebtStrategyCalculator: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val context = LocalContext.current
    val animController = LocalAnimationController.current

    var principalInput by remember { mutableStateOf("100000000") }
    var interestRateInput by remember { mutableStateOf("18") }
    var durationInput by remember { mutableStateOf("24") }
    var durationUnit by remember { mutableStateOf(LoanDurationUnit.MONTHS) }
    var calculationMode by remember { mutableStateOf(LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY) }
    var extraMonthlyPaymentInput by remember { mutableStateOf("0") }
    var startDateJalali by remember { mutableStateOf(JalaliCalendarEngine.todayJalali()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFullSchedule by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(AmortizationViewMode.MONTHLY) }
    var selectedJalaliYear by remember { mutableStateOf<Int?>(null) }

    val parsedPrincipalToman = remember(principalInput) {
        val digits = PersianCurrencyEngine.toEnglishDigits(principalInput).filter { it.isDigit() }
        digits.toLongOrNull() ?: 0L
    }
    val parsedInterestRate = remember(interestRateInput) {
        val normalized = PersianCurrencyEngine.toEnglishDigits(interestRateInput)
            .replace("٫", ".")
            .replace(",", ".")
            .trim()
        normalized.toDoubleOrNull() ?: -1.0
    }
    val parsedDuration = remember(durationInput) {
        val digits = PersianCurrencyEngine.toEnglishDigits(durationInput).filter { it.isDigit() }
        digits.toIntOrNull() ?: 0
    }
    val parsedExtraMonthlyToman = remember(extraMonthlyPaymentInput) {
        val digits = PersianCurrencyEngine.toEnglishDigits(extraMonthlyPaymentInput).filter { it.isDigit() }
        digits.toLongOrNull() ?: 0L
    }

    val summary: LoanRepaymentSummary = remember(
        parsedPrincipalToman,
        parsedInterestRate,
        parsedDuration,
        durationUnit,
        startDateJalali,
        calculationMode,
        parsedExtraMonthlyToman
    ) {
        LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = parsedPrincipalToman,
            annualInterestRatePercent = parsedInterestRate,
            durationValue = parsedDuration,
            durationUnit = durationUnit,
            startDateJalali = startDateJalali,
            calculationMode = calculationMode,
            extraMonthlyPaymentToman = parsedExtraMonthlyToman
        )
    }

    val activeJalaliYear = remember(selectedJalaliYear, summary.yearlySummary) {
        if (selectedJalaliYear != null && summary.yearlySummary.any { it.jalaliYear == selectedJalaliYear }) {
            selectedJalaliYear
        } else {
            null
        }
    }

    val animatedPrincipalShare = rememberSpringFloatAnimatable(
        targetValue = if (summary.isValid) summary.principalShareRatio else 1f,
        initialValue = 1f,
        springSpec = animController.floatSpringSpec
    )

    val filteredMonthlySchedule: List<LoanScheduleRow> = remember(summary.schedule, activeJalaliYear) {
        if (activeJalaliYear == null) {
            summary.schedule
        } else {
            summary.schedule.filter { it.jalaliYear == activeJalaliYear }
        }
    }

    val displayedSchedule: List<LoanScheduleRow> = remember(filteredMonthlySchedule, showFullSchedule, activeJalaliYear) {
        if (showFullSchedule || activeJalaliYear != null) {
            filteredMonthlySchedule
        } else {
            filteredMonthlySchedule.take(12)
        }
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
            .testTag("loan_repayment_calculator_screen")
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("loan_calculator_back_button")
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
                                text = "محاسبه‌گر سود وام و جدول اقساط",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "محاسبه دقیق کل سود پرداختی، قسط ماهانه و جدول زمان‌بندی شمسی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (onOpenDebtStrategyCalculator != null) {
                            IconButton(
                                onClick = onOpenDebtStrategyCalculator,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("loan_calc_open_debt_strategy_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "محاسبه‌گر بهمن و گلوله برفی",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                principalInput = "100000000"
                                interestRateInput = "18"
                                durationInput = "24"
                                durationUnit = LoanDurationUnit.MONTHS
                                calculationMode = LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
                                extraMonthlyPaymentInput = "0"
                                startDateJalali = JalaliCalendarEngine.todayJalali()
                                showFullSchedule = false
                                viewMode = AmortizationViewMode.MONTHLY
                                selectedJalaliYear = null
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("loan_calculator_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "بازنشانی مقادیر",
                                tint = ext.positive
                            )
                        }
                    }
                )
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
                        .testTag("loan_calculator_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Loan Details Input Card
                    item(key = "loan_calc_input_card") {
                        TarazinoGlassCard(
                            cornerRadius = 26.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("loan_calculator_input_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                TarazinoSectionHeader(
                                    title = "مشخصات وام و نرخ سود",
                                    subtitle = "مبلغ اصل، نرخ سود سالانه و مدت بازپرداخت را وارد کنید",
                                    icon = Icons.Default.Calculate,
                                    accentColor = ext.positive
                                )

                                // Calculation Formula Mode Selector
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "روش محاسبه سود وام:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LoanInterestCalculationMode.entries.forEach { mode ->
                                            val isSelected = calculationMode == mode
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (isSelected) {
                                                    ext.positive.copy(alpha = 0.16f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) ext.positive else ext.cardBorderTop.copy(alpha = 0.4f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { calculationMode = mode }
                                                    .testTag("loan_calc_mode_${mode.name.lowercase()}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = mode.labelFa,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isSelected) ext.positive else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = mode.subtitleFa,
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

                                // Principal Amount Input
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = principalInput,
                                        onValueChange = { raw ->
                                            val cleaned = PersianCurrencyEngine.toEnglishDigits(raw)
                                                .filter { it.isDigit() }
                                                .take(12)
                                            principalInput = cleaned
                                        },
                                        label = { Text("مبلغ اصل وام (تومان)") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.AccountBalance,
                                                contentDescription = null,
                                                tint = ext.positive
                                            )
                                        },
                                        supportingText = {
                                            if (parsedPrincipalToman > 0L) {
                                                Text(
                                                    text = if (privacyMasked) {
                                                        "••••"
                                                    } else {
                                                        PersianCurrencyEngine.formatAmount(parsedPrincipalToman, currencyUnit)
                                                    },
                                                    color = ext.positive,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("loan_principal_input")
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "۵۰ میلیون" to 50_000_000L,
                                            "۱۰۰ میلیون" to 100_000_000L,
                                            "۲۰۰ میلیون" to 200_000_000L,
                                            "۳۰۰ میلیون" to 300_000_000L,
                                            "۵۰۰ میلیون" to 500_000_000L
                                        ).forEach { (label, amount) ->
                                            FilterChip(
                                                selected = parsedPrincipalToman == amount,
                                                onClick = { principalInput = amount.toString() },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("loan_preset_principal_$amount")
                                            )
                                        }
                                    }
                                }

                                // Annual Interest Rate Input + Slider
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = interestRateInput,
                                        onValueChange = { raw ->
                                            val cleaned = PersianCurrencyEngine.toEnglishDigits(raw)
                                                .replace("٫", ".")
                                                .replace(",", ".")
                                                .filter { it.isDigit() || it == '.' }
                                                .take(6)
                                            interestRateInput = cleaned
                                        },
                                        label = { Text("نرخ سود سالانه (درصد)") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Percent,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("loan_interest_rate_input")
                                    )

                                    Slider(
                                        value = parsedInterestRate.coerceIn(0.0, 40.0).toFloat(),
                                        onValueChange = { newVal ->
                                            val rounded = (newVal * 2f).toInt() / 2.0
                                            interestRateInput = if (rounded % 1.0 == 0.0) {
                                                rounded.toInt().toString()
                                            } else {
                                                String.format(Locale.US, "%.1f", rounded)
                                            }
                                        },
                                        valueRange = 0f..40f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.secondary,
                                            activeTrackColor = MaterialTheme.colorScheme.secondary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("loan_interest_rate_slider")
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "۰٪ بدون سود" to "0",
                                            "۴٪ قرض‌الحسنه" to "4",
                                            "۱۴٪ مسکن/تسهیلات" to "14",
                                            "۱۸٪ بانکی" to "18",
                                            "۲۳٪ مرابحه" to "23",
                                            "۳۰٪ بازاری" to "30"
                                        ).forEach { (label, rate) ->
                                            FilterChip(
                                                selected = parsedInterestRate == rate.toDouble(),
                                                onClick = { interestRateInput = rate },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("loan_preset_rate_$rate")
                                            )
                                        }
                                    }
                                }

                                // Duration Input + Months / Years Unit Toggle
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = durationInput,
                                            onValueChange = { raw ->
                                                durationInput = PersianCurrencyEngine.toEnglishDigits(raw)
                                                    .filter { it.isDigit() }
                                                    .take(3)
                                            },
                                            label = { Text("مدت بازپرداخت (${durationUnit.labelFa})") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("loan_duration_input")
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LoanDurationUnit.entries.forEach { unit ->
                                                val selected = durationUnit == unit
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = {
                                                        if (durationUnit != unit) {
                                                            val currentVal = parsedDuration.coerceAtLeast(1)
                                                            durationInput = if (unit == LoanDurationUnit.YEARS) {
                                                                (currentVal / 12).coerceIn(1, 30).toString()
                                                            } else {
                                                                (currentVal * 12).coerceIn(1, 360).toString()
                                                            }
                                                            durationUnit = unit
                                                        }
                                                    },
                                                    label = {
                                                        Text(
                                                            text = unit.labelFa,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = ext.positive.copy(alpha = 0.22f),
                                                        selectedLabelColor = ext.positive
                                                    ),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("loan_duration_unit_${unit.name.lowercase()}")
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
                                        val presets = if (durationUnit == LoanDurationUnit.MONTHS) {
                                            listOf("۱۲ ماه" to 12, "۱۸ ماه" to 18, "۲۴ ماه" to 24, "۳۶ ماه" to 36, "۶۰ ماه" to 60)
                                        } else {
                                            listOf("۱ سال" to 1, "۲ سال" to 2, "۳ سال" to 3, "۴ سال" to 4, "۵ سال" to 5)
                                        }
                                        presets.forEach { (label, v) ->
                                            FilterChip(
                                                selected = parsedDuration == v,
                                                onClick = { durationInput = v.toString() },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("loan_preset_duration_$v")
                                            )
                                        }
                                    }
                                }

                                // Optional Extra Monthly Principal Payment (Accelerated Amortization)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = if (extraMonthlyPaymentInput == "0") "" else extraMonthlyPaymentInput,
                                        onValueChange = { raw ->
                                            val cleaned = PersianCurrencyEngine.toEnglishDigits(raw)
                                                .filter { it.isDigit() }
                                                .take(11)
                                            extraMonthlyPaymentInput = cleaned.ifEmpty { "0" }
                                        },
                                        label = { Text("پرداخت مازاد ماهانه روی اصل وام (اختیاری)") },
                                        placeholder = { Text("۰ تومان (بدون تسریع)") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Savings,
                                                contentDescription = null,
                                                tint = ext.info
                                            )
                                        },
                                        supportingText = {
                                            if (parsedExtraMonthlyToman > 0L) {
                                                Text(
                                                    text = if (privacyMasked) {
                                                        "••••"
                                                    } else {
                                                        "ماهیانه ${PersianCurrencyEngine.formatAmount(parsedExtraMonthlyToman, currencyUnit)} مستقیم از اصل بدهی کم می‌شود"
                                                    },
                                                    color = ext.info,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("loan_extra_monthly_payment_input")
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "۰ تومان" to 0L,
                                            "۱ میلیون" to 1_000_000L,
                                            "۲ میلیون" to 2_000_000L,
                                            "۵ میلیون" to 5_000_000L
                                        ).forEach { (label, extraAmt) ->
                                            FilterChip(
                                                selected = parsedExtraMonthlyToman == extraAmt,
                                                onClick = { extraMonthlyPaymentInput = extraAmt.toString() },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("loan_preset_extra_$extraAmt")
                                            )
                                        }
                                    }
                                }

                                // Start Date Selector (Jalali Calendar)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showDatePicker = true }
                                        .testTag("loan_start_date_picker_btn")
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
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = ext.positive,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "تاریخ شروع وام (شمسی):",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${JalaliCalendarEngine.formatJalaliShortText(startDateJalali)} (${PersianCurrencyEngine.toPersianDigits(startDateJalali)})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Clear Loan Repayment & Total Interest Paid Summary Card
                    item(key = "loan_calc_summary_card") {
                        LoanRepaymentSummaryCard(
                            summary = summary,
                            principalShareAnimated = animatedPrincipalShare.value,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onCreateLoanInWizard = onCreateLoanInWizard,
                            onShareSchedule = {
                                val reportText = LoanRepaymentCalculatorEngine.formatScheduleSummaryForShare(
                                    summary = summary,
                                    currencyUnit = currencyUnit
                                )
                                if (reportText.isNotBlank()) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "گزارش محاسبه سود و جدول اقساط وام — ترازینو")
                                        putExtra(Intent.EXTRA_TEXT, reportText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "اشتراک‌گذاری جدول اقساط وام")
                                    )
                                }
                            }
                        )
                    }

                    // 3. Interactive Principal vs. Interest Amortization Curve Chart
                    if (summary.isValid && summary.schedule.isNotEmpty()) {
                        item(key = "loan_amortization_curve_chart") {
                            AmortizationCurveChartCard(
                                summary = summary,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        // 4. Detailed Amortization Schedule Controls (Monthly/Yearly + Jalali Year Filter + CSV Export)
                        item(key = "loan_schedule_header") {
                            AmortizationScheduleControlsBar(
                                summary = summary,
                                viewMode = viewMode,
                                onViewModeChange = { viewMode = it },
                                selectedJalaliYear = activeJalaliYear,
                                onSelectJalaliYear = { selectedJalaliYear = it },
                                onExportCsv = { shareAmortizationCsv(context, summary) }
                            )
                        }

                        if (viewMode == AmortizationViewMode.YEARLY) {
                            items(
                                items = summary.yearlySummary,
                                key = { "loan_schedule_year_${it.jalaliYear}" },
                                contentType = { "loan_schedule_year_row" }
                            ) { yearRow ->
                                DetailedAmortizationYearRow(
                                    yearRow = yearRow,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    modifier = standardAnimateItem(animController)
                                )
                            }
                        } else {
                            items(
                                items = displayedSchedule,
                                key = { "loan_schedule_month_${it.monthNumber}" },
                                contentType = { "loan_schedule_row" }
                            ) { row ->
                                DetailedAmortizationMonthRow(
                                    row = row,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    modifier = standardAnimateItem(animController)
                                )
                            }

                            if (activeJalaliYear == null && filteredMonthlySchedule.size > 12) {
                                item(key = "loan_toggle_full_schedule_row") {
                                    val totalMonthsFa = PersianCurrencyEngine.toPersianDigits(filteredMonthlySchedule.size.toString())
                                    OutlinedButton(
                                        onClick = { showFullSchedule = !showFullSchedule },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("loan_toggle_full_schedule_button")
                                    ) {
                                        Icon(
                                            imageVector = if (showFullSchedule) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (showFullSchedule) {
                                                "نمایش خلاصه (۱۲ قسط اول)"
                                            } else {
                                                "نمایش کامل همه $totalMonthsFa قسط ماهانه"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "loan_calc_bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerModal(
            initialDateJalali = startDateJalali,
            onDismiss = { showDatePicker = false },
            onConfirmDate = { picked: String ->
                startDateJalali = picked
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun LoanRepaymentSummaryCard(
    summary: LoanRepaymentSummary,
    principalShareAnimated: Float,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onCreateLoanInWizard: (() -> Unit)?,
    onShareSchedule: () -> Unit
) {
    val ext = LocalTarazinoColors.current

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loan_repayment_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!summary.isValid) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "خطای اعتبارسنجی",
                        tint = ext.warning,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = summary.validationErrorFa ?: "لطفاً اطلاعات وام را به صورت معتبر وارد کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                return@Column
            }

            // Hero Monthly Repayment & Total Interest Callout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ext.heroStart, ext.heroMid, ext.heroEnd)
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "مبلغ قسط ماهانه",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.heroOnSurfaceMuted
                    )
                    Text(
                        text = if (privacyMasked) {
                            "••••••"
                        } else {
                            PersianCurrencyEngine.formatAmount(summary.monthlyRepaymentToman, currencyUnit)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = ext.heroOnSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("loan_monthly_repayment_value")
                    )
                    val monthsFa = PersianCurrencyEngine.toPersianDigits(summary.totalMonths.toString())
                    val rateText = PersianCurrencyEngine.toPersianDigits(
                        if (summary.annualInterestRatePercent % 1.0 == 0.0) {
                            summary.annualInterestRatePercent.toInt().toString()
                        } else {
                            String.format(Locale.US, "%.1f", summary.annualInterestRatePercent)
                        }
                    )
                    val surchargeText = PersianCurrencyEngine.toPersianDigits(
                        String.format(Locale.US, "%.1f", summary.interestToPrincipalPercent)
                    )
                    Text(
                        text = "برای $monthsFa ماه با نرخ سود سالانه $rateText٪ (${summary.calculationMode.labelFa})",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.heroAccent,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = if (privacyMasked) {
                                "کل سود پرداختی: ••••"
                            } else {
                                "کل سود پرداختی: ${PersianCurrencyEngine.formatAmount(summary.totalInterestToman, currencyUnit)} ($surchargeText٪ اصل وام)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.heroOnSurface,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .testTag("loan_total_interest_paid_badge")
                        )
                    }
                }
            }

            // Extra Monthly Principal Payment Savings Banner
            if (summary.extraMonthlyPaymentToman > 0L &&
                (summary.monthsSavedWithExtra > 0 || summary.interestSavedWithExtraToman > 0L)
            ) {
                val savedMonthsFa = PersianCurrencyEngine.toPersianDigits(summary.monthsSavedWithExtra.toString())
                val interestSavedText = if (privacyMasked) {
                    "••••"
                } else {
                    PersianCurrencyEngine.formatAmount(summary.interestSavedWithExtraToman, currencyUnit)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.positive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_extra_payment_savings_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = "صرفه‌جویی پرداخت مازاد",
                            tint = ext.positive,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "تأثیر پرداخت مازاد ماهانه روی اصل وام",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.positive
                            )
                            Text(
                                text = "تسویه $savedMonthsFa ماه زودتر و صرفه‌جویی $interestSavedText در کل سود پرداختی",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 4-Metric Structured Breakdown (Principal, Total Interest Paid, Total Repayment, Avg Monthly Interest)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    label = "اصل وام",
                    value = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(summary.principalAmountToman, currencyUnit),
                    accentColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "کل سود پرداختی",
                    value = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(summary.totalInterestToman, currencyUnit),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("loan_total_interest_tile")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    label = "جمع کل بازپرداخت",
                    value = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(summary.totalRepaymentToman, currencyUnit),
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                    label = "میانگین سود ماهانه",
                    value = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(summary.averageMonthlyInterestToman, currencyUnit),
                    accentColor = ext.warning,
                    modifier = Modifier.weight(1f)
                )
            }

            // Principal vs. Interest Visual Ratio Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val principalPct = (summary.principalShareRatio * 100f).toInt().coerceIn(0, 100)
                val interestPct = (100 - principalPct).coerceIn(0, 100)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "سهم اصل وام: ${PersianCurrencyEngine.toPersianDigits(principalPct.toString())}٪",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.positive
                    )
                    Text(
                        text = "سهم کل سود: ${PersianCurrencyEngine.toPersianDigits(interestPct.toString())}٪",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(principalShareAnimated.coerceIn(0.02f, 1f))
                            .clip(CircleShape)
                            .background(ext.positive)
                    )
                }
            }

            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.4f))

            // Estimated Jalali Payoff Date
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
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "تاریخ تسویه",
                        tint = ext.positive,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "تاریخ آخرین قسط و تسویه کامل:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = JalaliCalendarEngine.formatJalaliShortText(summary.estimatedPayoffDateJalali),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Action Buttons: Add to Portfolio & Share Monthly Payment Schedule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShareSchedule,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("loan_calculator_share_schedule_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "اشتراک جدول اقساط",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onCreateLoanInWizard != null) {
                    Button(
                        onClick = onCreateLoanInWizard,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.positive,
                            contentColor = ext.onPositive
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("loan_calculator_add_to_portfolio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ثبت در پوشه اقساط",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun shareAmortizationCsv(
    context: android.content.Context,
    summary: LoanRepaymentSummary
) {
    val csvContent = LoanRepaymentCalculatorEngine.exportScheduleToCsvText(summary)
    if (csvContent.isBlank()) return
    try {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val csvFile = File(reportsDir, "tarazino_amortization_schedule.csv")
        csvFile.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "جدول کامل استهلاک وام (CSV) — ترازینو")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "خروجی فایل CSV جدول استهلاک"))
    } catch (_: Exception) {
        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "جدول کامل استهلاک وام (CSV) — ترازینو")
            putExtra(Intent.EXTRA_TEXT, csvContent)
        }
        context.startActivity(Intent.createChooser(fallbackIntent, "اشتراک‌گذاری جدول CSV استهلاک"))
    }
}
