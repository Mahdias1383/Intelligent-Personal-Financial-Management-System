package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.InflationFutureValueEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

/**
 * Interactive inline Inflation Future Value estimator card embedded inside the
 * Intelligence & Calculators hub, with 1-tap expansion to the full-screen studio.
 */
@Composable
fun InflationQuickEstimatorSection(
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenFullInflationEstimator: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    var amountInput by remember { mutableStateOf("100000000") }
    var years by remember { mutableIntStateOf(5) }
    var inflationRatePercent by remember { mutableFloatStateOf(35f) }

    val parsedAmountToman = remember(amountInput) {
        PersianCurrencyEngine.toEnglishDigits(amountInput)
            .filter { it.isDigit() }
            .toLongOrNull() ?: 0L
    }

    val result = remember(parsedAmountToman, years, inflationRatePercent) {
        InflationFutureValueEngine.estimate(
            presentAmountToman = parsedAmountToman,
            years = years,
            annualInflationRatePercent = inflationRatePercent.toDouble()
        )
    }

    TarazinoGlassCard(
        accentBorderColor = ext.warning.copy(alpha = 0.42f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("intel_inflation_quick_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "تخمین‌گر تورم و ارزش آینده پول",
                subtitle = "محاسبه ارزش اسمی آینده و قدرت خرید واقعی بر اساس نرخ تورم سالانه دلخواه",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                accentColor = ext.warning,
                trailing = if (onOpenFullInflationEstimator != null) {
                    {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.warning.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenFullInflationEstimator() }
                                .testTag("intel_open_full_inflation_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "نمای کامل",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.warning
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "باز کردن نمای کامل محاسبه‌گر تورم",
                                    tint = ext.warning,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                } else {
                    null
                }
            )

            // Present amount input
            OutlinedTextField(
                value = amountInput,
                onValueChange = { raw ->
                    val cleaned = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }.take(13)
                    amountInput = cleaned
                },
                label = { Text("مبلغ فعلی (${currencyUnit.labelFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = if (parsedAmountToman > 0L && !privacyMasked) {
                    {
                        Text(
                            text = PersianCurrencyEngine.amountToPersianWords(parsedAmountToman, currencyUnit),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("intel_inflation_amount_input")
            )

            // Years & Annual Inflation Rate sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مدت زمان",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits(years.toString())} سال (تا ${PersianCurrencyEngine.toPersianDigits(result.targetJalaliYear.toString())})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = years.toFloat(),
                    onValueChange = { years = it.roundToInt().coerceIn(1, 30) },
                    valueRange = 1f..30f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("intel_inflation_years_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "میانگین نرخ تورم سالانه",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = InflationFutureValueEngine.formatPercentFa(inflationRatePercent.toDouble(), decimals = 0),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ext.warning
                    )
                }
                Slider(
                    value = inflationRatePercent,
                    onValueChange = { inflationRatePercent = it.roundToInt().toFloat().coerceIn(0f, 80f) },
                    valueRange = 0f..80f,
                    colors = SliderDefaults.colors(
                        thumbColor = ext.warning,
                        activeTrackColor = ext.warning
                    ),
                    modifier = Modifier.testTag("intel_inflation_rate_slider")
                )
            }

            // Live Result Strip
            if (result.isValid) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ext.warning.copy(alpha = if (ext.isDark) 0.18f else 0.10f),
                                    ext.danger.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
                                )
                            )
                        )
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ارزش اسمی معادل آینده",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(result.futureEquivalentToman, currencyUnit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.warning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ضریب ${InflationFutureValueEngine.formatMultiplierFa(result.cumulativeMultiplier)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "قدرت خرید واقعی پول فعلی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(result.futurePurchasingPowerToman, currencyUnit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${InflationFutureValueEngine.formatPercentFa(result.retainedPurchasingPowerPercent)} حفظ شده",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (onOpenFullInflationEstimator != null) {
                Button(
                    onClick = onOpenFullInflationEstimator,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.warning,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("intel_launch_inflation_studio_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "نمودار کامل، مقایسه سناریوها و جدول سال‌به‌سال",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
