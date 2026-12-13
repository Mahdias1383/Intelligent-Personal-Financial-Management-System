package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.AiAdvisorFocusMode
import com.example.domain.AiFinancialHealthAdvisorEngine
import com.example.domain.AiMoneySavingInsight
import com.example.domain.FinancialHealthScoreSnapshot
import com.example.ui.AiFinancialHealthAdvisorViewModel
import com.example.ui.AiHealthAdviceUiState
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

/**
 * Interactive AI-Powered Financial Health Score & DTI Advisor card embedded in IntelligenceScreen.
 *
 * Displays:
 * - Animated radial 0–100 Financial Health Score gauge + Persian letter grade.
 * - Live Debt-to-Income (DTI) color-coded threshold spectrum bar.
 * - 5-pillar weighted score breakdown.
 * - Focus-mode selector + Firebase AI Logic Gemini analysis trigger & personalized saving insights.
 */
@Composable
fun AiFinancialHealthAdvisorCard(
    uiState: TarazinoUiState,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenFullAdvisorModal: () -> Unit,
    onOpenBudgetConfig: (() -> Unit)? = null,
    advisorViewModel: AiFinancialHealthAdvisorViewModel = viewModel()
) {
    val ext = LocalTarazinoColors.current
    val selectedFocus by advisorViewModel.selectedFocusMode.collectAsStateWithLifecycle()
    val adviceState by advisorViewModel.adviceState.collectAsStateWithLifecycle()

    val snapshot = remember(
        uiState.obligations,
        uiState.installments,
        uiState.counterparties,
        uiState.budgetCategories,
        uiState.recurringBills,
        uiState.savingsGoals,
        uiState.netWorthSnapshots,
        uiState.preferences.monthlyIncomeToman,
        uiState.preferences.livingExpensePercent
    ) {
        AiFinancialHealthAdvisorEngine.evaluateSnapshot(
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            budgetCategories = uiState.budgetCategories,
            recurringBills = uiState.recurringBills,
            savingsGoals = uiState.savingsGoals,
            netWorthSnapshots = uiState.netWorthSnapshots,
            monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
            livingExpensePercent = uiState.preferences.livingExpensePercent
        )
    }

    val anonymize = uiState.preferences.connectivityPrivacy.anonymizeAiPayloads
    val gradeAccent = Color(snapshot.grade.accentColorHex)

    TarazinoGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_financial_health_advisor_card"),
        accentBorderColor = gradeAccent.copy(alpha = 0.35f)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = gradeAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, gradeAccent.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "مشاور هوشمند امتیاز سلامت مالی",
                            tint = gradeAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "مشاور هوشمند سلامت مالی و DTI",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "تحلیل نسبت بدهی به درآمد و راهکارهای صرفه‌جویی با Gemini",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onOpenFullAdvisorModal,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ai_health_open_fullscreen_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = "باز کردن نمای کامل مشاور هوشمند",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Hero Row: Animated Radial Score Gauge + Core DTI KPIs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FinancialHealthScoreGauge(
                score = snapshot.overallScore,
                gradeCode = snapshot.grade.code,
                accentColor = gradeAccent,
                size = 114.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TarazinoStatusPill(
                        text = snapshot.grade.labelFa,
                        accentColor = gradeAccent
                    )
                    TarazinoStatusPill(
                        text = "DTI ${snapshot.dtiPercent.roundToInt()}٪",
                        accentColor = Color(snapshot.dtiRiskZone.colorHex)
                    )
                }

                Text(
                    text = "اقساط ماهانه: ${formatAdvisorAmount(snapshot.monthlyDebtServiceToman, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "درآمد مبنا: ${formatAdvisorAmount(snapshot.monthlyIncomeToman, currencyUnit, privacyMasked)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val cashflowColor = if (snapshot.freeMonthlyCashflowToman >= 0L) ext.positive else ext.danger
                Text(
                    text = if (snapshot.freeMonthlyCashflowToman >= 0L) {
                        "نقدینگی آزاد ماهانه: ${formatAdvisorAmount(snapshot.freeMonthlyCashflowToman, currencyUnit, privacyMasked)}"
                    } else {
                        "کسری نقدینگی ماهانه: ${formatAdvisorAmount(-snapshot.freeMonthlyCashflowToman, currencyUnit, privacyMasked)}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = cashflowColor
                )

                if (onOpenBudgetConfig != null) {
                    Text(
                        text = "ویرایش درآمد و درصد مخارج ←",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenBudgetConfig)
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // DTI Threshold Spectrum Bar
        DtiThresholdSpectrumBar(
            snapshot = snapshot,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Compact 5-Pillar Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            snapshot.pillars.forEach { pillar ->
                val pColor = Color(pillar.accentColorHex)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = pColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, pColor.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier
                            .width(126.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${pillar.scoreOutOf100}/۱۰۰",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = pColor
                            )
                            Text(
                                text = "وزن ${pillar.weightPercent}٪",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = pillar.titleFa,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { (pillar.scoreOutOf100 / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = pColor,
                            trackColor = pColor.copy(alpha = 0.18f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Focus Mode Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiAdvisorFocusMode.entries.forEach { mode ->
                val isSelected = selectedFocus == mode
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            advisorViewModel.selectFocusModeAndAnalyze(
                                focusMode = mode,
                                snapshot = snapshot,
                                anonymizeNames = anonymize
                            )
                        }
                        .testTag("ai_health_focus_${mode.id}")
                ) {
                    Text(
                        text = mode.labelFa,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Primary AI Analysis Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isLoading = adviceState is AiHealthAdviceUiState.Loading
            Button(
                onClick = {
                    advisorViewModel.requestHealthAdvice(
                        snapshot = snapshot,
                        focusMode = selectedFocus,
                        anonymizeNames = anonymize,
                        forceRefresh = adviceState is AiHealthAdviceUiState.Success || adviceState is AiHealthAdviceUiState.Error
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("ai_health_generate_advice_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "در حال تحلیل هوشمند...",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                } else {
                    Icon(
                        imageVector = if (adviceState is AiHealthAdviceUiState.Success) Icons.Default.Refresh else Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (adviceState is AiHealthAdviceUiState.Success) {
                            "به‌روزرسانی تحلیل هوش مصنوعی"
                        } else {
                            "دریافت تحلیل و راهکار صرفه‌جویی"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenFullAdvisorModal,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_health_open_qa_btn")
            ) {
                Text(
                    text = "جزئیات و پرسش",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        // Dynamic AI Result Area (Loading / Success / Transparent Error)
        AnimatedVisibility(visible = adviceState !is AiHealthAdviceUiState.Idle) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (val state = adviceState) {
                    is AiHealthAdviceUiState.Idle -> Unit
                    is AiHealthAdviceUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Gemini در حال بررسی نسبت DTI (${snapshot.dtiPercent.roundToInt()}٪)، اقساط و بودجه شماست...",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }

                    is AiHealthAdviceUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.danger.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_health_error_box")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "خطا",
                                    tint = ext.danger,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = state.messageFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    is AiHealthAdviceUiState.Success -> {
                        val advice = state.advice
                        // Executive Verdict + Savings Estimate Banner
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ext.positive.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_health_success_box")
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Savings,
                                            contentDescription = null,
                                            tint = ext.positive,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "پتانسیل صرفه‌جویی ماهانه",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ext.positive
                                        )
                                    }
                                    Text(
                                        text = formatAdvisorAmount(
                                            advice.estimatedMonthlySavingsToman,
                                            currencyUnit,
                                            privacyMasked
                                        ),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = ext.positive
                                    )
                                }

                                Text(
                                    text = advice.executiveVerdictFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 20.sp
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TarazinoStatusPill(
                                        text = "هدف DTI ۹۰ روزه: ${advice.targetDtiPercent}٪",
                                        accentColor = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "تولیدشده ${advice.generatedTimeDisplay}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Preview Top 2 Personalized Money-Saving Insights
                        advice.moneySavingInsights.take(2).forEach { insight ->
                            AiMoneySavingInsightMiniRow(
                                insight = insight,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }

                        if (advice.moneySavingInsights.size > 2) {
                            OutlinedButton(
                                onClick = onOpenFullAdvisorModal,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text(
                                    text = "مشاهده تمام ${advice.moneySavingInsights.size} راهکار، برنامه ۳۰ روزه و پرسش از مشاور",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinancialHealthScoreGauge(
    score: Int,
    gradeCode: String,
    accentColor: Color,
    size: Dp = 114.dp
) {
    val animatedFraction by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "health_score_gauge_sweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Background 260-degree track
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Soft luminous halo behind active arc
            drawArc(
                color = accentColor.copy(alpha = 0.22f),
                startAngle = 140f,
                sweepAngle = 260f * animatedFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Active luminous gradient sweep
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.7f),
                        accentColor,
                        accentColor.copy(alpha = 0.95f)
                    )
                ),
                startAngle = 140f,
                sweepAngle = 260f * animatedFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp
                ),
                color = accentColor
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "رتبه $gradeCode",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
internal fun DtiThresholdSpectrumBar(
    snapshot: FinancialHealthScoreSnapshot,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val dtiColor = Color(snapshot.dtiRiskZone.colorHex)
    val clampedMarkerFraction by animateFloatAsState(
        targetValue = (snapshot.dtiPercent.toFloat() / 70f).coerceIn(0.02f, 0.98f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 240f),
        label = "dti_marker_fraction"
    )
    val surfaceBg = MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, dtiColor.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = dtiColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "شاخص نسبت بدهی به درآمد (DTI)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${snapshot.dtiPercent}٪ — ${snapshot.dtiRiskZone.shortBadgeFa}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = dtiColor
                )
            }

            // Segmented DTI bar with user position marker (0%..70%+)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val barHeight = 8.dp.toPx()
                val barTop = (size.height - barHeight) / 2f
                val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color(0xFF22C58B),
                        0.32f to Color(0xFF35B8AB),
                        0.52f to Color(0xFFDAB978),
                        0.74f to Color(0xFFEB904C),
                        1.0f to Color(0xFFE05D6F)
                    ),
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barHeight),
                    cornerRadius = corner
                )

                // Ideal 30% benchmark tick
                val tick30X = size.width * (30f / 70f)
                drawLine(
                    color = surfaceBg.copy(alpha = 0.85f),
                    start = Offset(tick30X, barTop - 2.dp.toPx()),
                    end = Offset(tick30X, barTop + barHeight + 2.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )

                // User live DTI indicator dot
                val markerX = size.width * clampedMarkerFraction
                drawCircle(
                    color = surfaceBg,
                    radius = 7.5.dp.toPx(),
                    center = Offset(markerX, size.height / 2f)
                )
                drawCircle(
                    color = dtiColor,
                    radius = 5.5.dp.toPx(),
                    center = Offset(markerX, size.height / 2f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("۰٪ طلایی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("۳۰٪ سقف ایمن", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("+۵۵٪ بحرانی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (snapshot.monthlyDebtReductionNeededFor30PctDtiToman > 0L) {
                Text(
                    text = "برای رسیدن به سقف ایمن ۳۰٪، لازم است ماهانه ${
                        formatAdvisorAmount(snapshot.monthlyDebtReductionNeededFor30PctDtiToman, currencyUnit, privacyMasked)
                    } از فشار اقساط کاسته یا به درآمد افزوده شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = dtiColor,
                    lineHeight = 18.sp
                )
            } else {
                Text(
                    text = "نسبت DTI شما در محدوده ایمن (زیر ۳۰٪) قرار دارد و فضای مناسبی برای پس‌انداز یا تسویه زودهنگام دارید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF22C58B),
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
internal fun AiMoneySavingInsightMiniRow(
    insight: AiMoneySavingInsight,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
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
                    text = insight.titleFa,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (insight.estimatedMonthlySavingToman > 0L) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TarazinoStatusPill(
                        text = "+${formatAdvisorAmount(insight.estimatedMonthlySavingToman, currencyUnit, privacyMasked)}",
                        accentColor = ext.positive
                    )
                }
            }
            Text(
                text = insight.descriptionFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
            Text(
                text = "گام اجرایی: ${insight.actionStepFa}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

internal fun formatAdvisorAmount(
    amountToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
): String {
    if (privacyMasked) return "••••••"
    return PersianCurrencyEngine.formatAmount(
        amountToman = amountToman,
        unit = currencyUnit,
        includeUnit = true
    )
}
