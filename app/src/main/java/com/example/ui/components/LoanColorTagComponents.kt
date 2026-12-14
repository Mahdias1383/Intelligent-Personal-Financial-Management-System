package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.LoanOwnershipScope
import com.example.data.ObligationEntity
import com.example.domain.LoanColorTagEngine
import com.example.domain.LoanColorTagFilter
import com.example.domain.LoanColorTagPortfolioBreakdown
import com.example.domain.ResolvedLoanColorTag
import com.example.ui.theme.LocalTarazinoColors

fun loanOwnershipScopeIcon(scope: LoanOwnershipScope): ImageVector = when (scope) {
    LoanOwnershipScope.PERSONAL -> Icons.Default.Person
    LoanOwnershipScope.BUSINESS -> Icons.Default.BusinessCenter
    LoanOwnershipScope.SHARED -> Icons.Default.Groups
    LoanOwnershipScope.CUSTOM -> Icons.AutoMirrored.Filled.Label
}

/**
 * High-contrast color tag & custom label pill displayed on every active loan card and detail header.
 * Tapping the badge launches the 1-tap [LoanColorTagEditorDialog] to customize the loan's color & label.
 */
@Composable
fun LoanColorTagBadge(
    tag: ResolvedLoanColorTag,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    showEditCue: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    val accent = Color(tag.colorHex)
    val bgAlpha = if (ext.isDark) 0.24f else 0.14f
    val borderAlpha = if (ext.isDark) 0.58f else 0.42f

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = bgAlpha),
        border = BorderStroke(1.dp, accent.copy(alpha = borderAlpha)),
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 11.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 7.dp else 8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Icon(
                imageVector = loanOwnershipScopeIcon(tag.scope),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = tag.labelFa,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showEditCue && onClick != null) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = "تغییر رنگ و برچسب وام",
                    tint = accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Interactive horizontal pill bar placed above the active loans list to filter & compare
 * Personal obligations vs. Business debts vs. Shared debts vs. any custom user-created labels.
 */
@Composable
fun LoanColorTagFilterStrip(
    breakdown: LoanColorTagPortfolioBreakdown,
    selectedFilter: LoanColorTagFilter,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onSelectFilter: (LoanColorTagFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("loan_color_tag_filter_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TagScopeFilterPill(
                label = "همه برچسب‌ها",
                count = breakdown.totalActiveLoansCount,
                accentColor = MaterialTheme.colorScheme.primary,
                icon = Icons.Default.Style,
                selected = selectedFilter is LoanColorTagFilter.All,
                onClick = { onSelectFilter(LoanColorTagFilter.All) },
                testTagName = "loan_tag_filter_all"
            )

            TagScopeFilterPill(
                label = LoanOwnershipScope.PERSONAL.labelFa,
                count = breakdown.personalCount,
                accentColor = Color(LoanOwnershipScope.PERSONAL.defaultColorHex),
                icon = loanOwnershipScopeIcon(LoanOwnershipScope.PERSONAL),
                selected = selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.PERSONAL,
                onClick = {
                    val next = if (selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.PERSONAL) {
                        LoanColorTagFilter.All
                    } else {
                        LoanColorTagFilter.ByScope(LoanOwnershipScope.PERSONAL)
                    }
                    onSelectFilter(next)
                },
                testTagName = "loan_tag_filter_personal"
            )

            TagScopeFilterPill(
                label = LoanOwnershipScope.BUSINESS.labelFa,
                count = breakdown.businessCount,
                accentColor = Color(LoanOwnershipScope.BUSINESS.defaultColorHex),
                icon = loanOwnershipScopeIcon(LoanOwnershipScope.BUSINESS),
                selected = selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.BUSINESS,
                onClick = {
                    val next = if (selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.BUSINESS) {
                        LoanColorTagFilter.All
                    } else {
                        LoanColorTagFilter.ByScope(LoanOwnershipScope.BUSINESS)
                    }
                    onSelectFilter(next)
                },
                testTagName = "loan_tag_filter_business"
            )

            TagScopeFilterPill(
                label = LoanOwnershipScope.SHARED.labelFa,
                count = breakdown.sharedCount,
                accentColor = Color(LoanOwnershipScope.SHARED.defaultColorHex),
                icon = loanOwnershipScopeIcon(LoanOwnershipScope.SHARED),
                selected = selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.SHARED,
                onClick = {
                    val next = if (selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.SHARED) {
                        LoanColorTagFilter.All
                    } else {
                        LoanColorTagFilter.ByScope(LoanOwnershipScope.SHARED)
                    }
                    onSelectFilter(next)
                },
                testTagName = "loan_tag_filter_shared"
            )

            if (breakdown.customTaggedCount > 0) {
                TagScopeFilterPill(
                    label = LoanOwnershipScope.CUSTOM.labelFa,
                    count = breakdown.customTaggedCount,
                    accentColor = Color(LoanOwnershipScope.CUSTOM.defaultColorHex),
                    icon = loanOwnershipScopeIcon(LoanOwnershipScope.CUSTOM),
                    selected = selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.CUSTOM,
                    onClick = {
                        val next = if (selectedFilter is LoanColorTagFilter.ByScope && selectedFilter.scope == LoanOwnershipScope.CUSTOM) {
                            LoanColorTagFilter.All
                        } else {
                            LoanColorTagFilter.ByScope(LoanOwnershipScope.CUSTOM)
                        }
                        onSelectFilter(next)
                    },
                    testTagName = "loan_tag_filter_custom_scope"
                )
            }

            // Dynamic chips for every distinct user-typed custom label
            breakdown.distinctCustomLabels.forEach { customChip ->
                val isSelected = selectedFilter is LoanColorTagFilter.ByCustomLabel &&
                    selectedFilter.normalizedLabel == customChip.normalizedLabel
                TagScopeFilterPill(
                    label = customChip.displayLabel,
                    count = customChip.activeLoansCount,
                    accentColor = Color(customChip.colorHex),
                    icon = Icons.AutoMirrored.Filled.Label,
                    selected = isSelected,
                    onClick = {
                        val next = if (isSelected) {
                            LoanColorTagFilter.All
                        } else {
                            LoanColorTagFilter.ByCustomLabel(
                                normalizedLabel = customChip.normalizedLabel,
                                displayLabel = customChip.displayLabel
                            )
                        }
                        onSelectFilter(next)
                    },
                    testTagName = "loan_tag_filter_label_${customChip.normalizedLabel}"
                )
            }
        }

        // Compact Ownership Split Summary (when there is at least one Business or Shared debt)
        if (breakdown.businessCount > 0 || breakdown.sharedCount > 0 || breakdown.distinctCustomLabels.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.8.dp, ext.cardBorderTop.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TagBalanceMiniStat(
                        label = "شخصی",
                        amountToman = breakdown.personalRemainingToman,
                        accent = Color(LoanOwnershipScope.PERSONAL.defaultColorHex),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked
                    )
                    TagBalanceMiniStat(
                        label = "کسب‌وکار",
                        amountToman = breakdown.businessRemainingToman,
                        accent = Color(LoanOwnershipScope.BUSINESS.defaultColorHex),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked
                    )
                    TagBalanceMiniStat(
                        label = "مشترک",
                        amountToman = breakdown.sharedRemainingToman,
                        accent = Color(LoanOwnershipScope.SHARED.defaultColorHex),
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked
                    )
                }
            }
        }
    }
}

@Composable
private fun TagScopeFilterPill(
    label: String,
    count: Int,
    accentColor: Color,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor else accentColor.copy(alpha = 0.09f),
        label = "tag_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else accentColor,
        label = "tag_pill_fg"
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (selected) 1.3.dp else 0.9.dp,
            color = if (selected) accentColor else accentColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else accentColor)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
            Surface(
                shape = CircleShape,
                color = if (selected) Color.White.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = PersianCurrencyEngine.toPersianDigits(count.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun TagBalanceMiniStat(
    label: String,
    amountToman: Long,
    accent: Color,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (privacyMasked) {
                "••••"
            } else {
                PersianCurrencyEngine.formatCompactAmount(amountToman, currencyUnit, includeUnit = true)
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
    }
}

/**
 * Reusable inline custom color tag & label selector embedded in both [LoanColorTagEditorDialog],
 * [EditObligationDetailsModal], and [StepByStepObligationWizardModal].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanColorTagInlinePicker(
    selectedScope: LoanOwnershipScope,
    customLabel: String,
    selectedColorHex: Long,
    onSelectScope: (LoanOwnershipScope) -> Unit,
    onChangeCustomLabel: (String) -> Unit,
    onSelectColorHex: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveColor = Color(
        if (selectedColorHex != 0L) LoanColorTagEngine.sanitizeOpaqueColor(selectedColorHex)
        else selectedScope.defaultColorHex
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Ownership Scope Selector (Personal / Business / Shared / Custom)
        Text(
            text = "نوع مالکیت / برچسب اصلی وام:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            LoanOwnershipScope.entries.forEach { scope ->
                val isSelected = selectedScope == scope
                val scopeColor = Color(scope.defaultColorHex)
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) scopeColor else scopeColor.copy(alpha = 0.10f),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 0.9.dp,
                        color = if (isSelected) scopeColor else scopeColor.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(13.dp))
                        .clickable {
                            onSelectScope(scope)
                            onSelectColorHex(scope.defaultColorHex)
                        }
                        .testTag("loan_tag_scope_${scope.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = loanOwnershipScopeIcon(scope),
                            contentDescription = null,
                            tint = if (isSelected) Color.White else scopeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = scope.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else scopeColor
                        )
                    }
                }
            }
        }

        // 2. Quick Starter Label Presets (1-tap fill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LoanColorTagEngine.QUICK_TAG_PRESETS.forEach { preset ->
                val presetColor = Color(preset.colorHex)
                val isActivePreset = LoanColorTagEngine.normalizeTagLabel(customLabel) ==
                    LoanColorTagEngine.normalizeTagLabel(preset.labelFa)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActivePreset) presetColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (isActivePreset) presetColor else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectScope(preset.scope)
                            onChangeCustomLabel(preset.labelFa)
                            onSelectColorHex(preset.colorHex)
                        }
                        .testTag("loan_tag_preset_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(presetColor)
                        )
                        Text(
                            text = preset.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = if (isActivePreset) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 3. Custom Label Text Input
        OutlinedTextField(
            value = customLabel,
            onValueChange = { next ->
                if (next.length <= LoanColorTagEngine.MAX_TAG_LABEL_LENGTH) {
                    onChangeCustomLabel(next)
                }
            },
            label = { Text("برچسب دلخواه (مثلاً: شراکت فروشگاه، خانوادگی، پروژه)") },
            placeholder = { Text(selectedScope.labelFa) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = {
                if (customLabel.isNotBlank()) {
                    IconButton(onClick = { onChangeCustomLabel("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "پاک کردن برچسب",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("loan_tag_custom_label_input")
        )

        // 4. 12-Color Custom Tag Swatch Palette
        Text(
            text = "رنگ اختصاصی تگ وام:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LoanColorTagEngine.COLOR_PALETTE.forEach { swatch ->
                val swatchColor = Color(swatch.colorHex)
                val effectiveHex = if (selectedColorHex != 0L) {
                    LoanColorTagEngine.sanitizeOpaqueColor(selectedColorHex)
                } else {
                    selectedScope.defaultColorHex
                }
                val isSelected = effectiveHex == swatch.colorHex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColorHex(swatch.colorHex) }
                        .testTag("loan_tag_color_swatch_${swatch.id}")
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = swatch.labelFa,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Live Preview Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(effectiveColor.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "پیش‌نمایش برچسب روی کارت:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LoanColorTagBadge(
                tag = ResolvedLoanColorTag(
                    scope = selectedScope,
                    labelFa = LoanColorTagEngine.sanitizeTagLabel(customLabel).ifBlank { selectedScope.labelFa },
                    colorHex = if (selectedColorHex != 0L) {
                        LoanColorTagEngine.sanitizeOpaqueColor(selectedColorHex)
                    } else {
                        selectedScope.defaultColorHex
                    },
                    isExplicitCustomLabel = customLabel.isNotBlank(),
                    isExplicitCustomColor = selectedColorHex != 0L
                ),
                compact = false
            )
        }
    }
}

/**
 * Dedicated 1-Tap Quick Editor Dialog for assigning or updating a loan's custom color tag
 * and custom label directly from any active loan card or loan detail header.
 */
@Composable
fun LoanColorTagEditorDialog(
    obligation: ObligationEntity,
    onDismiss: () -> Unit,
    onSave: (scope: LoanOwnershipScope, customLabel: String, colorHex: Long) -> Unit
) {
    val resolvedInitial = remember(obligation) { LoanColorTagEngine.resolveTag(obligation) }
    var selectedScope by remember(obligation.id) { mutableStateOf(resolvedInitial.scope) }
    var customLabel by remember(obligation.id) { mutableStateOf(obligation.customTagLabel) }
    var selectedColorHex by remember(obligation.id) { mutableLongStateOf(resolvedInitial.colorHex) }

    val activeAccent = Color(
        if (selectedColorHex != 0L) LoanColorTagEngine.sanitizeOpaqueColor(selectedColorHex)
        else selectedScope.defaultColorHex
    )

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = activeAccent.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 470.dp)
                .imePadding()
                .padding(vertical = 12.dp)
                .testTag("loan_color_tag_editor_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "loan_color_tag_editor_body") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                TarazinoIconBadge(
                                    icon = Icons.Default.Palette,
                                    accentColor = activeAccent,
                                    size = 38.dp,
                                    iconSize = 20.dp
                                )
                                Column {
                                    Text(
                                        text = "برچسب رنگی و عنوان سفارشی وام",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = obligation.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن"
                                )
                            }
                        }

                        LoanColorTagInlinePicker(
                            selectedScope = selectedScope,
                            customLabel = customLabel,
                            selectedColorHex = selectedColorHex,
                            onSelectScope = { selectedScope = it },
                            onChangeCustomLabel = { customLabel = it },
                            onSelectColorHex = { selectedColorHex = it }
                        )

                        Spacer(Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedScope = LoanOwnershipScope.PERSONAL
                                    customLabel = ""
                                    selectedColorHex = LoanOwnershipScope.PERSONAL.defaultColorHex
                                },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("پیش‌فرض", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    onSave(selectedScope, customLabel, selectedColorHex)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = activeAccent),
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("loan_tag_editor_save_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "ذخیره برچسب رنگی",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
