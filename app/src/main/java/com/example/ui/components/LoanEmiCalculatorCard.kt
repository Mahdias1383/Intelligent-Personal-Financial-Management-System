package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.EmiDurationUnit
import com.example.domain.LoanEmiCalculatorEngine
import com.example.domain.LoanEmiResult
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class EmiBreakdownMode(val labelFa: String) {
    YEARLY("خلاصه سالانه"),
    MONTHLY("جدول ماهانه")
}

/**
 * Standalone, self-contained Equated Monthly Installment (EMI) Calculator component.
 *
 * Computes exact monthly loan payments, total interest cost, principal-to-interest breakdown,
 * Jalali payoff date, and an interactive yearly/monthly amortization schedule from user-defined
 * principal amount, annual interest rate, and loan duration (in months or years).
 */
@Composable
fun LoanEmiCalculatorCard(
    modifier: Modifier = Modifier,
    currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    privacyMasked: Boolean = false,
    initialPrincipalToman: Long = 100_000_000L,
    initialAnnualInterestRatePercent: Double = 23.0,
    initialDurationMonths: Int = 36
) {
    val ext = LocalTarazinoColors.current
    val cs = MaterialTheme.colorScheme

    var principalToman by remember { mutableLongStateOf(initialPrincipalToman.coerceAtLeast(0L)) }
    var principalText by remember { mutableStateOf(initialPrincipalToman.toString()) }

    var annualRatePercent by remember { mutableDoubleStateOf(initialAnnualInterestRatePercent.coerceIn(0.0, 60.0)) }
    var rateText by remember { mutableStateOf(formatRateInput(initialAnnualInterestRatePercent)) }

    var durationUnit by remember { mutableStateOf(EmiDurationUnit.MONTHS) }
    var durationValue by remember { mutableIntStateOf(initialDurationMonths.coerceIn(1, 360)) }
    var durationText by remember { mutableStateOf(initialDurationMonths.toString()) }

    var showSchedule by remember { mutableStateOf(false) }
    var breakdownMode by remember { mutableStateOf(EmiBreakdownMode.YEARLY) }

    val durationMonths = remember(durationValue, durationUnit) {
        LoanEmiCalculatorEngine.toMonths(durationValue, durationUnit)
    }

    val result: LoanEmiResult = remember(principalToman, annualRatePercent, durationMonths) {
        LoanEmiCalculatorEngine.calculate(
            principalToman = principalToman,
            annualInterestRatePercent = annualRatePercent,
            durationMonths = durationMonths
        )
    }

    val animatedPrincipalFraction by animateFloatAsState(
        targetValue = (result.principalSharePercent / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "emi_principal_ring_fraction"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("emi_calculator_card"),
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
            // Header Row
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
                            .background(cs.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = "ماشین‌حساب قسط وام",
                            tint = cs.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ماشین‌حساب قسط ماهانه وام (EMI)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "محاسبه دقیق قسط، سود کل و جدول استهلاک بر اساس مبلغ، نرخ و مدت",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        principalToman = initialPrincipalToman
                        principalText = initialPrincipalToman.toString()
                        annualRatePercent = initialAnnualInterestRatePercent
                        rateText = formatRateInput(initialAnnualInterestRatePercent)
                        durationUnit = EmiDurationUnit.MONTHS
                        durationValue = initialDurationMonths
                        durationText = initialDurationMonths.toString()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("emi_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "بازنشانی مقادیر پیش‌فرض",
                        tint = cs.onSurfaceVariant
                    )
                }
            }

            // Hero Result Card + Donut Ring Breakdown
            EmiHeroResultSection(
                result = result,
                animatedPrincipalFraction = animatedPrincipalFraction,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked,
                principalColor = ext.positive,
                interestColor = ext.warning
            )

            // Quick Loan Rate Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "الگوهای آماده وام و تسهیلات",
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
                    LoanEmiCalculatorEngine.defaultPresets.forEach { preset ->
                        val isSelected =
                            kotlin.math.abs(annualRatePercent - preset.annualInterestRatePercent) < 0.05 &&
                                durationMonths == preset.durationMonths
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                annualRatePercent = preset.annualInterestRatePercent
                                rateText = formatRateInput(preset.annualInterestRatePercent)
                                durationUnit = EmiDurationUnit.MONTHS
                                durationValue = preset.durationMonths
                                durationText = preset.durationMonths.toString()
                            },
                            label = {
                                Text(
                                    text = preset.labelFa,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.primary.copy(alpha = 0.16f),
                                selectedLabelColor = cs.primary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("emi_preset_${preset.id}")
                        )
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

            // 1. Principal Input & Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مبلغ اصل وام (${currencyUnit.labelFa})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Text(
                        text = PersianCurrencyEngine.formatCompactAmount(principalToman, currencyUnit, privacyMasked),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }

                OutlinedTextField(
                    value = principalText,
                    onValueChange = { raw ->
                        val digits = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }.take(12)
                        principalText = digits
                        principalToman = digits.toLongOrNull() ?: 0L
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("مثلاً ۱۰۰۰۰۰۰۰۰") },
                    supportingText = {
                        if (principalToman > 0L && !privacyMasked) {
                            Text(
                                text = PersianCurrencyEngine.amountToPersianWords(principalToman, currencyUnit),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_principal_input")
                )

                val sliderPrincipalValue = principalToman.coerceIn(5_000_000L, 1_000_000_000L).toFloat()
                Slider(
                    value = sliderPrincipalValue,
                    onValueChange = { rawVal ->
                        val stepped = ((rawVal / 5_000_000f).roundToLong() * 5_000_000L).coerceAtLeast(5_000_000L)
                        principalToman = stepped
                        principalText = stepped.toString()
                    },
                    valueRange = 5_000_000f..1_000_000_000f,
                    colors = SliderDefaults.colors(
                        thumbColor = cs.primary,
                        activeTrackColor = cs.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_principal_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        50_000_000L to "۵۰ میلیون",
                        100_000_000L to "۱۰۰ میلیون",
                        250_000_000L to "۲۵۰ میلیون",
                        500_000_000L to "۵۰۰ میلیون"
                    ).forEach { (amt, label) ->
                        FilterChip(
                            selected = principalToman == amt,
                            onClick = {
                                principalToman = amt
                                principalText = amt.toString()
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            // 2. Annual Interest Rate Input & Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نرخ سود سالانه (درصد)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Text(
                        text = LoanEmiCalculatorEngine.formatPercentFa(annualRatePercent),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ext.warning
                    )
                }

                OutlinedTextField(
                    value = rateText,
                    onValueChange = { raw ->
                        val normalized = PersianCurrencyEngine.toEnglishDigits(raw)
                            .replace('٫', '.')
                            .replace(',', '.')
                        val cleaned = buildString {
                            var dotSeen = false
                            for (ch in normalized) {
                                when {
                                    ch.isDigit() -> append(ch)
                                    ch == '.' && !dotSeen -> {
                                        dotSeen = true
                                        append(ch)
                                    }
                                }
                            }
                        }.take(6)
                        rateText = cleaned
                        val parsed = cleaned.toDoubleOrNull() ?: 0.0
                        annualRatePercent = parsed.coerceIn(0.0, LoanEmiCalculatorEngine.MAX_ANNUAL_RATE_PERCENT)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("مثلاً ۲۳") },
                    suffix = { Text("٪ سالانه") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_interest_rate_input")
                )

                Slider(
                    value = annualRatePercent.coerceIn(0.0, 48.0).toFloat(),
                    onValueChange = { rawRate ->
                        val snapped = (rawRate * 2f).roundToInt() / 2.0
                        annualRatePercent = snapped
                        rateText = formatRateInput(snapped)
                    },
                    valueRange = 0f..48f,
                    colors = SliderDefaults.colors(
                        thumbColor = ext.warning,
                        activeTrackColor = ext.warning
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_interest_rate_slider")
                )
            }

            // 3. Loan Duration Input (Months / Years Toggle) & Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مدت بازپرداخت",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EmiDurationUnit.entries.forEach { unit ->
                            val selected = durationUnit == unit
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (durationUnit != unit) {
                                        val converted = if (unit == EmiDurationUnit.YEARS) {
                                            (durationMonths / 12.0).roundToInt().coerceIn(1, 30)
                                        } else {
                                            durationMonths.coerceIn(1, 360)
                                        }
                                        durationUnit = unit
                                        durationValue = converted
                                        durationText = converted.toString()
                                    }
                                },
                                label = { Text(unit.labelFa, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(
                                        if (unit == EmiDurationUnit.MONTHS) "emi_unit_months_chip"
                                        else "emi_unit_years_chip"
                                    )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        val digits = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }.take(3)
                        durationText = digits
                        val maxVal = if (durationUnit == EmiDurationUnit.YEARS) 30 else 360
                        val parsed = (digits.toIntOrNull() ?: 1).coerceIn(1, maxVal)
                        durationValue = parsed
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text(durationUnit.labelFa) },
                    supportingText = {
                        Text(
                            text = "کل تعداد اقساط: ${LoanEmiCalculatorEngine.formatDurationFa(durationMonths)} • تسویه: ${result.payoffMonthYearFa}"
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_duration_input")
                )

                val sliderRange = if (durationUnit == EmiDurationUnit.YEARS) 1f..20f else 3f..120f
                Slider(
                    value = durationValue.toFloat().coerceIn(sliderRange.start, sliderRange.endInclusive),
                    onValueChange = { rawDur ->
                        val snapped = rawDur.roundToInt().coerceAtLeast(1)
                        durationValue = snapped
                        durationText = snapped.toString()
                    },
                    valueRange = sliderRange,
                    colors = SliderDefaults.colors(
                        thumbColor = ext.info,
                        activeTrackColor = ext.info
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("emi_duration_slider")
                )
            }

            // Expandable Amortization Schedule Toggle
            OutlinedButton(
                onClick = { showSchedule = !showSchedule },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("emi_toggle_schedule_button")
            ) {
                Icon(
                    imageVector = if (showSchedule) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (showSchedule) "بستن جدول استهلاک اقساط" else "مشاهده جدول استهلاک و تفکیک اصل و سود",
                    fontWeight = FontWeight.SemiBold
                )
            }

            AnimatedVisibility(
                visible = showSchedule && result.isValid,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                EmiAmortizationScheduleSection(
                    result = result,
                    mode = breakdownMode,
                    onSelectMode = { breakdownMode = it },
                    currencyUnit = currencyUnit,
                    privacyMasked = privacyMasked,
                    principalColor = ext.positive,
                    interestColor = ext.warning
                )
            }
        }
    }
}

@Composable
private fun EmiHeroResultSection(
    result: LoanEmiResult,
    animatedPrincipalFraction: Float,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    principalColor: Color,
    interestColor: Color
) {
    val cs = MaterialTheme.colorScheme
    val heroStart = cs.primaryContainer.copy(alpha = 0.55f)
    val heroEnd = cs.surfaceContainerHigh

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emi_hero_result_card"),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(heroStart, heroEnd),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    )
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "قسط ماهانه ثابت (EMI)",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = PersianCurrencyEngine.formatAmount(
                            result.monthlyEmiToman,
                            currencyUnit,
                            includeUnit = true,
                            privacyMasked = privacyMasked
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("emi_monthly_payment_value")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "تسویه در ${result.payoffMonthYearFa} (${LoanEmiCalculatorEngine.formatDurationFa(result.durationMonths)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Principal vs Interest Donut Chart
                Box(
                    modifier = Modifier.size(86.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = cs.outlineVariant.copy(alpha = 0.25f)
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val strokeWidth = 10.dp.toPx()
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                        val principalSweep = 360f * animatedPrincipalFraction
                        val interestSweep = (360f - principalSweep).coerceAtLeast(0f)

                        if (principalSweep > 0f) {
                            drawArc(
                                color = principalColor,
                                startAngle = -90f,
                                sweepAngle = principalSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )
                        }
                        if (interestSweep > 0f) {
                            drawArc(
                                color = interestColor,
                                startAngle = -90f + principalSweep,
                                sweepAngle = interestSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = LoanEmiCalculatorEngine.formatPercentFa(result.interestSharePercent, decimals = 0),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = interestColor
                        )
                        Text(
                            text = "سهم سود",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            // Three Compact KPI Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmiMiniMetricTile(
                    label = "اصل وام",
                    value = PersianCurrencyEngine.formatCompactAmount(result.principalToman, currencyUnit, privacyMasked),
                    dotColor = principalColor,
                    modifier = Modifier.weight(1f)
                )
                EmiMiniMetricTile(
                    label = "مجموع سود",
                    value = PersianCurrencyEngine.formatCompactAmount(result.totalInterestToman, currencyUnit, privacyMasked),
                    dotColor = interestColor,
                    modifier = Modifier.weight(1f)
                )
                EmiMiniMetricTile(
                    label = "بازپرداخت کل",
                    value = PersianCurrencyEngine.formatCompactAmount(result.totalPayableToman, currencyUnit, privacyMasked),
                    dotColor = cs.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EmiMiniMetricTile(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = cs.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmiAmortizationScheduleSection(
    result: LoanEmiResult,
    mode: EmiBreakdownMode,
    onSelectMode: (EmiBreakdownMode) -> Unit,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    principalColor: Color,
    interestColor: Color
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "تفکیک پرداخت اصل و سود",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EmiBreakdownMode.entries.forEach { tab ->
                    FilterChip(
                        selected = mode == tab,
                        onClick = { onSelectMode(tab) },
                        label = { Text(tab.labelFa, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        if (mode == EmiBreakdownMode.YEARLY) {
            result.yearlySummaries.forEach { year ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.surface)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "سال ${PersianCurrencyEngine.toPersianDigits(year.yearIndex.toString())} (${PersianCurrencyEngine.toPersianDigits(year.monthsCovered.toString())} قسط)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "مانده: ${PersianCurrencyEngine.formatCompactAmount(year.endingBalanceToman, currencyUnit, privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(interestColor.copy(alpha = 0.85f))
                    ) {
                        val weight = year.principalShareRatio.coerceIn(0.01f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(weight)
                                .height(7.dp)
                                .background(principalColor)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "اصل: ${PersianCurrencyEngine.formatCompactAmount(year.principalPaidToman, currencyUnit, privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = principalColor
                        )
                        Text(
                            text = "سود: ${PersianCurrencyEngine.formatCompactAmount(year.interestPaidToman, currencyUnit, privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = interestColor
                        )
                    }
                }
            }
        } else {
            val previewRows = result.schedule.take(24)
            previewRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "قسط ${PersianCurrencyEngine.toPersianDigits(row.monthIndex.toString())} • ${row.dueDateShortFa}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "اصل: ${PersianCurrencyEngine.formatCompactAmount(row.principalComponentToman, currencyUnit, privacyMasked)} | سود: ${PersianCurrencyEngine.formatCompactAmount(row.interestComponentToman, currencyUnit, privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text(
                        text = PersianCurrencyEngine.formatCompactAmount(row.closingBalanceToman, currencyUnit, privacyMasked),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }
            }
            if (result.schedule.size > previewRows.size) {
                Text(
                    text = "نمایش ۲۴ قسط اول از ${PersianCurrencyEngine.toPersianDigits(result.schedule.size.toString())} قسط — برای مشاهده کل دوره، «خلاصه سالانه» را انتخاب کنید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatRateInput(rate: Double): String {
    val rounded = (rate * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
}
