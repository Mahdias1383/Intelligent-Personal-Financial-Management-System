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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.EntityCategory
import com.example.data.ObligationEntity
import com.example.domain.AiPayoffOptimizationGoal
import com.example.domain.DebtPayoffStrategyComparison
import com.example.domain.SmartDebtPayoffSnapshot
import com.example.ui.AiPayoffFollowUpUiState
import com.example.ui.AiPayoffRecommendationUiState
import com.example.ui.theme.LocalTarazinoColors

private val SUGGESTED_PAYOFF_QUESTIONS_FA = listOf(
    "اگر ۱۰ میلیون پاداش بگیرم روی کدام وام بریزم؟",
    "چرا روش بهمن سود کمتری نسبت به گلوله‌برفی دارد؟",
    "اگر بودجه اضافه‌ام نصف شود، کدام وام اولویت دارد؟"
)

/**
 * Full-Screen AI Debt Payoff Recommendation Studio Modal.
 *
 * Displays exact interest-cost comparison bars, AI-ranked loan payoff sequence,
 * monthly execution checklist, and live streaming Firebase AI Logic strategy Q&A.
 */
@Composable
fun AiSmartDebtPayoffModal(
    snapshot: SmartDebtPayoffSnapshot,
    obligations: List<ObligationEntity>,
    selectedGoal: AiPayoffOptimizationGoal,
    recommendationState: AiPayoffRecommendationUiState,
    followUpState: AiPayoffFollowUpUiState,
    extraBudgetToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onChangeExtraBudget: (Long) -> Unit,
    onSelectGoal: (AiPayoffOptimizationGoal) -> Unit,
    onRequestRecommendation: (forceRefresh: Boolean) -> Unit,
    onAskFollowUp: (String) -> Unit,
    onOpenObligationInTree: ((ObligationEntity, EntityCategory?) -> Unit)? = null,
    onShowToast: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    var questionInput by remember { mutableStateOf("") }
    val obligationById = remember(obligations) { obligations.associateBy { it.id } }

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
                    .testTag("ai_smart_payoff_studio_modal"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_payoff_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن استودیوی اولویت‌بندی هوشمند"
                                )
                            }
                            Column {
                                Text(
                                    text = "استودیوی هوشمند تسویه بدهی (AI)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "میانگین وزنی نرخ سود: ${PersianCurrencyEngine.toPersianDigits("${snapshot.weightedAverageAprPercent}٪")} • ${PersianCurrencyEngine.toPersianDigits(snapshot.activeLoans.size.toString())} وام فعال",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { onRequestRecommendation(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_payoff_modal_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "تحلیل مجدد با هوش مصنوعی",
                                tint = primaryColor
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
                                .widthIn(max = 680.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // 1. Extra Monthly Budget Input & Optimization Objective
                            item(key = "payoff_modal_controls") {
                                TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MoneyInputField(
                                            labelFa = "بودجه پرداخت اضافه ماهانه (تومان)",
                                            amountToman = extraBudgetToman,
                                            onAmountChange = onChangeExtraBudget,
                                            currencyUnit = currencyUnit,
                                            modifier = Modifier.fillMaxWidth(),
                                            testTagName = "ai_payoff_modal_extra_input"
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            AiPayoffOptimizationGoal.entries.forEach { goal ->
                                                val selected = selectedGoal == goal
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) primaryColor.copy(alpha = 0.18f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (selected) primaryColor
                                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                                    ),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .clickable { onSelectGoal(goal) }
                                                ) {
                                                    Text(
                                                        text = goal.labelFa,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) primaryColor
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Button(
                                            onClick = { onRequestRecommendation(false) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("ai_payoff_modal_analyze_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "دریافت تحلیل و اولویت‌بندی هوشمند AI",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Visual Interest Cost Comparison Bar Chart (Minimum vs Snowball vs Interest-Minimizer)
                            item(key = "payoff_modal_interest_chart") {
                                InterestCostComparisonChartCard(
                                    comparison = snapshot.comparison,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            }

                            // 3. Structured AI Recommendation Output
                            item(key = "payoff_modal_ai_verdict") {
                                when (recommendationState) {
                                    is AiPayoffRecommendationUiState.Idle -> {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Psychology,
                                                    contentDescription = null,
                                                    tint = primaryColor
                                                )
                                                Text(
                                                    text = "دکمه «دریافت تحلیل هوشمند AI» را لمس کنید تا نقشه اختصاصی حذف سود، دلایل اولویت‌بندی و چک‌لیست ماهانه شما تولید شود.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    is AiPayoffRecommendationUiState.Loading -> {
                                        TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.padding(18.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(26.dp),
                                                    strokeWidth = 2.8.dp
                                                )
                                                Column {
                                                    Text(
                                                        text = "هوش مصنوعی در حال بررسی سبد وام‌های شماست...",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                    )
                                                    Text(
                                                        text = "مقایسه نرخ سود مؤثر، جریمه معوقه و صرفه‌جویی کل سود",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    is AiPayoffRecommendationUiState.Error -> {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = ext.danger.copy(alpha = 0.11f),
                                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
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
                                                        imageVector = Icons.Default.ErrorOutline,
                                                        contentDescription = null,
                                                        tint = ext.danger
                                                    )
                                                    Text(
                                                        text = recommendationState.messageFa,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { onRequestRecommendation(true) },
                                                    modifier = Modifier.align(Alignment.End)
                                                ) {
                                                    Text("تلاش مجدد")
                                                }
                                            }
                                        }
                                    }

                                    is AiPayoffRecommendationUiState.Success -> {
                                        val rec = recommendationState.recommendation
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TarazinoGlassCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                accentBorderColor = ext.positive.copy(alpha = 0.45f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TarazinoStatusPill(
                                                            text = rec.strategyNameFa,
                                                            accentColor = ext.positive
                                                        )
                                                        Text(
                                                            text = "${PersianCurrencyEngine.toPersianDigits(rec.generatedDateJalali)} • ${rec.generatedTimeDisplay}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }

                                                    Text(
                                                        text = "وام اول پیشنهادی: ${rec.recommendedFirstLoanTitleFa}",
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )

                                                    Text(
                                                        text = rec.headlineVerdictFa,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                                    )

                                                    Text(
                                                        text = rec.whyThisLoanFirstFa,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )

                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = ext.positive.copy(alpha = 0.12f),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = rec.interestSavingsExplanationFa,
                                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                            color = ext.positive,
                                                            modifier = Modifier.padding(10.dp)
                                                        )
                                                    }

                                                    val targetOb = obligationById[rec.recommendedFirstLoanId]
                                                    if (targetOb != null && onOpenObligationInTree != null) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                onDismiss()
                                                                onOpenObligationInTree(targetOb, null)
                                                            },
                                                            shape = RoundedCornerShape(14.dp),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(46.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.OpenInNew,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("باز کردن پرونده «${targetOb.title}» برای پرداخت")
                                                        }
                                                    }
                                                }
                                            }

                                            // Ranked Loan Sequence
                                            Text(
                                                text = "ترتیب پیشنهادی تسویه وام‌ها (AI)",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                            )

                                            rec.orderedLoanPlan.forEach { item ->
                                                val isTop = item.rank == 1
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (isTop) primaryColor.copy(alpha = 0.11f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isTop) primaryColor.copy(alpha = 0.45f)
                                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(30.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isTop) primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = PersianCurrencyEngine.toPersianDigits(item.rank.toString()),
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                                color = Color.White
                                                            )
                                                        }
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = item.titleFa,
                                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                TarazinoStatusPill(
                                                                    text = item.actionBadgeFa,
                                                                    accentColor = if (isTop) ext.positive else primaryColor
                                                                )
                                                            }
                                                            Text(
                                                                text = item.reasonFa,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            if (item.recommendedExtraMonthlyToman > 0L) {
                                                                val extraStr = if (privacyMasked) "•••"
                                                                else PersianCurrencyEngine.formatAmount(item.recommendedExtraMonthlyToman, currencyUnit)
                                                                Text(
                                                                    text = "پرداخت اضافه پیشنهادی: $extraStr در ماه",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                    color = ext.positive
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Execution Checklist + Caution Note
                                            if (rec.executionChecklistFa.isNotEmpty()) {
                                                TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                                    Column(
                                                        modifier = Modifier.padding(14.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "چک‌لیست اجرایی این ماه",
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                        )
                                                        rec.executionChecklistFa.forEach { step ->
                                                            Row(
                                                                verticalAlignment = Alignment.Top,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.CheckCircle,
                                                                    contentDescription = null,
                                                                    tint = ext.positive,
                                                                    modifier = Modifier
                                                                        .padding(top = 2.dp)
                                                                        .size(16.dp)
                                                                )
                                                                Text(
                                                                    text = step,
                                                                    style = MaterialTheme.typography.bodySmall
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = ext.warning.copy(alpha = 0.12f),
                                                border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.WarningAmber,
                                                        contentDescription = null,
                                                        tint = ext.warning,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = rec.cautionNoteFa,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Mathematical Active Loans Breakdown Table
                            item(key = "payoff_modal_math_header") {
                                Text(
                                    text = "جدول نرخ سود و هزینه ماهانه وام‌های فعال",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            items(snapshot.activeLoans, key = { it.obligationId }) { loan ->
                                val remText = if (privacyMasked) "•••"
                                else PersianCurrencyEngine.formatAmount(loan.remainingBalanceToman, currencyUnit)
                                val burnText = if (privacyMasked) "•••"
                                else formatCompactPersianToman(loan.monthlyInterestBurnToman, privacyMasked = false)
                                val aprText = PersianCurrencyEngine.toPersianDigits("${loan.effectiveAnnualRatePercent}٪")
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${PersianCurrencyEngine.toPersianDigits(loan.avalancheRank.toString())}. ${loan.titleFa}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "مانده: $remText • سود ماهانه: $burnText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TarazinoStatusPill(
                                            text = if (loan.isEstimatedRate) "حدود $aprText" else "نرخ $aprText",
                                            accentColor = if (loan.effectiveAnnualRatePercent >= 22.0) ext.danger else primaryColor
                                        )
                                    }
                                }
                            }

                            // 5. Live Streaming AI Strategy Follow-Up Q&A
                            item(key = "payoff_modal_followup_qa") {
                                TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "پرسش اختصاصی از استراتژیست هوشمند بدهی",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            SUGGESTED_PAYOFF_QUESTIONS_FA.forEach { presetQ ->
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = primaryColor.copy(alpha = 0.10f),
                                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.25f)),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable {
                                                            questionInput = presetQ
                                                            onAskFollowUp(presetQ)
                                                        }
                                                ) {
                                                    Text(
                                                        text = presetQ,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = primaryColor,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = questionInput,
                                                onValueChange = { questionInput = it },
                                                placeholder = { Text("سوال خود را درباره اولویت وام‌ها بپرسید...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("ai_payoff_followup_input")
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (questionInput.isNotBlank()) {
                                                        onAskFollowUp(questionInput)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .background(primaryColor)
                                                    .testTag("ai_payoff_followup_send_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = "ارسال پرسش",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        when (followUpState) {
                                            is AiPayoffFollowUpUiState.Idle -> Unit
                                            is AiPayoffFollowUpUiState.Loading -> {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                    Text(
                                                        text = "در حال تحلیل پاسخ اختصاصی...",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            is AiPayoffFollowUpUiState.Streaming -> {
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = followUpState.partialAnswerFa,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.padding(12.dp)
                                                    )
                                                }
                                            }
                                            is AiPayoffFollowUpUiState.Success -> {
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = ext.positive.copy(alpha = 0.09f),
                                                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.28f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = followUpState.answerFa,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.padding(12.dp)
                                                    )
                                                }
                                            }
                                            is AiPayoffFollowUpUiState.Error -> {
                                                Text(
                                                    text = followUpState.messageFa,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.danger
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

@Composable
private fun InterestCostComparisonChartCard(
    comparison: DebtPayoffStrategyComparison,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val maxInterest = maxOf(
        comparison.minimumOnlyTotalInterestToman,
        comparison.snowballTotalInterestToman,
        comparison.avalancheTotalInterestToman,
        1L
    ).toFloat()

    val rows = listOf(
        Triple("حداقل پرداخت ماهانه", comparison.minimumOnlyTotalInterestToman, ext.danger),
        Triple("روش گلوله‌برفی (کوچک‌ترین مانده)", comparison.snowballTotalInterestToman, ext.warning),
        Triple("روش بهمن هوشمند (کمترین سود)", comparison.avalancheTotalInterestToman, ext.positive)
    )

    TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "مقایسه هزینه کل سود باقی‌مانده در ۳ استراتژی",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)

            rows.forEach { (label, interestToman, barColor) ->
                val frac = (interestToman.toFloat() / maxInterest).coerceIn(0.05f, 1f)
                val formatted = if (privacyMasked) "•••"
                else PersianCurrencyEngine.formatAmount(interestToman, currencyUnit)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = barColor
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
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
                            size = Size(size.width * frac, size.height),
                            cornerRadius = CornerRadius(r, r)
                        )
                    }
                }
            }
        }
    }
}
