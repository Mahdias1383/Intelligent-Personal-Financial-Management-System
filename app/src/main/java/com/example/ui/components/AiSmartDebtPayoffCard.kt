package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.AiPayoffOptimizationGoal
import com.example.domain.AiSmartDebtPayoffEngine
import com.example.ui.AiPayoffRecommendationUiState
import com.example.ui.AiSmartDebtPayoffViewModel
import com.example.ui.theme.LocalTarazinoColors

private val EXTRA_BUDGET_PRESETS_TOMAN = listOf(
    2_000_000L to "+۲ م",
    5_000_000L to "+۵ م",
    10_000_000L to "+۱۰ م",
    20_000_000L to "+۲۰ م"
)

/**
 * Interactive Card for the AI-Driven Smart Debt Payoff Recommendation Engine.
 *
 * Computes real-time interest burn & multi-strategy amortization mathematically from Room debts,
 * and invokes Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) on demand to
 * recommend which exact loan to pay off first to minimize total interest cost.
 */
@Composable
fun AiSmartDebtPayoffCard(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    defaultExtraBudgetToman: Long,
    anonymizeNames: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenObligationInTree: ((ObligationEntity, EntityCategory?) -> Unit)? = null,
    onShowToast: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    payoffAiViewModel: AiSmartDebtPayoffViewModel = viewModel()
) {
    val ext = LocalTarazinoColors.current
    val selectedGoal by payoffAiViewModel.selectedGoal.collectAsStateWithLifecycle()
    val recState by payoffAiViewModel.recommendationState.collectAsStateWithLifecycle()
    val followUpState by payoffAiViewModel.followUpState.collectAsStateWithLifecycle()

    var extraBudgetToman by remember(defaultExtraBudgetToman) {
        mutableLongStateOf(defaultExtraBudgetToman.coerceAtLeast(2_000_000L))
    }
    var showFullStudioModal by remember { mutableStateOf(false) }

    val snapshot = remember(obligations, installments, counterparties, extraBudgetToman) {
        AiSmartDebtPayoffEngine.buildSnapshot(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            extraMonthlyBudgetToman = extraBudgetToman
        )
    }

    val topLoan = snapshot.mathematicalTopPriorityLoan
    val accentColor = MaterialTheme.colorScheme.primary

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_smart_debt_payoff_card"),
        accentBorderColor = accentColor.copy(alpha = 0.44f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            TarazinoSectionHeader(
                title = "موتور هوشمند اولویت تسویه بدهی (AI)",
                subtitle = "انتخاب هوشمند اولین وام برای حداقل‌سازی سود کل",
                icon = Icons.Default.Psychology,
                accentColor = accentColor,
                trailing = {
                    if (snapshot.hasActiveLoans) {
                        FilledTonalButton(
                            onClick = { showFullStudioModal = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_ai_payoff_studio_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "باز کردن استودیوی هوشمند تسویه بدهی",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "نقشه کامل",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            )

            if (!snapshot.hasActiveLoans || topLoan == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "هیچ وام یا قسط پرداخت‌نشده‌ای در سبد بدهی‌های شما وجود ندارد. با ثبت وام جدید، موتور هوش مصنوعی اولویت تسویه با کمترین سود را محاسبه می‌کند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                // 2. Instant Quantitative Interest-Minimization Preview Banner
                val topAprFa = PersianCurrencyEngine.toPersianDigits("${topLoan.effectiveAnnualRatePercent}٪")
                val savedVsMinFa = if (privacyMasked) "•••"
                else PersianCurrencyEngine.formatAmount(
                    snapshot.comparison.interestSavedAvalancheVsMinimumToman,
                    currencyUnit
                )
                val monthlyBurnFa = if (privacyMasked) "•••"
                else formatCompactPersianToman(topLoan.monthlyInterestBurnToman, privacyMasked = false)
                val monthsSavedFa = PersianCurrencyEngine.toPersianDigits(
                    snapshot.comparison.monthsSavedAvalancheVsMinimum.toString()
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = accentColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.34f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showFullStudioModal = true }
                        .testTag("ai_payoff_top_loan_preview")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(accentColor, ext.positive))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "۱",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                }
                                Column {
                                    Text(
                                        text = "اولویت اول حذف سود: ${topLoan.titleFa}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${topLoan.counterpartyNameFa} • هزینه سود ماهانه: $monthlyBurnFa",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TarazinoStatusPill(
                                text = "نرخ $topAprFa",
                                accentColor = ext.danger
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.positive.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Savings,
                                        contentDescription = null,
                                        tint = ext.positive,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "صرفه‌جویی سود کل",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = savedVsMinFa,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = ext.positive,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.weight(0.75f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "تسریع آزادی",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$monthsSavedFa ماه زودتر",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Extra Monthly Budget Quick Presets & Goal Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "پرداخت اضافه ماهانه:",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    EXTRA_BUDGET_PRESETS_TOMAN.forEach { (amt, label) ->
                        val selected = extraBudgetToman == amt
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) accentColor.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { extraBudgetToman = amt }
                                .testTag("ai_payoff_budget_chip_$amt")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiPayoffOptimizationGoal.entries.forEach { goal ->
                        val selected = selectedGoal == goal
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ext.positive.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ext.positive else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { payoffAiViewModel.selectGoal(goal) }
                                .testTag("ai_payoff_goal_${goal.name.lowercase()}")
                        ) {
                            Text(
                                text = goal.labelFa,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 4. Live Firebase AI Logic Recommendation Result / Action Area
                AnimatedContent(
                    targetState = recState,
                    label = "ai_payoff_rec_state"
                ) { state ->
                    when (state) {
                        is AiPayoffRecommendationUiState.Idle -> {
                            Button(
                                onClick = {
                                    payoffAiViewModel.requestSmartRecommendation(
                                        snapshot = snapshot,
                                        goal = selectedGoal,
                                        anonymizeNames = anonymizeNames
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("run_ai_debt_payoff_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تحلیل هوشمند هوش مصنوعی و انتخاب وام اول",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        is AiPayoffRecommendationUiState.Loading -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = accentColor
                                    )
                                    Column {
                                        Text(
                                            text = "در حال شبیه‌سازی و تحلیل هوشمند سبد وام‌ها...",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "بررسی نرخ سود مؤثر، جرایم معوقه و ترتیب بهینه تسویه",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        is AiPayoffRecommendationUiState.Success -> {
                            val rec = state.recommendation
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ext.positive.copy(alpha = 0.09f),
                                border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_payoff_recommendation_success")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = ext.positive,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = rec.strategyNameFa,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = ext.positive,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TarazinoStatusPill(
                                            text = "پیشنهاد هوش مصنوعی",
                                            accentColor = accentColor
                                        )
                                    }

                                    Text(
                                        text = rec.headlineVerdictFa,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = rec.whyThisLoanFirstFa,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { showFullStudioModal = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                        ) {
                                            Text(
                                                text = "ترتیب کامل و پرسش از AI",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                payoffAiViewModel.requestSmartRecommendation(
                                                    snapshot = snapshot,
                                                    goal = selectedGoal,
                                                    anonymizeNames = anonymizeNames,
                                                    forceRefresh = true
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier.height(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "تحلیل مجدد",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is AiPayoffRecommendationUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ext.danger.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_payoff_recommendation_error")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = "خطا در تحلیل هوش مصنوعی",
                                            tint = ext.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = state.messageFa,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            payoffAiViewModel.requestSmartRecommendation(
                                                snapshot = snapshot,
                                                goal = selectedGoal,
                                                anonymizeNames = anonymizeNames,
                                                forceRefresh = true
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("تلاش مجدد")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFullStudioModal && snapshot.hasActiveLoans) {
        AiSmartDebtPayoffModal(
            snapshot = snapshot,
            obligations = obligations,
            selectedGoal = selectedGoal,
            recommendationState = recState,
            followUpState = followUpState,
            extraBudgetToman = extraBudgetToman,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onChangeExtraBudget = { extraBudgetToman = it.coerceAtLeast(0L) },
            onSelectGoal = { goal ->
                payoffAiViewModel.selectGoal(goal)
                payoffAiViewModel.requestSmartRecommendation(
                    snapshot = snapshot,
                    goal = goal,
                    anonymizeNames = anonymizeNames
                )
            },
            onRequestRecommendation = { force ->
                payoffAiViewModel.requestSmartRecommendation(
                    snapshot = snapshot,
                    goal = selectedGoal,
                    anonymizeNames = anonymizeNames,
                    forceRefresh = force
                )
            },
            onAskFollowUp = { q ->
                payoffAiViewModel.askFollowUpQuestion(
                    questionFa = q,
                    snapshot = snapshot,
                    anonymizeNames = anonymizeNames
                )
            },
            onOpenObligationInTree = onOpenObligationInTree,
            onShowToast = onShowToast,
            onDismiss = { showFullStudioModal = false }
        )
    }
}
