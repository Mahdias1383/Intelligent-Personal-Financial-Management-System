package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.PayoffScenarioSnapshot
import com.example.domain.PayoffSimulatorStrategy
import com.example.domain.SimulatableDebtItem
import com.example.domain.VisualDebtPayoffSimulatorEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToLong

private val SIMULATOR_PRESET_EXTRAS = listOf(
    0L to "۰ تومان",
    1_000_000L to "+۱ میلیون",
    3_000_000L to "+۳ میلیون",
    5_000_000L to "+۵ میلیون",
    10_000_000L to "+۱۰ میلیون",
    20_000_000L to "+۲۰ میلیون"
)

private val SAMPLE_SANDBOX_DEBTS = listOf(
    SimulatableDebtItem(
        id = -1L,
        title = "وام بانکی (نمونه شبیه‌ساز)",
        balanceToman = 90_000_000L,
        annualInterestRatePercent = 23.0,
        minimumMonthlyPaymentToman = 4_200_000L
    ),
    SimulatableDebtItem(
        id = -2L,
        title = "خرید اقساطی کالا (نمونه)",
        balanceToman = 30_000_000L,
        annualInterestRatePercent = 18.0,
        minimumMonthlyPaymentToman = 2_600_000L
    )
)

/**
 * Interactive Visual Debt Payoff Simulator Card allowing users to model recurring
 * extra monthly payments, one-time lump-sum boosts, Avalanche vs. Snowball strategy,
 * and freed-payment rollover while previewing live accelerated payoff curves and
 * per-debt Gantt payoff timelines.
 */
@Composable
fun VisualDebtPayoffSimulatorCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    extraMonthlyPaymentToman: Long,
    onExtraMonthlyPaymentChange: (Long) -> Unit,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val liveDebts = remember(obligations, installments) {
        VisualDebtPayoffSimulatorEngine.extractActiveDebts(obligations, installments)
    }
    val activeDebts = if (liveDebts.isNotEmpty()) liveDebts else SAMPLE_SANDBOX_DEBTS
    val isSandboxSample = liveDebts.isEmpty()

    var strategy by remember { mutableStateOf(PayoffSimulatorStrategy.AVALANCHE) }
    var rolloverEnabled by remember { mutableStateOf(true) }
    var oneTimeLumpSumToman by remember { mutableLongStateOf(0L) }
    var showLumpSumSlider by remember { mutableStateOf(false) }

    val maxLumpSum = remember(activeDebts) {
        activeDebts.sumOf { it.balanceToman }.coerceAtMost(100_000_000L).coerceAtLeast(0L)
    }
    val clampedLumpSum = oneTimeLumpSumToman.coerceIn(0L, maxLumpSum)

    val result = remember(
        activeDebts,
        extraMonthlyPaymentToman,
        clampedLumpSum,
        strategy,
        rolloverEnabled
    ) {
        VisualDebtPayoffSimulatorEngine.simulate(
            debts = activeDebts,
            extraMonthlyPaymentToman = extraMonthlyPaymentToman,
            oneTimeLumpSumToman = clampedLumpSum,
            strategy = strategy,
            rolloverFreedPayments = rolloverEnabled
        )
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = ext.positive,
        modifier = modifier
            .fillMaxWidth()
            .testTag("visual_debt_payoff_simulator_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header
            TarazinoSectionHeader(
                title = "شبیه‌ساز تصویری تسویه زودهنگام بدهی‌ها",
                subtitle = if (isSandboxSample) {
                    "حالت آزمایشی نمونه (با ثبت اولین بدهی، به داده‌های واقعی شما متصل می‌شود)"
                } else {
                    "مدل‌سازی پرداخت مازاد ماهانه و پیش‌نمایش تایم‌لاین تسویه ${PersianCurrencyEngine.toPersianDigits(activeDebts.size.toString())} بدهی فعال"
                },
                icon = Icons.Filled.RocketLaunch,
                accentColor = ext.positive,
                trailing = {
                    TarazinoStatusPill(
                        text = if (result.monthsSaved > 0) {
                            "${PersianCurrencyEngine.toPersianDigits(result.timeSavedPercent.toString())}٪ سریع‌تر"
                        } else {
                            "مسیر پایه"
                        },
                        accentColor = if (result.monthsSaved > 0) ext.positive else MaterialTheme.colorScheme.secondary
                    )
                }
            )

            // 2. Strategy Selector (Avalanche vs. Snowball)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PayoffSimulatorStrategy.entries.forEach { strat ->
                    val selected = strategy == strat
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            ext.positive.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) ext.positive else ext.cardBorderTop.copy(alpha = 0.42f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { strategy = strat }
                            .testTag("payoff_sim_strategy_${strat.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strat.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) ext.positive else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strat.subtitleFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Hero Accelerated Payoff Timeline Shift Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ext.positive.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            )
                        )
                    )
                    .padding(14.dp)
                    .testTag("payoff_sim_hero_timeline_banner")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "آزادی با مسیر عادی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = result.baselineDebtFreeLabelFa,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(result.baselineTotalMonths.toString())} ماه",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(20.dp)
                            )
                            if (result.monthsSaved > 0) {
                                Text(
                                    text = "-${PersianCurrencyEngine.toPersianDigits(result.monthsSaved.toString())} ماه",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = ext.positive
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "آزادی شتاب‌یافته",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = result.acceleratedDebtFreeLabelFa,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = ext.positive,
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(result.acceleratedTotalMonths.toString())} ماه",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SimulatorKpiPill(
                            label = "صرفه‌جویی سود",
                            value = PersianCurrencyEngine.formatCompactAmount(
                                result.totalInterestSavedToman,
                                currencyUnit,
                                privacyMasked
                            ),
                            accent = ext.positive,
                            modifier = Modifier.weight(1f)
                        )
                        SimulatorKpiPill(
                            label = "کل پرداخت ماهانه",
                            value = PersianCurrencyEngine.formatCompactAmount(
                                result.newTotalMonthlyOutflowToman,
                                currencyUnit,
                                privacyMasked
                            ),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Extra Monthly Payment Slider + Precision +/- Controls + Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "پرداخت مازاد ماهانه",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "تخصیص خودکار به هدف اولویت‌دار در هر ماه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                onExtraMonthlyPaymentChange((extraMonthlyPaymentToman - 500_000L).coerceAtLeast(0L))
                            },
                            enabled = extraMonthlyPaymentToman > 0L,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("payoff_sim_extra_minus_btn")
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "کاهش پرداخت مازاد")
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.positive.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = PersianCurrencyEngine.formatCompactAmount(
                                    extraMonthlyPaymentToman,
                                    currencyUnit,
                                    privacyMasked
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = ext.positive,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                onExtraMonthlyPaymentChange((extraMonthlyPaymentToman + 500_000L).coerceAtMost(30_000_000L))
                            },
                            enabled = extraMonthlyPaymentToman < 30_000_000L,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("payoff_sim_extra_plus_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "افزایش پرداخت مازاد")
                        }
                    }
                }

                Slider(
                    value = extraMonthlyPaymentToman.coerceIn(0L, 30_000_000L).toFloat(),
                    onValueChange = { raw ->
                        val stepped = ((raw / 500_000f).roundToLong() * 500_000L).coerceIn(0L, 30_000_000L)
                        if (stepped != extraMonthlyPaymentToman) {
                            onExtraMonthlyPaymentChange(stepped)
                        }
                    },
                    valueRange = 0f..30_000_000f,
                    colors = SliderDefaults.colors(
                        thumbColor = ext.positive,
                        activeTrackColor = ext.positive
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payoff_sim_extra_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SIMULATOR_PRESET_EXTRAS.forEach { (amount, label) ->
                        val selected = extraMonthlyPaymentToman == amount
                        FilterChip(
                            selected = selected,
                            onClick = { onExtraMonthlyPaymentChange(amount) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                                selectedLabelColor = ext.positive
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("payoff_sim_preset_$amount")
                        )
                    }
                }
            }

            // 5. Rollover Switch + Optional Lump-Sum Boost Control
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "انتقال خودکار قسط بدهی‌های تسویه‌شده",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "پس از تسویه هر بدهی، قسط آن روی بدهی بعدی متمرکز شود",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = rolloverEnabled,
                            onCheckedChange = { rolloverEnabled = it },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("payoff_sim_rollover_switch")
                        )
                    }

                    if (maxLumpSum >= 1_000_000L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showLumpSumSlider = !showLumpSumSlider }
                                .padding(vertical = 4.dp)
                                .testTag("payoff_sim_lumpsum_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "پرداخت یکجای کمکی (پاداش / پس‌انداز)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (clampedLumpSum > 0L) {
                                    PersianCurrencyEngine.formatCompactAmount(clampedLumpSum, currencyUnit, privacyMasked)
                                } else if (showLumpSumSlider) {
                                    "بستن"
                                } else {
                                    "افزودن +"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (showLumpSumSlider || clampedLumpSum > 0L) {
                            Slider(
                                value = clampedLumpSum.toFloat(),
                                onValueChange = { raw ->
                                    oneTimeLumpSumToman = ((raw / 1_000_000f).roundToLong() * 1_000_000L)
                                        .coerceIn(0L, maxLumpSum)
                                },
                                valueRange = 0f..maxLumpSum.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payoff_sim_lumpsum_slider")
                            )
                        }
                    }
                }
            }

            // 6. Interactive Dual-Curve Trajectory Canvas
            VisualDebtPayoffTimelineChart(
                result = result,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )

            // 7. Per-Debt Visual Accelerated Gantt Timeline Bars
            DebtPayoffGanttTimelineSection(
                milestones = result.debtMilestones,
                baselineMaxMonths = result.baselineTotalMonths,
                currencyUnit = currencyUnit,
                privacyMasked = privacyMasked
            )

            // 8. Instant Tap-to-Apply Scenario Comparison Strip
            if (result.quickScenarios.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "مقایسه سریع سناریوهای پرداخت مازاد (برای اعمال لمس کنید)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.quickScenarios.forEach { snap ->
                            ScenarioQuickCard(
                                snapshot = snap,
                                isSelected = extraMonthlyPaymentToman == snap.extraMonthlyToman,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onClick = { onExtraMonthlyPaymentChange(snap.extraMonthlyToman) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatorKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScenarioQuickCard(
    snapshot: PayoffScenarioSnapshot,
    isSelected: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            ext.positive.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isSelected) 1.4.dp else 0.8.dp,
            color = if (isSelected) ext.positive else ext.cardBorderTop.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("payoff_sim_scenario_${snapshot.extraMonthlyToman}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "+${PersianCurrencyEngine.formatCompactAmount(snapshot.extraMonthlyToman, currencyUnit, privacyMasked)}/ماه",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isSelected) ext.positive else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (snapshot.monthsSaved > 0) {
                    "${PersianCurrencyEngine.toPersianDigits(snapshot.monthsSaved.toString())} ماه زودتر"
                } else {
                    "بدون تغییر ماه"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ext.positive
            )
            Text(
                text = snapshot.freedomDateLabelFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
