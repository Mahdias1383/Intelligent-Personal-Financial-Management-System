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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.ConsolidatableDebtItem
import com.example.domain.DebtConsolidationEngine
import com.example.domain.LoanRefinancingComparisonEngine
import com.example.domain.RefinancingOfferEvaluation
import com.example.domain.RefinancingOfferSpec
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-Screen RTL **Loan Refinancing Comparison Calculator Modal**.
 *
 * Lets users select high-interest debts (or add external debts), tune up to two competing
 * lower-rate consolidation offers (APR, term, origination fee, early prepayment penalty),
 * visualize the cumulative cost & break-even crossover curve, and inspect side-by-side savings.
 */
@Composable
fun LoanRefinancingComparisonModal(
    baseDebts: List<ConsolidatableDebtItem>,
    initialOfferA: RefinancingOfferSpec,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val infoColor = ext.info
    val warningColor = ext.warning
    val dangerColor = ext.danger

    var customDebts by remember { mutableStateOf<List<ConsolidatableDebtItem>>(emptyList()) }
    var nextCustomId by remember { mutableLongStateOf(-900L) }
    val allDebts = remember(baseDebts, customDebts) {
        (baseDebts + customDebts).sortedByDescending { it.effectiveAnnualRatePercent }
    }

    var offerA by remember(initialOfferA) { mutableStateOf(initialOfferA) }
    var compareOfferB by remember { mutableStateOf(true) }
    var offerB by remember { mutableStateOf(LoanRefinancingComparisonEngine.DEFAULT_OFFER_B) }
    var editingOfferTab by remember { mutableStateOf("offer_a") }

    var selectedIds by remember(baseDebts) {
        mutableStateOf(
            DebtConsolidationEngine.recommendOptimalSubsetIds(
                allDebts = baseDebts,
                consolidationAnnualRatePercent = initialOfferA.annualRatePercent
            )
        )
    }

    var showAddDebtForm by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }
    var customMillionInput by remember { mutableStateOf("35") }
    var customAprInput by remember { mutableStateOf("30") }
    var customMonthsInput by remember { mutableStateOf("18") }

    val activeOffers = remember(offerA, offerB, compareOfferB) {
        if (compareOfferB) listOf(offerA, offerB) else listOf(offerA)
    }

    val report = remember(allDebts, selectedIds, activeOffers) {
        LoanRefinancingComparisonEngine.compareOffers(
            allDebts = allDebts,
            selectedDebtIds = selectedIds,
            offers = activeOffers
        )
    }

    val primaryEval = report.offerEvaluations.firstOrNull()
    val secondaryEval = report.offerEvaluations.getOrNull(1)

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
                    .testTag("loan_refinancing_comparison_modal"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Header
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
                                .testTag("refinance_modal_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن ماشین‌حساب بازتأمین مالی"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ماشین‌حساب مقایسه بازتأمین مالی وام",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "محاسبه دقیق صرفه‌جویی کل در تجمیع بدهی‌های پُرسود به وام کم‌بهره",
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
                            // 1. Verdict & Total Savings Hero Banner
                            item(key = "refinance_verdict_hero") {
                                val heroAccent = when {
                                    report.bestOffer != null -> positiveColor
                                    primaryEval != null && primaryEval.monthlyPaymentDeltaToman > 0L -> warningColor
                                    else -> dangerColor
                                }
                                TarazinoGlassCard(
                                    cornerRadius = 20.dp,
                                    accentBorderColor = heroAccent.copy(alpha = 0.45f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (report.bestOffer != null) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                                contentDescription = null,
                                                tint = heroAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = report.recommendationHeadlineFa,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = heroAccent
                                            )
                                        }
                                        Text(
                                            text = report.recommendationDetailFa,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // 2. Cumulative Cost & Break-Even Crossover Canvas Chart
                            if (primaryEval != null && primaryEval.cumulativeCurve.size > 1) {
                                item(key = "refinance_breakeven_chart") {
                                    RefinancingBreakEvenChartCard(
                                        primaryEval = primaryEval,
                                        secondaryEval = secondaryEval,
                                        statusQuoColor = warningColor,
                                        offerAColor = positiveColor,
                                        offerBColor = infoColor,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                }
                            }

                            // 3. Side-by-Side Comparison Matrix
                            if (primaryEval != null) {
                                item(key = "refinance_comparison_matrix") {
                                    RefinancingComparisonMatrixCard(
                                        currentWeightedApr = report.currentWeightedAnnualRatePercent,
                                        currentMonthly = report.currentCombinedMonthlyPaymentToman,
                                        currentInterest = report.currentTotalRemainingInterestToman,
                                        currentTotalCost = report.currentTotalRemainingCostToman,
                                        offerAEval = primaryEval,
                                        offerBEval = secondaryEval,
                                        bestOfferId = report.bestOffer?.spec?.id,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                }
                            }

                            // 4. Offer A / Offer B Interactive Controls
                            item(key = "refinance_offer_controls") {
                                val currentSpec = if (editingOfferTab == "offer_b" && compareOfferB) offerB else offerA
                                fun updateSpec(transform: (RefinancingOfferSpec) -> RefinancingOfferSpec) {
                                    if (editingOfferTab == "offer_b" && compareOfferB) {
                                        offerB = transform(offerB)
                                    } else {
                                        offerA = transform(offerA)
                                    }
                                }

                                TarazinoGlassCard(cornerRadius = 20.dp) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "تنظیم شرایط وام جایگزین",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "مقایسه دو پیشنهاد",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Switch(
                                                    checked = compareOfferB,
                                                    onCheckedChange = { enabled ->
                                                        compareOfferB = enabled
                                                        if (!enabled) editingOfferTab = "offer_a"
                                                    },
                                                    modifier = Modifier.testTag("refinance_toggle_offer_b_switch")
                                                )
                                            }
                                        }

                                        if (compareOfferB) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf(
                                                    "offer_a" to ("پیشنهاد الف (${PersianCurrencyEngine.toPersianDigits(offerA.annualRatePercent.toString())}٪)" to positiveColor),
                                                    "offer_b" to ("پیشنهاد ب (${PersianCurrencyEngine.toPersianDigits(offerB.annualRatePercent.toString())}٪)" to infoColor)
                                                ).forEach { (id, pair) ->
                                                    val (label, tint) = pair
                                                    val selected = editingOfferTab == id
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selected) tint.copy(alpha = 0.18f)
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                        border = BorderStroke(1.dp, if (selected) tint else ext.cardBorderTop),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .minimumInteractiveComponentSize()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable { editingOfferTab = id }
                                                            .testTag("refinance_tab_$id")
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp)
                                                        ) {
                                                            Text(
                                                                text = label,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                                color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Quick APR presets
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            listOf(
                                                4.0 to "قرض‌الحسنه ۴٪",
                                                12.0 to "وام ۱۲٪",
                                                15.0 to "وام ۱۵٪",
                                                18.0 to "بانکی ۱۸٪",
                                                23.0 to "تسهیلات ۲۳٪"
                                            ).forEach { (rate, label) ->
                                                val sel = abs(currentSpec.annualRatePercent - rate) < 0.25
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = if (sel) positiveColor else MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(1.dp, if (sel) positiveColor else ext.cardBorderTop),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .clickable { updateSpec { it.copy(annualRatePercent = rate) } }
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }

                                        RefinanceSliderItem(
                                            label = "نرخ سود سالانه وام جدید",
                                            valueLabel = "${PersianCurrencyEngine.toPersianDigits(currentSpec.annualRatePercent.toString())}٪",
                                            value = currentSpec.annualRatePercent.toFloat(),
                                            valueRange = 0f..40f,
                                            accent = positiveColor,
                                            onValueChange = { raw ->
                                                val rounded = (raw * 2f).roundToInt() / 2.0
                                                updateSpec { it.copy(annualRatePercent = rounded) }
                                            }
                                        )

                                        RefinanceSliderItem(
                                            label = "مدت بازپرداخت وام جدید",
                                            valueLabel = "${PersianCurrencyEngine.toPersianDigits(currentSpec.termMonths.toString())} ماه",
                                            value = currentSpec.termMonths.toFloat(),
                                            valueRange = 6f..60f,
                                            accent = infoColor,
                                            onValueChange = { raw ->
                                                updateSpec { it.copy(termMonths = raw.roundToInt().coerceIn(6, 60)) }
                                            }
                                        )

                                        RefinanceSliderItem(
                                            label = "کارمزد تشکیل پرونده / انتقال",
                                            valueLabel = "${PersianCurrencyEngine.toPersianDigits(currentSpec.originationFeePercent.toString())}٪",
                                            value = currentSpec.originationFeePercent.toFloat(),
                                            valueRange = 0f..8f,
                                            accent = warningColor,
                                            onValueChange = { raw ->
                                                val rounded = (raw * 2f).roundToInt() / 2.0
                                                updateSpec { it.copy(originationFeePercent = rounded) }
                                            }
                                        )

                                        RefinanceSliderItem(
                                            label = "جریمه تسویه زودهنگام بدهی‌های فعلی",
                                            valueLabel = "${PersianCurrencyEngine.toPersianDigits(currentSpec.earlyPrepaymentPenaltyPercent.toString())}٪",
                                            value = currentSpec.earlyPrepaymentPenaltyPercent.toFloat(),
                                            valueRange = 0f..5f,
                                            accent = dangerColor,
                                            onValueChange = { raw ->
                                                val rounded = (raw * 2f).roundToInt() / 2.0
                                                updateSpec { it.copy(earlyPrepaymentPenaltyPercent = rounded) }
                                            }
                                        )
                                    }
                                }
                            }

                            // 5. Selectable High-Interest Debts + Custom Debt Entry
                            item(key = "refinance_debt_selection_card") {
                                TarazinoGlassCard(cornerRadius = 20.dp) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "بدهی‌های انتخابی برای تجمیع (${PersianCurrencyEngine.toPersianDigits(selectedIds.size.toString())}/${PersianCurrencyEngine.toPersianDigits(allDebts.size.toString())})",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = positiveColor.copy(alpha = 0.14f),
                                                border = BorderStroke(0.8.dp, positiveColor.copy(alpha = 0.4f)),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        selectedIds = DebtConsolidationEngine.recommendOptimalSubsetIds(
                                                            allDebts = allDebts,
                                                            consolidationAnnualRatePercent = offerA.annualRatePercent
                                                        )
                                                    }
                                                    .testTag("refinance_smart_select_btn")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = positiveColor,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "انتخاب پُرسودها",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = positiveColor
                                                    )
                                                }
                                            }
                                        }

                                        allDebts.forEach { debt ->
                                            val checked = debt.id in selectedIds
                                            val isHighRate = debt.effectiveAnnualRatePercent > offerA.annualRatePercent
                                            Surface(
                                                shape = RoundedCornerShape(13.dp),
                                                color = if (checked) {
                                                    positiveColor.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                },
                                                border = BorderStroke(
                                                    0.85.dp,
                                                    if (checked) positiveColor.copy(alpha = 0.45f) else ext.cardBorderTop
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(13.dp))
                                                    .clickable {
                                                        selectedIds = if (checked) selectedIds - debt.id else selectedIds + debt.id
                                                    }
                                                    .testTag("refinance_debt_row_${debt.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = { isChecked ->
                                                            selectedIds = if (isChecked) selectedIds + debt.id else selectedIds - debt.id
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = positiveColor)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = debt.titleFa,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "مانده اصل: ${PersianCurrencyEngine.formatCompactAmount(debt.remainingPrincipalToman, currencyUnit, privacyMasked)} • ${PersianCurrencyEngine.toPersianDigits(debt.remainingMonths.toString())} ماه",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TarazinoStatusPill(
                                                        text = "نرخ ${PersianCurrencyEngine.toPersianDigits(debt.effectiveAnnualRatePercent.toString())}٪",
                                                        accentColor = if (isHighRate) dangerColor else positiveColor
                                                    )
                                                }
                                            }
                                        }

                                        // Quick-add custom external debt
                                        OutlinedButton(
                                            onClick = { showAddDebtForm = !showAddDebtForm },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("refinance_toggle_add_custom_debt_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AddCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (showAddDebtForm) "بستن فرم بدهی دستی" else "افزودن بدهی پُرسود دستی برای مقایسه",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (showAddDebtForm) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = customTitle,
                                                    onValueChange = { customTitle = it.take(36) },
                                                    label = { Text("عنوان بدهی (مثلاً کارت اعتباری)") },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = customMillionInput,
                                                        onValueChange = { customMillionInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                                                        label = { Text("مانده (میلیون)") },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = customAprInput,
                                                        onValueChange = { customAprInput = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                                                        label = { Text("نرخ سود ٪") },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = customMonthsInput,
                                                        onValueChange = { customMonthsInput = it.filter { c -> c.isDigit() }.take(3) },
                                                        label = { Text("ماه") },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(0.8f)
                                                    )
                                                }
                                                Button(
                                                    onClick = {
                                                        val million = customMillionInput.toDoubleOrNull() ?: 25.0
                                                        val apr = customAprInput.toDoubleOrNull() ?: 28.0
                                                        val months = customMonthsInput.toIntOrNull() ?: 18
                                                        val newDebt = LoanRefinancingComparisonEngine.createCustomHighInterestDebt(
                                                            id = nextCustomId,
                                                            titleFa = customTitle.ifBlank { "بدهی پُرسود ${PersianCurrencyEngine.toPersianDigits(apr.toString())}٪" },
                                                            remainingPrincipalToman = (million * 1_000_000.0).toLong(),
                                                            annualRatePercent = apr,
                                                            remainingMonths = months
                                                        )
                                                        nextCustomId -= 1L
                                                        customDebts = customDebts + newDebt
                                                        selectedIds = selectedIds + newDebt.id
                                                        customTitle = ""
                                                        showAddDebtForm = false
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("refinance_confirm_add_custom_debt_btn")
                                                ) {
                                                    Text("افزودن به شبیه‌سازی بازتأمین مالی", fontWeight = FontWeight.Bold)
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

@Composable
private fun RefinancingBreakEvenChartCard(
    primaryEval: RefinancingOfferEvaluation,
    secondaryEval: RefinancingOfferEvaluation?,
    statusQuoColor: Color,
    offerAColor: Color,
    offerBColor: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
    val curveA = primaryEval.cumulativeCurve
    val curveB = secondaryEval?.cumulativeCurve.orEmpty()
    val maxMonth = maxOf(curveA.lastOrNull()?.monthIndex ?: 1, curveB.lastOrNull()?.monthIndex ?: 1, 1)
    val maxOutflow = maxOf(
        curveA.maxOfOrNull { maxOf(it.statusQuoCumulativeOutflowToman, it.refinancedCumulativeOutflowToman) } ?: 1L,
        curveB.maxOfOrNull { it.refinancedCumulativeOutflowToman } ?: 1L,
        1L
    )

    TarazinoGlassCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "نمودار هزینه تجمعی و نقطه سربه‌سر",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
                primaryEval.breakEvenMonth?.let { bm ->
                    TarazinoStatusPill(
                        text = "سربه‌سر: ماه ${PersianCurrencyEngine.toPersianDigits(bm.toString())}",
                        accentColor = offerAColor
                    )
                }
            }

            // Legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                ChartLegendDot("وضعیت فعلی", statusQuoColor)
                ChartLegendDot("پیشنهاد الف", offerAColor)
                if (secondaryEval != null) {
                    ChartLegendDot("پیشنهاد ب", offerBColor)
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .testTag("refinance_breakeven_canvas")
            ) {
                val padLeft = 10.dp.toPx()
                val padRight = 10.dp.toPx()
                val padTop = 12.dp.toPx()
                val padBottom = 12.dp.toPx()
                val plotW = (size.width - padLeft - padRight).coerceAtLeast(10f)
                val plotH = (size.height - padTop - padBottom).coerceAtLeast(10f)

                fun xFor(month: Int): Float = padLeft + (month.toFloat() / maxMonth.toFloat()).coerceIn(0f, 1f) * plotW
                fun yFor(value: Long): Float = padTop + plotH * (1f - (value.toFloat() / maxOutflow.toFloat()).coerceIn(0f, 1f))

                // Horizontal grid lines
                for (i in 0..3) {
                    val y = padTop + (plotH * i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(padLeft, y),
                        end = Offset(padLeft + plotW, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Shaded area under Offer A curve
                val fillA = Path().apply {
                    curveA.forEachIndexed { idx, pt ->
                        val x = xFor(pt.monthIndex)
                        val y = yFor(pt.refinancedCumulativeOutflowToman)
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    lineTo(xFor(curveA.last().monthIndex), padTop + plotH)
                    lineTo(xFor(curveA.first().monthIndex), padTop + plotH)
                    close()
                }
                drawPath(
                    path = fillA,
                    brush = Brush.verticalGradient(
                        listOf(offerAColor.copy(alpha = 0.22f), offerAColor.copy(alpha = 0.02f)),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )

                // Status Quo dashed line
                val sqPath = Path().apply {
                    curveA.forEachIndexed { idx, pt ->
                        val x = xFor(pt.monthIndex)
                        val y = yFor(pt.statusQuoCumulativeOutflowToman)
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = sqPath,
                    color = statusQuoColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                )

                // Offer B line (if enabled)
                if (curveB.size > 1) {
                    val pathB = Path().apply {
                        curveB.forEachIndexed { idx, pt ->
                            val x = xFor(pt.monthIndex)
                            val y = yFor(pt.refinancedCumulativeOutflowToman)
                            if (idx == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        path = pathB,
                        color = offerBColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Offer A solid line
                val pathA = Path().apply {
                    curveA.forEachIndexed { idx, pt ->
                        val x = xFor(pt.monthIndex)
                        val y = yFor(pt.refinancedCumulativeOutflowToman)
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = pathA,
                    color = offerAColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Vertical break-even marker
                primaryEval.breakEvenMonth?.let { bm ->
                    val bx = xFor(bm)
                    val pt = curveA.firstOrNull { it.monthIndex == bm } ?: curveA.last()
                    val by = yFor(pt.refinancedCumulativeOutflowToman)
                    drawLine(
                        color = offerAColor.copy(alpha = 0.7f),
                        start = Offset(bx, padTop),
                        end = Offset(bx, padTop + plotH),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(bx, by))
                    drawCircle(color = offerAColor, radius = 4.dp.toPx(), center = Offset(bx, by))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ماه ۰ (کارمزد اولیه)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "سقف هزینه: ${PersianCurrencyEngine.formatCompactAmount(maxOutflow, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "ماه ${PersianCurrencyEngine.toPersianDigits(maxMonth.toString())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RefinancingComparisonMatrixCard(
    currentWeightedApr: Double,
    currentMonthly: Long,
    currentInterest: Long,
    currentTotalCost: Long,
    offerAEval: RefinancingOfferEvaluation,
    offerBEval: RefinancingOfferEvaluation?,
    bestOfferId: String?,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    TarazinoGlassCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "جدول مقایسه مستقیم سناریوها",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
            }

            // Column headers
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "شاخص",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.1f)
                )
                Text(
                    text = "وضعیت فعلی",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.warning,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (bestOfferId == offerAEval.spec.id) "پیشنهاد الف ★" else "پیشنهاد الف",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.positive,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                if (offerBEval != null) {
                    Text(
                        text = if (bestOfferId == offerBEval.spec.id) "پیشنهاد ب ★" else "پیشنهاد ب",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.info,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = ext.cardBorderTop)

            MatrixRow(
                label = "نرخ سود سالانه",
                currentVal = "${PersianCurrencyEngine.toPersianDigits(currentWeightedApr.toString())}٪",
                offerAVal = "${PersianCurrencyEngine.toPersianDigits(offerAEval.spec.annualRatePercent.toString())}٪",
                offerBVal = offerBEval?.let { "${PersianCurrencyEngine.toPersianDigits(it.spec.annualRatePercent.toString())}٪" }
            )
            MatrixRow(
                label = "قسط ماهانه",
                currentVal = PersianCurrencyEngine.formatCompactAmount(currentMonthly, currencyUnit, privacyMasked),
                offerAVal = PersianCurrencyEngine.formatCompactAmount(offerAEval.newMonthlyPaymentToman, currencyUnit, privacyMasked),
                offerBVal = offerBEval?.let { PersianCurrencyEngine.formatCompactAmount(it.newMonthlyPaymentToman, currencyUnit, privacyMasked) }
            )
            MatrixRow(
                label = "سود کل باقی‌مانده",
                currentVal = PersianCurrencyEngine.formatCompactAmount(currentInterest, currencyUnit, privacyMasked),
                offerAVal = PersianCurrencyEngine.formatCompactAmount(offerAEval.newTotalInterestToman, currencyUnit, privacyMasked),
                offerBVal = offerBEval?.let { PersianCurrencyEngine.formatCompactAmount(it.newTotalInterestToman, currencyUnit, privacyMasked) }
            )
            MatrixRow(
                label = "کارمزد و جریمه",
                currentVal = "۰",
                offerAVal = PersianCurrencyEngine.formatCompactAmount(offerAEval.totalUpfrontFeesToman, currencyUnit, privacyMasked),
                offerBVal = offerBEval?.let { PersianCurrencyEngine.formatCompactAmount(it.totalUpfrontFeesToman, currencyUnit, privacyMasked) }
            )
            MatrixRow(
                label = "کل پرداختی نهایی",
                currentVal = PersianCurrencyEngine.formatCompactAmount(currentTotalCost, currencyUnit, privacyMasked),
                offerAVal = PersianCurrencyEngine.formatCompactAmount(offerAEval.newTotalCostToman, currencyUnit, privacyMasked),
                offerBVal = offerBEval?.let { PersianCurrencyEngine.formatCompactAmount(it.newTotalCostToman, currencyUnit, privacyMasked) }
            )
            MatrixRow(
                label = "صرفه‌جویی خالص",
                currentVal = "—",
                offerAVal = formatSignedCompact(offerAEval.netTotalSavingsToman, currencyUnit, privacyMasked),
                offerBVal = offerBEval?.let { formatSignedCompact(it.netTotalSavingsToman, currencyUnit, privacyMasked) },
                highlightA = if (offerAEval.netTotalSavingsToman >= 0L) ext.positive else ext.danger,
                highlightB = offerBEval?.let { if (it.netTotalSavingsToman >= 0L) ext.positive else ext.danger }
            )
            MatrixRow(
                label = "تاریخ تسویه",
                currentVal = "—",
                offerAVal = offerAEval.debtFreeMonthLabelFa,
                offerBVal = offerBEval?.debtFreeMonthLabelFa
            )
        }
    }
}

@Composable
private fun MatrixRow(
    label: String,
    currentVal: String,
    offerAVal: String,
    offerBVal: String?,
    highlightA: Color? = null,
    highlightB: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = currentVal,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = offerAVal,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = highlightA ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (offerBVal != null) {
            Text(
                text = offerBVal,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = highlightB ?: MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RefinanceSliderItem(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatSignedCompact(
    amountToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
): String {
    if (privacyMasked) return "•••"
    val absStr = PersianCurrencyEngine.formatCompactAmount(abs(amountToman), currencyUnit, false)
    return when {
        amountToman > 0L -> "+$absStr"
        amountToman < 0L -> "-$absStr"
        else -> "۰"
    }
}
