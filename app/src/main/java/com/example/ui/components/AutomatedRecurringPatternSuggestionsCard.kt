package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.RecurringPatternDetectionReport
import com.example.domain.RecurringTransactionPatternSuggestion
import com.example.ui.theme.LocalTarazinoColors

/**
 * Automated database pattern scanner card embedded inside RecurringMonthlyBillsSection.
 * Displays detected recurring transaction patterns not yet registered as recurring bills,
 * highlights their 6-month and 12-month long-term projection impact, and offers 1-tap
 * automatic addition, pre-filled customization, batch addition, or persistent dismissal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomatedRecurringPatternSuggestionsCard(
    report: RecurringPatternDetectionReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onAcceptSuggestion: (RecurringTransactionPatternSuggestion) -> Unit,
    onCustomizeSuggestion: (RecurringTransactionPatternSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onAcceptAllSuggestions: () -> Unit,
    onRestoreDismissedSuggestions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    var isExpanded by rememberSaveable { mutableStateOf(true) }

    val scannedFa = PersianCurrencyEngine.toPersianDigits(report.totalScannedRecordsCount.toString())
    val trackedFa = PersianCurrencyEngine.toPersianDigits(report.alreadyTrackedCount.toString())
    val suggestionCountFa = PersianCurrencyEngine.toPersianDigits(report.suggestions.size.toString())
    val dismissedFa = PersianCurrencyEngine.toPersianDigits(report.dismissedCount.toString())

    if (!report.hasActionableSuggestions) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ext.elevatedSurface.copy(alpha = if (ext.isDark) 0.55f else 0.84f),
            border = BorderStroke(0.85.dp, ext.positive.copy(alpha = 0.35f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("recurring_pattern_suggestions_empty_status")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ext.positive,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "پایش خودکار الگوهای تکراری پایگاه‌داده فعال است",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$scannedFa رکورد بررسی شد • $trackedFa الگوی تکراری هم‌اکنون در قبوض دوره‌ای ثبت شده است",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (report.dismissedCount > 0) {
                    TextButton(
                        onClick = onRestoreDismissedSuggestions,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("recurring_pattern_restore_dismissed_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "بازگردانی ($dismissedFa)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        return
    }

    val accent = ext.heroAccent
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ext.elevatedSurface.copy(alpha = if (ext.isDark) 0.72f else 0.94f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.65f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recurring_pattern_suggestions_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TarazinoLivePulseDot(color = accent)
                            TarazinoAutoSizeText(
                                text = "کشف خودکار $suggestionCountFa الگوی تراکنش تکراری",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 10.sp
                            )
                        }
                        Text(
                            text = "از $scannedFa رکورد پایگاه‌داده • پیشنهاد برای دقت بالاتر پیش‌بینی بلندمدت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                TarazinoStatusPill(
                    text = if (isExpanded) "بستن" else "مشاهده",
                    accentColor = accent
                )
            }

            // 12-Month Long-Term Projection Impact Banner
            val annualImpactFmt = PersianCurrencyEngine.formatAmount(
                amountToman = report.totalUnrecordedAnnualImpactToman,
                unit = currencyUnit,
                includeUnit = true,
                privacyMasked = privacyMasked
            )
            val sixMonthImpactFmt = PersianCurrencyEngine.formatAmount(
                amountToman = report.totalUnrecordedSixMonthImpactToman,
                unit = currencyUnit,
                includeUnit = true,
                privacyMasked = privacyMasked
            )
            val coverageGainFa = PersianCurrencyEngine.toPersianDigits(report.projectionCoverageGainPercent.toString())

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.09f),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اثر در پیش‌بینی ۱۲ ماهه: +$annualImpactFmt (+$coverageGainFa٪ پوشش تعهدات)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = "اثر ۶ ماهه: $sixMonthImpactFmt • با افزودن، کسر خودکار از بودجه ماه‌های آینده اعمال می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.suggestions.forEachIndexed { index, suggestion ->
                        RecurringPatternSuggestionItemCard(
                            index = index,
                            suggestion = suggestion,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onAccept = { onAcceptSuggestion(suggestion) },
                            onCustomize = { onCustomizeSuggestion(suggestion) },
                            onDismiss = { onDismissSuggestion(suggestion.patternKey) }
                        )
                    }

                    // Batch actions row
                    if (report.suggestions.size >= 2 || report.dismissedCount > 0) {
                        HorizontalDivider(color = ext.cardBorderTop.copy(alpha = 0.55f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (report.suggestions.size >= 2) {
                                Button(
                                    onClick = onAcceptAllSuggestions,
                                    shape = RoundedCornerShape(11.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("recurring_pattern_accept_all_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DoneAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TarazinoAutoSizeText(
                                        text = "افزودن خودکار همه ($suggestionCountFa مورد)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        minFontSize = 9.sp
                                    )
                                }
                            }
                            if (report.dismissedCount > 0) {
                                OutlinedButton(
                                    onClick = onRestoreDismissedSuggestions,
                                    shape = RoundedCornerShape(11.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("recurring_pattern_restore_dismissed_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "بازگردانی ($dismissedFa)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringPatternSuggestionItemCard(
    index: Int,
    suggestion: RecurringTransactionPatternSuggestion,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onAccept: () -> Unit,
    onCustomize: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val categoryColor = Color(suggestion.suggestedCategory.colorHex)
    val confidenceColor = Color(suggestion.confidenceTier.colorHex)
    val sourceColor = Color(suggestion.sourceType.colorHex)

    val amountFmt = PersianCurrencyEngine.formatAmount(
        amountToman = suggestion.suggestedAmountToman,
        unit = currencyUnit,
        includeUnit = true,
        privacyMasked = privacyMasked
    )
    val annualFmt = PersianCurrencyEngine.formatAmount(
        amountToman = suggestion.annualProjectionImpactToman,
        unit = currencyUnit,
        includeUnit = true,
        privacyMasked = privacyMasked
    )
    val confidenceFa = PersianCurrencyEngine.toPersianDigits(suggestion.confidenceScorePercent.toString())
    val dueDayFa = PersianCurrencyEngine.toPersianDigits(suggestion.suggestedDueDayOfMonth.toString())

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.78f else 0.96f),
        border = BorderStroke(0.85.dp, ext.cardBorderTop),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recurring_pattern_suggestion_item_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(categoryColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = recurringBillCategoryIcon(suggestion.suggestedCategory),
                            contentDescription = suggestion.suggestedCategory.shortBadgeFa,
                            tint = categoryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = suggestion.suggestedTitleFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${suggestion.suggestedCycle.labelFa} • حوالی روز ${dueDayFa}م • $amountFmt",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recurring_pattern_dismiss_btn_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "نادیده گرفتن پیشنهاد",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TarazinoStatusPill(
                    text = "اطمینان $confidenceFa٪",
                    accentColor = confidenceColor
                )
                TarazinoStatusPill(
                    text = suggestion.sourceType.badgeFa,
                    accentColor = sourceColor
                )
                TarazinoStatusPill(
                    text = "اثر ۱۲ ماهه: $annualFmt",
                    accentColor = ext.heroAccent
                )
            }

            Text(
                text = suggestion.reasonFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (suggestion.evidenceDatesJalali.isNotEmpty()) {
                val datesFa = suggestion.evidenceDatesJalali
                    .joinToString(" ، ") { PersianCurrencyEngine.toPersianDigits(it) }
                Text(
                    text = "سوابق شناسایی‌شده: $datesFa",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .testTag("recurring_pattern_accept_btn_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddTask,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    TarazinoAutoSizeText(
                        text = "افزودن خودکار به قبوض",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        minFontSize = 9.sp
                    )
                }

                OutlinedButton(
                    onClick = onCustomize,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .minimumInteractiveComponentSize()
                        .testTag("recurring_pattern_customize_btn_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    TarazinoAutoSizeText(
                        text = "ویرایش و ثبت",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        minFontSize = 9.sp
                    )
                }
            }
        }
    }
}

/**
 * Compact automated discovery banner shown on the Dashboard whenever the local database scanner
 * detects unrecorded recurring transaction patterns, offering 1-tap navigation to review & add.
 */
@Composable
fun DashboardRecurringPatternNudgeBanner(
    report: RecurringPatternDetectionReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onReviewAndAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!report.hasActionableSuggestions) return
    val ext = LocalTarazinoColors.current
    val countFa = PersianCurrencyEngine.toPersianDigits(report.suggestions.size.toString())
    val annualFmt = PersianCurrencyEngine.formatAmount(
        amountToman = report.totalUnrecordedAnnualImpactToman,
        unit = currencyUnit,
        includeUnit = true,
        privacyMasked = privacyMasked
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.heroAccent.copy(alpha = if (ext.isDark) 0.14f else 0.10f),
        border = BorderStroke(0.95.dp, ext.heroAccent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onReviewAndAddClick)
            .testTag("dashboard_recurring_pattern_nudge_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ext.heroAccent.copy(alpha = 0.18f))
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = ext.heroAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$countFa الگوی تراکنش تکراری جدید کشف شد",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "اثر پیش‌بینی سالانه: $annualFmt • برای افزودن به قبوض دوره‌ای لمس کنید",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.heroAccent,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "بررسی",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
