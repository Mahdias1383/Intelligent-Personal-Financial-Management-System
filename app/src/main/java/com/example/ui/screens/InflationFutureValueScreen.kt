package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.InflationFutureValueEngine
import com.example.domain.InflationScenarioComparison
import com.example.domain.InflationYearPoint
import com.example.ui.components.InflationChartDisplayMode
import com.example.ui.components.InflationFutureValueChartCanvas
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.tarazinoAmbientBackdrop
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated Inflation Future Value & Purchasing Power Estimator tool.
 * Lets users enter a present amount, number of years (1..50), and custom average annual
 * inflation rate (0..200%, decimal-supported) to estimate compound future equivalent value,
 * real purchasing power retention/erosion, 3-scenario sensitivity, interactive curves,
 * and a year-by-year Shamsi projection schedule.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InflationFutureValueScreen(
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    monthlyIncomeToman: Long = 0L,
    totalRemainingDebtToman: Long = 0L,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val context = LocalContext.current

    var amountInput by remember { mutableStateOf("100000000") }
    var yearsInput by remember { mutableStateOf("5") }
    var inflationRateInput by remember { mutableStateOf("35") }
    var chartMode by remember { mutableStateOf(InflationChartDisplayMode.FUTURE_NOMINAL) }
    var selectedChartYearOffset by remember { mutableIntStateOf(5) }
    var showAllScheduleRows by remember { mutableStateOf(false) }

    val parsedAmountToman = remember(amountInput) {
        PersianCurrencyEngine.toEnglishDigits(amountInput)
            .filter { it.isDigit() }
            .toLongOrNull() ?: 0L
    }
    val parsedYears = remember(yearsInput) {
        PersianCurrencyEngine.toEnglishDigits(yearsInput)
            .filter { it.isDigit() }
            .toIntOrNull() ?: 0
    }
    val parsedInflationRate = remember(inflationRateInput) {
        val normalized = PersianCurrencyEngine.toEnglishDigits(inflationRateInput)
            .replace("٫", ".")
            .replace(",", ".")
            .trim()
        normalized.toDoubleOrNull() ?: -1.0
    }

    val result = remember(parsedAmountToman, parsedYears, parsedInflationRate) {
        InflationFutureValueEngine.estimate(
            presentAmountToman = parsedAmountToman,
            years = parsedYears,
            annualInflationRatePercent = parsedInflationRate
        )
    }

    LaunchedEffect(result.years) {
        if (result.isValid) {
            selectedChartYearOffset = result.years
        }
    }

    val visibleScheduleRows = remember(result.yearlySchedule, showAllScheduleRows) {
        if (showAllScheduleRows || result.yearlySchedule.size <= 7) {
            result.yearlySchedule
        } else {
            result.yearlySchedule.take(6) + result.yearlySchedule.last()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "محاسبه‌گر تورم و ارزش آینده",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "تخمین ارزش اسمی آینده و قدرت خرید واقعی پول",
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inflation_calc_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            amountInput = "100000000"
                            yearsInput = "5"
                            inflationRateInput = "35"
                            chartMode = InflationChartDisplayMode.FUTURE_NOMINAL
                            showAllScheduleRows = false
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inflation_calc_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "بازنشانی مقادیر"
                        )
                    }
                    IconButton(
                        onClick = {
                            if (result.isValid) {
                                val report = InflationFutureValueEngine.formatSummaryForShare(
                                    result = result,
                                    unit = currencyUnit
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "تخمین تورم و ارزش آینده — ترازینو")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "اشتراک‌گذاری گزارش تورم")
                                    )
                                }
                            }
                        },
                        enabled = result.isValid,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inflation_calc_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "اشتراک‌گذاری گزارش"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .tarazinoAmbientBackdrop(
                    backgroundColor = MaterialTheme.colorScheme.background,
                    auroraPrimary = ext.auroraPrimary,
                    auroraSecondary = ext.auroraSecondary,
                    auroraTertiary = ext.auroraTertiary
                )
                .padding(innerPadding)
                .testTag("inflation_future_value_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // =====================================================================
                // 1. HERO FUTURE VALUE & PURCHASING POWER SUMMARY CARD
                // =====================================================================
                item(key = "inflation_hero_summary") {
                    if (result.isValid) {
                        InflationHeroResultCard(
                            result = result,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    } else {
                        TarazinoGlassCard(
                            accentBorderColor = ext.danger.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = ext.danger,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = result.validationErrorFa ?: "لطفاً مقادیر معتبر وارد کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.danger
                                )
                            }
                        }
                    }
                }

                // =====================================================================
                // 2. INPUT STUDIO CARD (AMOUNT, YEARS, ANNUAL INFLATION RATE)
                // =====================================================================
                item(key = "inflation_input_studio") {
                    TarazinoGlassCard(
                        accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TarazinoSectionHeader(
                                title = "تنظیم پارامترهای محاسبه",
                                subtitle = "مبلغ فعلی، تعداد سال و میانگین نرخ تورم سالانه مورد نظر خود را وارد کنید",
                                icon = Icons.Default.Percent,
                                accentColor = ext.warning
                            )

                            // A. Present Amount
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { raw ->
                                    val digits = PersianCurrencyEngine.toEnglishDigits(raw)
                                        .filter { it.isDigit() }
                                        .take(13)
                                    amountInput = digits
                                },
                                label = { Text("مبلغ فعلی (${currencyUnit.labelFa})") },
                                placeholder = { Text("مثلاً 100000000") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                supportingText = if (parsedAmountToman > 0L && !privacyMasked) {
                                    {
                                        Text(
                                            text = PersianCurrencyEngine.amountToPersianWords(
                                                parsedAmountToman,
                                                currencyUnit
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    null
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inflation_amount_input")
                            )

                            // Quick amount presets + live portfolio shortcuts
                            val amountPresets = remember(monthlyIncomeToman, totalRemainingDebtToman) {
                                buildList {
                                    if (monthlyIncomeToman > 0L) {
                                        add("درآمد ماهانه" to monthlyIncomeToman)
                                    }
                                    if (totalRemainingDebtToman > 0L) {
                                        add("کل بدهی فعلی" to totalRemainingDebtToman)
                                    }
                                    add("۱۰ میلیون" to 10_000_000L)
                                    add("۵۰ میلیون" to 50_000_000L)
                                    add("۱۰۰ میلیون" to 100_000_000L)
                                    add("۵۰۰ میلیون" to 500_000_000L)
                                    add("۱ میلیارد" to 1_000_000_000L)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                amountPresets.forEach { (label, presetVal) ->
                                    val selected = parsedAmountToman == presetVal
                                    FilterChip(
                                        selected = selected,
                                        onClick = { amountInput = presetVal.toString() },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // B. Number of Years
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = yearsInput,
                                    onValueChange = { raw ->
                                        val digits = PersianCurrencyEngine.toEnglishDigits(raw)
                                            .filter { it.isDigit() }
                                            .take(2)
                                        yearsInput = digits
                                    },
                                    label = { Text("تعداد سال (۱ تا ۵۰)") },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inflation_years_input")
                                )

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "سال مقصد",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString()),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Slider(
                                value = parsedYears.coerceIn(1, 50).toFloat(),
                                onValueChange = { yearsInput = it.roundToInt().coerceIn(1, 50).toString() },
                                valueRange = 1f..50f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("inflation_years_slider")
                            )

                            val yearPresets = listOf(1, 3, 5, 10, 15, 20, 30)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                yearPresets.forEach { yr ->
                                    val selected = parsedYears == yr
                                    FilterChip(
                                        selected = selected,
                                        onClick = { yearsInput = yr.toString() },
                                        label = {
                                            Text(
                                                text = "${PersianCurrencyEngine.toPersianDigits(yr.toString())} سال",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // C. Average Annual Inflation Rate (%)
                            OutlinedTextField(
                                value = inflationRateInput,
                                onValueChange = { raw ->
                                    val normalized = PersianCurrencyEngine.toEnglishDigits(raw)
                                        .replace("٫", ".")
                                        .replace(",", ".")
                                    val filtered = buildString {
                                        var dotSeen = false
                                        for (ch in normalized) {
                                            if (ch.isDigit()) append(ch)
                                            else if (ch == '.' && !dotSeen) {
                                                dotSeen = true
                                                append('.')
                                            }
                                        }
                                    }.take(6)
                                    inflationRateInput = filtered
                                },
                                label = { Text("میانگین نرخ تورم سالانه (٪)") },
                                placeholder = { Text("مثلاً 35 یا 3.5") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Percent,
                                        contentDescription = null,
                                        tint = ext.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inflation_rate_input")
                            )

                            Slider(
                                value = parsedInflationRate.coerceIn(0.0, 80.0).toFloat(),
                                onValueChange = { v ->
                                    val rounded = (v * 2f).roundToInt() / 2f
                                    inflationRateInput = if (rounded % 1f == 0f) {
                                        rounded.toInt().toString()
                                    } else {
                                        String.format(Locale.US, "%.1f", rounded)
                                    }
                                },
                                valueRange = 0f..80f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ext.warning,
                                    activeTrackColor = ext.warning
                                ),
                                modifier = Modifier.testTag("inflation_rate_slider")
                            )

                            val ratePresets = listOf(
                                "۳٪ جهانی" to "3",
                                "۱۰٪ ملایم" to "10",
                                "۲۰٪" to "20",
                                "۳۰٪" to "30",
                                "۳۵٪" to "35",
                                "۴۵٪" to "45",
                                "۶۰٪" to "60"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ratePresets.forEach { (label, rateStr) ->
                                    val presetNum = rateStr.toDouble()
                                    val selected = parsedInflationRate == presetNum
                                    FilterChip(
                                        selected = selected,
                                        onClick = { inflationRateInput = rateStr },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.warning.copy(alpha = 0.16f),
                                            selectedLabelColor = ext.warning
                                        ),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }
                        }
                    }
                }

                // =====================================================================
                // 3. INTERACTIVE TRAJECTORY CHART CARD
                // =====================================================================
                if (result.isValid) {
                    item(key = "inflation_chart_card") {
                        TarazinoGlassCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TarazinoSectionHeader(
                                    title = "نمودار روند تورم و قدرت خرید",
                                    subtitle = "نمایش رشد مرکب ارزش اسمی یا افت قدرت خرید واقعی در طول سال‌ها",
                                    icon = Icons.Default.ShowChart,
                                    accentColor = ext.warning
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InflationChartDisplayMode.entries.forEach { mode ->
                                        val selected = chartMode == mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { chartMode = mode },
                                            label = {
                                                Text(
                                                    text = mode.labelFa,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (mode == InflationChartDisplayMode.FUTURE_NOMINAL) {
                                                    ext.warning.copy(alpha = 0.16f)
                                                } else {
                                                    ext.danger.copy(alpha = 0.16f)
                                                },
                                                selectedLabelColor = if (mode == InflationChartDisplayMode.FUTURE_NOMINAL) {
                                                    ext.warning
                                                } else {
                                                    ext.danger
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("inflation_chart_mode_${mode.name.lowercase()}")
                                        )
                                    }
                                }

                                InflationFutureValueChartCanvas(
                                    result = result,
                                    displayMode = chartMode,
                                    selectedYearOffset = selectedChartYearOffset,
                                    onSelectYearOffset = { selectedChartYearOffset = it },
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            }
                        }
                    }

                    // =====================================================================
                    // 4. THREE-SCENARIO SENSITIVITY COMPARISON CARD
                    // =====================================================================
                    item(key = "inflation_scenarios_card") {
                        TarazinoGlassCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TarazinoSectionHeader(
                                    title = "مقایسه ۳ سناریوی تورمی",
                                    subtitle = "حساسیت ارزش آینده در برابر کاهش یا افزایش میانگین نرخ تورم",
                                    icon = Icons.Default.CompareArrows,
                                    accentColor = MaterialTheme.colorScheme.secondary
                                )

                                result.scenarios.forEach { scenario ->
                                    InflationScenarioRow(
                                        scenario = scenario,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        onApplyRate = {
                                            inflationRateInput = if (scenario.annualInflationRatePercent % 1.0 == 0.0) {
                                                scenario.annualInflationRatePercent.toInt().toString()
                                            } else {
                                                String.format(Locale.US, "%.1f", scenario.annualInflationRatePercent)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // =====================================================================
                    // 5. YEAR-BY-YEAR SHAMSI PROJECTION TABLE
                    // =====================================================================
                    item(key = "inflation_schedule_header") {
                        TarazinoGlassCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TarazinoSectionHeader(
                                    title = "جدول سال‌به‌سال ارزش آینده و قدرت خرید",
                                    subtitle = "نمایش دقیق سال‌های ${PersianCurrencyEngine.toPersianDigits(result.startJalaliYear.toString())} تا ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())}",
                                    icon = Icons.Default.TableChart,
                                    accentColor = MaterialTheme.colorScheme.primary
                                )

                                // Table column headers
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "سال",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(0.75f)
                                    )
                                    Text(
                                        text = "ارزش اسمی معادل",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.warning,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    Text(
                                        text = "قدرت خرید واقعی",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.danger,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                }

                                visibleScheduleRows.forEachIndexed { idx, row ->
                                    val isEllipsisGap = !showAllScheduleRows &&
                                        result.yearlySchedule.size > 7 &&
                                        idx == visibleScheduleRows.lastIndex
                                    if (isEllipsisGap) {
                                        Text(
                                            text = "••• ${PersianCurrencyEngine.toPersianDigits((result.yearlySchedule.size - 7).toString())} سال میانی دیگر •••",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                        )
                                    }
                                    InflationScheduleYearRow(
                                        point = row,
                                        isFinalYear = row.yearOffset == result.years,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                    if (idx < visibleScheduleRows.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                    }
                                }

                                if (result.yearlySchedule.size > 7) {
                                    OutlinedButton(
                                        onClick = { showAllScheduleRows = !showAllScheduleRows },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("inflation_toggle_full_schedule_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (showAllScheduleRows) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (showAllScheduleRows) {
                                                "نمایش خلاصه جدول"
                                            } else {
                                                "نمایش تمام ${PersianCurrencyEngine.toPersianDigits(result.yearlySchedule.size.toString())} ردیف سالانه"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Formula & Methodology footnote
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "فرمول مرکب: ارزش اسمی آینده = مبلغ فعلی × (۱ + نرخ تورم) به توان سال | قدرت خرید واقعی = مبلغ فعلی ÷ (۱ + نرخ تورم) به توان سال.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "inflation_bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun InflationHeroResultCard(
    result: com.example.domain.InflationFutureValueResult,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    ext.warning.copy(alpha = 0.65f),
                    ext.danger.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                )
            )
        ),
        shadowElevation = if (ext.isDark) 0.dp else 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inflation_hero_result_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ext.warning.copy(alpha = if (ext.isDark) 0.22f else 0.12f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(18.dp),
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ext.warning.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "ارزش اسمی معادل در سال ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ext.warning.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = InflationFutureValueEngine.formatMultiplierFa(result.cumulativeMultiplier),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.warning,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Primary Future Equivalent Amount Headline
            Text(
                text = if (privacyMasked) {
                    "••••••••"
                } else {
                    PersianCurrencyEngine.formatAmount(result.futureEquivalentToman, currencyUnit)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = ext.warning,
                modifier = Modifier.testTag("inflation_future_value_headline")
            )

            if (!privacyMasked && !result.overflowCapped) {
                Text(
                    text = "برای خرید کالا یا خدماتی که امروز ${
                        PersianCurrencyEngine.formatCompactAmount(result.presentAmountToman, currencyUnit)
                    } ارزش دارد، پس از ${
                        PersianCurrencyEngine.toPersianDigits(result.years.toString())
                    } سال با تورم ${
                        InflationFutureValueEngine.formatPercentFa(result.annualInflationRatePercent)
                    } به این مبلغ نیاز دارید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = result.overflowCapped) {
                Text(
                    text = "توجه: به دلیل نرخ تورم و بازه زمانی بسیار بالا، عدد نهایی برای جلوگیری از سرریز محاسباتی در سقف ایمن محدود شده است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.danger
                )
            }

            // Visual proportion bar: Present Value vs Cumulative Inflation Rise
            val baseRatio = if (result.futureEquivalentToman > 0L) {
                (result.presentAmountToman.toDouble() / result.futureEquivalentToman.toDouble())
                    .toFloat()
                    .coerceIn(0.04f, 1f)
            } else {
                1f
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(ext.warning.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(baseRatio)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(ext.warning)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مبلغ پایه امروز: ${InflationFutureValueEngine.formatPercentFa(result.retainedPurchasingPowerPercent)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "افزایش ناشی از تورم: +${InflationFutureValueEngine.formatPercentFa(result.cumulativeInflationPercent, decimals = 0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Companion 2-column metric tiles: Purchasing Power Remaining & Doubling Period
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.danger.copy(alpha = if (ext.isDark) 0.16f else 0.08f),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = ext.danger,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "قدرت خرید پول نقد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                                result.futurePurchasingPowerToman,
                                currencyUnit
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("inflation_purchasing_power_value")
                        )
                        Text(
                            text = "${InflationFutureValueEngine.formatPercentFa(result.erodedPurchasingPowerPercent)} کاهش قدرت خرید",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = if (ext.isDark) 0.16f else 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "دوبرابر شدن قیمت‌ها",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = InflationFutureValueEngine.formatDoublingYearsFa(result.priceDoublingYears),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "نرخ مرکب ${InflationFutureValueEngine.formatPercentFa(result.annualInflationRatePercent)} سالانه",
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

@Composable
private fun InflationScenarioRow(
    scenario: InflationScenarioComparison,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onApplyRate: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val accent = when {
        scenario.isUserSelected -> ext.warning
        scenario.id == "optimistic" -> ext.positive
        else -> ext.danger
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (scenario.isUserSelected) {
            accent.copy(alpha = if (ext.isDark) 0.18f else 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (scenario.isUserSelected) 1.3.dp else 1.dp,
            color = if (scenario.isUserSelected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onApplyRate)
            .testTag("inflation_scenario_${scenario.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1.1f)) {
                Text(
                    text = scenario.labelFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "تورم سالانه ${InflationFutureValueEngine.formatPercentFa(scenario.annualInflationRatePercent)} • ${InflationFutureValueEngine.formatMultiplierFa(scenario.cumulativeMultiplier)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                        scenario.futureEquivalentToman,
                        currencyUnit
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "قدرت خرید: ${InflationFutureValueEngine.formatPercentFa(scenario.retainedPurchasingPowerPercent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InflationScheduleYearRow(
    point: InflationYearPoint,
    isFinalYear: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isFinalYear) ext.warning.copy(alpha = if (ext.isDark) 0.14f else 0.08f) else Color.Transparent
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(0.75f)) {
            Text(
                text = PersianCurrencyEngine.toPersianDigits(point.jalaliYear.toString()),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isFinalYear) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (point.yearOffset == 0) "پایه" else "+${PersianCurrencyEngine.toPersianDigits(point.yearOffset.toString())} سال",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier.weight(1.3f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                    point.futureEquivalentToman,
                    currencyUnit
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (point.yearOffset == 0) MaterialTheme.colorScheme.primary else ext.warning,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = InflationFutureValueEngine.formatMultiplierFa(point.cumulativeMultiplier),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier.weight(1.2f),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                    point.purchasingPowerToman,
                    currencyUnit
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (point.yearOffset == 0) MaterialTheme.colorScheme.primary else ext.danger,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = InflationFutureValueEngine.formatPercentFa(point.retainedPurchasingPowerPercent),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
