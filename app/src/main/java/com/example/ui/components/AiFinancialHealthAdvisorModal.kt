package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.CurrencyUnit
import com.example.domain.AiAdvisorFocusMode
import com.example.domain.AiFinancialHealthAdvisorEngine
import com.example.ui.AiFinancialHealthAdvisorViewModel
import com.example.ui.AiHealthAdviceUiState
import com.example.ui.AiHealthFollowUpUiState
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

private val QUICK_ADVISOR_QUESTIONS_FA = listOf(
    "چطور DTI خودم را به زیر ۳۰٪ برسانم؟",
    "کدام وام را زودتر تسویه کنم تا سود کمتری بدهم؟",
    "چطور از درآمد فعلی ماهانه بیشتر پس‌انداز کنم؟"
)

/**
 * Full-Screen AI Financial Health Score & DTI Advisor Studio Modal.
 *
 * Provides:
 * - Complete 5-pillar score diagnostics & DTI risk meter.
 * - Focus-mode Gemini structured analysis with all personalized money-saving insights.
 * - Sequential 30-day action plan & key monthly risk watchout.
 * - Live streaming follow-up Q&A grounded in the user's real Room obligations & budget data.
 */
@Composable
fun AiFinancialHealthAdvisorFullScreenDialog(
    uiState: TarazinoUiState,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit,
    advisorViewModel: AiFinancialHealthAdvisorViewModel = viewModel()
) {
    val ext = LocalTarazinoColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val selectedFocus by advisorViewModel.selectedFocusMode.collectAsStateWithLifecycle()
    val adviceState by advisorViewModel.adviceState.collectAsStateWithLifecycle()
    val followUpState by advisorViewModel.followUpState.collectAsStateWithLifecycle()

    var customQuestion by rememberSaveable { mutableStateOf("") }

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
    val gradeColor = Color(snapshot.grade.accentColorHex)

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
                    .testTag("ai_health_advisor_fullscreen_dialog"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Modal Header Bar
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
                                    .testTag("ai_health_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن مشاور هوشمند"
                                )
                            }
                            Column {
                                Text(
                                    text = "استودیوی مشاور سلامت مالی هوشمند",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ارزیابی جامع DTI + راهکارهای اختصاصی صرفه‌جویی (Gemini)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val activeAdvice = (adviceState as? AiHealthAdviceUiState.Success)?.advice
                                val report = AiFinancialHealthAdvisorEngine.formatShareableAdvisorReport(
                                    snapshot = snapshot,
                                    advice = activeAdvice
                                )
                                clipboard.setText(AnnotatedString(report))
                                onShowToast("گزارش مشاور سلامت مالی در حافظه کپی شد.")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_health_modal_copy_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "کپی گزارش مشاور سلامت مالی",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Hero Gauge + DTI Spectrum
                        item(key = "modal_hero_score") {
                            TarazinoGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentBorderColor = gradeColor.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    FinancialHealthScoreGauge(
                                        score = snapshot.overallScore,
                                        gradeCode = snapshot.grade.code,
                                        accentColor = gradeColor,
                                        size = 124.dp
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TarazinoStatusPill(
                                            text = snapshot.grade.labelFa,
                                            accentColor = gradeColor
                                        )
                                        Text(
                                            text = "بدهی کل: ${formatAdvisorAmount(snapshot.totalRemainingDebtToman, currencyUnit, privacyMasked)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "اقساط ماه جاری: ${formatAdvisorAmount(snapshot.monthlyDebtServiceToman, currencyUnit, privacyMasked)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "تعداد وام فعال: ${snapshot.activeLoanCount} | معوقه: ${snapshot.overdueInstallmentCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                DtiThresholdSpectrumBar(
                                    snapshot = snapshot,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            }
                        }

                        // 2. Detailed 5-Pillar Diagnostics
                        item(key = "modal_pillars_header") {
                            Text(
                                text = "تحلیل ۵ ستون امتیاز سلامت مالی",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        itemsIndexed(
                            items = snapshot.pillars,
                            key = { _, p -> "pillar_${p.id}" }
                        ) { _, pillar ->
                            val pColor = Color(pillar.accentColorHex)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, pColor.copy(alpha = 0.25f)),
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
                                            text = "${pillar.titleFa} (وزن ${pillar.weightPercent}٪)",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${pillar.scoreOutOf100} / ۱۰۰",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                            color = pColor
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (pillar.scoreOutOf100 / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = pColor,
                                        trackColor = pColor.copy(alpha = 0.16f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pillar.statusNoteFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = pillar.metricValueFa,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = pColor
                                        )
                                    }
                                }
                            }
                        }

                        // 3. AI Focus Selector + Generate Button
                        item(key = "modal_ai_controls") {
                            TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "تمرکز تحلیل هوش مصنوعی Gemini",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AiAdvisorFocusMode.entries.forEach { mode ->
                                        val selected = selectedFocus == mode
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary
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
                                        ) {
                                            Text(
                                                text = mode.labelFa,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                val isLoading = adviceState is AiHealthAdviceUiState.Loading
                                Button(
                                    onClick = {
                                        advisorViewModel.requestHealthAdvice(
                                            snapshot = snapshot,
                                            focusMode = selectedFocus,
                                            anonymizeNames = anonymize,
                                            forceRefresh = true
                                        )
                                    },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("ai_health_modal_generate_btn")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("در حال تحلیل دقیق با Gemini...")
                                    } else {
                                        Icon(
                                            imageVector = if (adviceState is AiHealthAdviceUiState.Success) Icons.Default.Refresh else Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (adviceState is AiHealthAdviceUiState.Success) {
                                                "تولید مجدد راهکارهای صرفه‌جویی"
                                            } else {
                                                "شروع تحلیل هوشمند سلامت مالی"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Structured AI Insights & 30-Day Plan
                        when (val state = adviceState) {
                            is AiHealthAdviceUiState.Idle -> {
                                item(key = "modal_idle_hint") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "دکمه بالا را بزنید تا Gemini بر اساس نسبت DTI (${snapshot.dtiPercent.roundToInt()}٪)، اقساط فعال و بودجه ماهانه شما، راهکارهای شخصی‌سازی‌شده صرفه‌جویی و برنامه اقدام ۳۰ روزه تولید کند.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }

                            is AiHealthAdviceUiState.Loading -> {
                                item(key = "modal_loading_box") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "در حال محاسبه بهترین راهکارهای کاهش DTI و صرفه‌جویی ماهانه...",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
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
                            }

                            is AiHealthAdviceUiState.Error -> {
                                item(key = "modal_error_box") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = ext.danger.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = ext.danger
                                            )
                                            Text(
                                                text = state.messageFa,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            is AiHealthAdviceUiState.Success -> {
                                val advice = state.advice
                                item(key = "modal_ai_verdict") {
                                    TarazinoGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        accentBorderColor = ext.positive.copy(alpha = 0.35f)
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
                                                    tint = ext.positive
                                                )
                                                Text(
                                                    text = "جمع‌بندی و تحلیل DTI",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                                )
                                            }
                                            TarazinoStatusPill(
                                                text = "هدف DTI: ${advice.targetDtiPercent}٪",
                                                accentColor = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Text(
                                            text = advice.executiveVerdictFa,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            lineHeight = 22.sp
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = advice.dtiAnalysisFa,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ext.positive.copy(alpha = 0.14f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "برآورد کل صرفه‌جویی ماهانه",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.positive
                                                )
                                                Text(
                                                    text = formatAdvisorAmount(
                                                        advice.estimatedMonthlySavingsToman,
                                                        currencyUnit,
                                                        privacyMasked
                                                    ),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                                                    color = ext.positive
                                                )
                                            }
                                        }
                                    }
                                }

                                item(key = "modal_insights_heading") {
                                    Text(
                                        text = "راهکارهای اختصاصی صرفه‌جویی (${advice.moneySavingInsights.size} مورد)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                }

                                itemsIndexed(
                                    items = advice.moneySavingInsights,
                                    key = { idx, item -> "insight_${idx}_${item.titleFa}" }
                                ) { _, insight ->
                                    AiMoneySavingInsightMiniRow(
                                        insight = insight,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                }

                                if (advice.thirtyDayActionPlanFa.isNotEmpty()) {
                                    item(key = "modal_action_plan") {
                                        TarazinoGlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "برنامه اقدام ۳۰ روزه",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            advice.thirtyDayActionPlanFa.forEachIndexed { idx, step ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 5.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = ext.positive,
                                                        modifier = Modifier
                                                            .padding(top = 2.dp)
                                                            .size(18.dp)
                                                    )
                                                    Text(
                                                        text = "گام ${idx + 1}: $step",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        lineHeight = 20.sp,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (advice.riskWatchoutFa.isNotBlank()) {
                                    item(key = "modal_risk_watchout") {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFFEB904C).copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, Color(0xFFEB904C).copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.WarningAmber,
                                                    contentDescription = "نکته ریسک ماه",
                                                    tint = Color(0xFFEB904C),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "هشدار ریسک این ماه: ${advice.riskWatchoutFa}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    lineHeight = 19.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Interactive Live-Streaming Follow-Up Q&A Panel
                        item(key = "modal_followup_qa") {
                            TarazinoGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_health_followup_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QuestionAnswer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "پرسش اختصاصی از مشاور هوشمند",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Quick Question Pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QUICK_ADVISOR_QUESTIONS_FA.forEachIndexed { idx, promptFa ->
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable {
                                                    customQuestion = promptFa
                                                    advisorViewModel.askFollowUpQuestion(
                                                        snapshot = snapshot,
                                                        questionFa = promptFa,
                                                        anonymizeNames = anonymize
                                                    )
                                                }
                                                .testTag("ai_health_quick_q_$idx")
                                        ) {
                                            Text(
                                                text = promptFa,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = customQuestion,
                                        onValueChange = { customQuestion = it },
                                        placeholder = {
                                            Text(
                                                text = "سؤال مالی خود را درباره اقساط یا پس‌انداز بنویسید...",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ai_health_question_input")
                                    )

                                    val isAsking = followUpState is AiHealthFollowUpUiState.Loading ||
                                        followUpState is AiHealthFollowUpUiState.Streaming
                                    IconButton(
                                        onClick = {
                                            advisorViewModel.askFollowUpQuestion(
                                                snapshot = snapshot,
                                                questionFa = customQuestion,
                                                anonymizeNames = anonymize
                                            )
                                        },
                                        enabled = customQuestion.isNotBlank() && !isAsking,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (customQuestion.isNotBlank() && !isAsking) 0.18f else 0.08f))
                                            .testTag("ai_health_send_question_btn")
                                    ) {
                                        if (isAsking) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "ارسال پرسش به مشاور هوشمند",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                // Live Streaming / Answer Display
                                when (val qState = followUpState) {
                                    is AiHealthFollowUpUiState.Idle -> Unit
                                    is AiHealthFollowUpUiState.Loading -> {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                        )
                                    }

                                    is AiHealthFollowUpUiState.Streaming -> {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = qState.partialAnswerFa,
                                                style = MaterialTheme.typography.bodySmall,
                                                lineHeight = 21.sp,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }

                                    is AiHealthFollowUpUiState.Success -> {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = qState.answerFa,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    lineHeight = 21.sp
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(onClick = { advisorViewModel.clearFollowUp() }) {
                                                        Text("پاک کردن پاسخ")
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    is AiHealthFollowUpUiState.Error -> {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ext.danger.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = qState.messageFa,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.danger,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "modal_bottom_spacer") {
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}
