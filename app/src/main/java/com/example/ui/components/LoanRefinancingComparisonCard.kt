package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.DebtConsolidationEngine
import com.example.domain.LoanRefinancingComparisonEngine
import com.example.domain.RefinancingOfferSpec
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs

/**
 * Interactive Dashboard & Intelligence summary card for the **Loan Refinancing Comparison Calculator**.
 *
 * Computes total savings, interest reduction, monthly cashflow relief, and break-even month when
 * consolidating high-interest debts into a lower-rate loan, with 1-tap rate/term presets and a
 * launcher into [LoanRefinancingComparisonModal].
 */
@Composable
fun LoanRefinancingComparisonCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val warningColor = ext.warning
    val dangerColor = ext.danger

    val baseDebts = remember(obligations, installments, counterparties) {
        val live = DebtConsolidationEngine.extractConsolidatableDebts(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties
        )
        if (live.isNotEmpty()) live else DebtConsolidationEngine.sampleScenarioDebts()
    }

    var targetRatePct by remember { mutableDoubleStateOf(14.0) }
    var targetTermMonths by remember { mutableIntStateOf(24) }
    var showFullModal by remember { mutableStateOf(false) }

    val offerSpec = remember(targetRatePct, targetTermMonths) {
        RefinancingOfferSpec(
            id = "offer_a",
            labelFa = "وام جایگزین ${PersianCurrencyEngine.toPersianDigits(targetRatePct.toString())}٪",
            annualRatePercent = targetRatePct,
            termMonths = targetTermMonths,
            originationFeePercent = 1.5
        )
    }

    val optimalIds = remember(baseDebts, targetRatePct) {
        DebtConsolidationEngine.recommendOptimalSubsetIds(
            allDebts = baseDebts,
            consolidationAnnualRatePercent = targetRatePct
        )
    }

    val report = remember(baseDebts, optimalIds, offerSpec) {
        LoanRefinancingComparisonEngine.compareOffers(
            allDebts = baseDebts,
            selectedDebtIds = optimalIds,
            offers = listOf(offerSpec)
        )
    }

    val eval = report.offerEvaluations.firstOrNull()
    val isPositiveSavings = (eval?.netTotalSavingsToman ?: 0L) > 0L
    val accentColor = if (isPositiveSavings) positiveColor else warningColor

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = accentColor.copy(alpha = 0.42f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("loan_refinancing_comparison_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "ماشین‌حساب بازتأمین مالی و تجمیع وام",
                subtitle = "محاسبه صرفه‌جویی کل در تبدیل بدهی‌های پُرسود به وام کم‌بهره",
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                accentColor = accentColor,
                trailing = {
                    TarazinoStatusPill(
                        text = "${PersianCurrencyEngine.toPersianDigits(report.currentWeightedAnnualRatePercent.toString())}٪ ← ${PersianCurrencyEngine.toPersianDigits(targetRatePct.toString())}٪",
                        accentColor = accentColor
                    )
                }
            )

            // 1-Tap Refinancing Rate Presets
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("refinance_card_rate_presets")
            ) {
                listOf(
                    Triple(4.0, 24, "قرض‌الحسنه ۴٪"),
                    Triple(14.0, 24, "وام ۱۴٪ / ۲۴ ماه"),
                    Triple(18.0, 36, "وام ۱۸٪ / ۳۶ ماه"),
                    Triple(23.0, 36, "تسهیلات ۲۳٪")
                ).forEach { (rate, term, label) ->
                    val selected = abs(targetRatePct - rate) < 0.25 && targetTermMonths == term
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) accentColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (selected) accentColor else ext.cardBorderTop),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                targetRatePct = rate
                                targetTermMonths = term
                            }
                            .testTag("refinance_card_preset_${rate.toInt()}_$term")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (eval != null) {
                // Hero Savings & Monthly Relief KPIs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RefinanceKpiBox(
                        label = if (eval.netTotalSavingsToman >= 0L) "صرفه‌جویی خالص کل" else "اختلاف هزینه کل",
                        value = PersianCurrencyEngine.formatCompactAmount(
                            abs(eval.netTotalSavingsToman),
                            currencyUnit,
                            privacyMasked
                        ),
                        accent = if (eval.netTotalSavingsToman >= 0L) positiveColor else dangerColor,
                        modifier = Modifier.weight(1f)
                    )
                    RefinanceKpiBox(
                        label = if (eval.monthlyPaymentDeltaToman >= 0L) "کاهش قسط ماهانه" else "افزایش قسط ماهانه",
                        value = PersianCurrencyEngine.formatCompactAmount(
                            abs(eval.monthlyPaymentDeltaToman),
                            currencyUnit,
                            privacyMasked
                        ),
                        accent = if (eval.monthlyPaymentDeltaToman >= 0L) ext.info else warningColor,
                        modifier = Modifier.weight(1f)
                    )
                    RefinanceKpiBox(
                        label = "نقطه سربه‌سر",
                        value = eval.breakEvenMonth?.let { "ماه ${PersianCurrencyEngine.toPersianDigits(it.toString())}" } ?: "—",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                // Inline Before vs After Total Cost Bar
                val maxCost = maxOf(report.currentTotalRemainingCostToman, eval.newTotalCostToman, 1L)
                val beforeRatio = (report.currentTotalRemainingCostToman.toFloat() / maxCost.toFloat()).coerceIn(0.05f, 1f)
                val afterRatio = (eval.newTotalCostToman.toFloat() / maxCost.toFloat()).coerceIn(0.05f, 1f)
                val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CostBarRow(
                        label = "هزینه کل بدهی‌های فعلی (${PersianCurrencyEngine.toPersianDigits(report.selectedDebts.size.toString())} مورد)",
                        amount = PersianCurrencyEngine.formatCompactAmount(report.currentTotalRemainingCostToman, currencyUnit, privacyMasked),
                        fraction = beforeRatio,
                        barColor = warningColor,
                        trackColor = trackColor
                    )
                    CostBarRow(
                        label = "کل پرداختی وام جایگزین (با کارمزد)",
                        amount = PersianCurrencyEngine.formatCompactAmount(eval.newTotalCostToman, currencyUnit, privacyMasked),
                        fraction = afterRatio,
                        barColor = accentColor,
                        trackColor = trackColor
                    )
                }
            }

            Button(
                onClick = { showFullModal = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_refinancing_comparison_modal_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "مقایسه‌گر کامل بازتأمین مالی و نمودار سربه‌سر",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showFullModal) {
        LoanRefinancingComparisonModal(
            baseDebts = baseDebts,
            initialOfferA = offerSpec,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { showFullModal = false }
        )
    }
}

@Composable
private fun RefinanceKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.09f),
        border = BorderStroke(0.85.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CostBarRow(
    label: String,
    amount: String,
    fraction: Float,
    barColor: Color,
    trackColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = barColor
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
                color = barColor,
                topLeft = Offset.Zero,
                size = Size(size.width * fraction, size.height),
                cornerRadius = CornerRadius(r, r)
            )
        }
    }
}
