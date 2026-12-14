package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.DebtPayoffStrategy
import com.example.domain.DebtStrategyChartDataset
import com.example.domain.DebtStrategyComparisonReport
import com.example.domain.SingleDebtExtraPaymentEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToLong

/**
 * Full-Screen Debt Snowball vs. Debt Avalanche Visual Comparison Studio.
 *
 * Allows users to inspect Total Interest Paid, Time to Debt-Free, and exact per-loan payoff
 * sequence side by side across Minimum-Only, Snowball, and Avalanche strategies.
 */
@Composable
fun DebtSnowballVsAvalancheStudioModal(
    report: DebtStrategyComparisonReport,
    dataset: DebtStrategyChartDataset,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    extraBudgetToman: Long? = null,
    onChangeExtraBudget: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val avalancheColor = ext.positive
    val snowballColor = ext.info
    val baselineColor = ext.warning
    var orderTab by remember { mutableStateOf(DebtPayoffStrategy.AVALANCHE) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("snowball_vs_avalanche_studio_modal"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("snowball_studio_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "بستن استودیوی مقایسه"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "استودیوی مقایسه گلوله برفی و بهمن",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "تحلیل تأثیر هر استراتژی بر سود کل و زمان رسیدن به آزادی از بدهی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 700.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // 1. Live Extra Monthly Payment Control
                            if (extraBudgetToman != null && onChangeExtraBudget != null) {
                                item(key = "studio_extra_budget_control") {
                                    val sliderMax = remember(report.totalMinimumPaymentToman) {
                                        maxOf(report.totalMinimumPaymentToman * 2L, 15_000_000L).coerceAtMost(100_000_000L)
                                    }
                                    TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "بودجه پرداخت اضافه ماهانه:",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = "+" + PersianCurrencyEngine.formatAmount(extraBudgetToman, currencyUnit, privacyMasked),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = avalancheColor
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    0L to "بدون مازاد",
                                                    2_000_000L to "+۲ م",
                                                    5_000_000L to "+۵ م",
                                                    10_000_000L to "+۱۰ م",
                                                    20_000_000L to "+۲۰ م"
                                                ).forEach { (presetAmt, labelFa) ->
                                                    val isSelected = extraBudgetToman == presetAmt
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (isSelected) avalancheColor.copy(alpha = 0.18f)
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isSelected) avalancheColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                                        ),
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable { onChangeExtraBudget(presetAmt) }
                                                    ) {
                                                        Text(
                                                            text = labelFa,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) avalancheColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Slider(
                                                value = extraBudgetToman.toFloat().coerceIn(0f, sliderMax.toFloat()),
                                                onValueChange = { raw ->
                                                    val snapped = ((raw / 250_000f).roundToLong() * 250_000L).coerceAtLeast(0L)
                                                    onChangeExtraBudget(snapped)
                                                },
                                                valueRange = 0f..sliderMax.toFloat(),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = avalancheColor,
                                                    activeTrackColor = avalancheColor
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Direct Strategy Comparison Bars (Total Interest Paid & Time to Debt-Free)
                            item(key = "studio_impact_matrix") {
                                TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CompareArrows,
                                                contentDescription = null,
                                                tint = avalancheColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "مقایسه جامع سود کل و مدت زمان تسویه",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }

                                        val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                                        dataset.impactBars.forEach { metric ->
                                            val tint = when (metric.id) {
                                                "avalanche" -> avalancheColor
                                                "snowball" -> snowballColor
                                                else -> baselineColor
                                            }
                                            val intText = PersianCurrencyEngine.formatAmount(
                                                metric.totalInterestToman,
                                                currencyUnit,
                                                privacyMasked
                                            )
                                            val durText = SingleDebtExtraPaymentEngine.formatDurationFa(metric.monthsToDebtFree)

                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = tint.copy(alpha = 0.08f),
                                                border = BorderStroke(0.75.dp, tint.copy(alpha = 0.28f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = metric.labelFa,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = tint
                                                        )
                                                        Text(
                                                            text = "$durText • ${metric.debtFreeMonthLabelFa}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                                        )
                                                    }

                                                    // Interest horizontal bar
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = "کل سود پرداختی",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = intText,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = tint
                                                        )
                                                    }
                                                    Canvas(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(8.dp)
                                                    ) {
                                                        val r = size.height / 2f
                                                        drawRoundRect(
                                                            color = trackColor,
                                                            topLeft = Offset.Zero,
                                                            size = size,
                                                            cornerRadius = CornerRadius(r, r)
                                                        )
                                                        drawRoundRect(
                                                            color = tint,
                                                            topLeft = Offset.Zero,
                                                            size = Size(
                                                                size.width * metric.interestBarFraction.coerceIn(0.04f, 1f),
                                                                size.height
                                                            ),
                                                            cornerRadius = CornerRadius(r, r)
                                                        )
                                                    }

                                                    if (metric.interestSavedVsMinimumToman > 0L || metric.monthsSavedVsMinimum > 0) {
                                                        val savedStr = PersianCurrencyEngine.formatAmount(
                                                            metric.interestSavedVsMinimumToman,
                                                            currencyUnit,
                                                            privacyMasked
                                                        )
                                                        val monthsSavedFa = PersianCurrencyEngine.toPersianDigits(
                                                            metric.monthsSavedVsMinimum.toString()
                                                        )
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Savings,
                                                                    contentDescription = null,
                                                                    tint = tint,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                                Text(
                                                                    text = "صرفه‌جویی سود: $savedStr",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                                    color = tint,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Schedule,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                                Text(
                                                                    text = "$monthsSavedFa ماه سریع‌تر",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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

                            // 3. Loan-by-Loan Payoff Order Comparison (Avalanche vs. Snowball Toggle)
                            item(key = "studio_payoff_order_section") {
                                val activeProjection = if (orderTab == DebtPayoffStrategy.AVALANCHE) {
                                    report.avalanche
                                } else {
                                    report.snowball
                                }
                                val activeTint = if (orderTab == DebtPayoffStrategy.AVALANCHE) avalancheColor else snowballColor

                                TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "ترتیب تسویه تک‌به‌تک وام‌ها در هر روش",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                DebtPayoffStrategy.AVALANCHE to "ترتیب روش بهمن (بیشترین سود)",
                                                DebtPayoffStrategy.SNOWBALL to "ترتیب گلوله برفی (کمترین مانده)"
                                            ).forEach { (strat, label) ->
                                                val selected = orderTab == strat
                                                val tint = if (strat == DebtPayoffStrategy.AVALANCHE) avalancheColor else snowballColor
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selected) tint.copy(alpha = 0.18f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { orderTab = strat }
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                                    )
                                                }
                                            }
                                        }

                                        activeProjection.milestones.forEach { step ->
                                            val aprFa = PersianCurrencyEngine.toPersianDigits("${step.debt.annualInterestRatePercent}٪")
                                            val balFa = PersianCurrencyEngine.formatCompactAmount(
                                                step.debt.balanceToman,
                                                currencyUnit,
                                                privacyMasked
                                            )
                                            val intFa = PersianCurrencyEngine.formatCompactAmount(
                                                step.totalInterestPaidToman,
                                                currencyUnit,
                                                privacyMasked
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                                                border = BorderStroke(0.75.dp, activeTint.copy(alpha = 0.24f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(activeTint),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = PersianCurrencyEngine.toPersianDigits(step.rank.toString()),
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = Color.White
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = step.debt.name,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "مانده: $balFa • نرخ: $aprFa • سود این وام: $intFa",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TarazinoStatusPill(
                                                        text = "ماه ${PersianCurrencyEngine.toPersianDigits(step.payoffMonthIndex.toString())}",
                                                        accentColor = activeTint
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
            }
        }
    }
}
