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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.ActiveDebtMilestonesTimelineEngine
import com.example.domain.ActiveDebtMilestonesTimelineReport
import com.example.domain.ActiveLoanPayoffSummary
import com.example.domain.DebtTimelineFilterMode
import com.example.domain.TimelineAccelerationMode
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.launch

private val TIMELINE_EXTRA_BUDGET_PRESETS = listOf(
    0L to "بدون مازاد",
    2_000_000L to "+۲ میلیون",
    5_000_000L to "+۵ میلیون",
    10_000_000L to "+۱۰ میلیون"
)

/**
 * Full-Screen RTL **Interactive Debt Payoff Milestones Timeline Modal**.
 *
 * Displays monthly milestones for every active debt, highlights the exact months when specific
 * loans reach zero balance, provides an interactive scrubbable remaining-balance chart, lets users
 * focus individual loans or filter to payoff-only months, and previews Snowball/Avalanche
 * extra-payment acceleration in real time.
 */
@Composable
fun DebtPayoffMilestonesTimelineModal(
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity> = emptyList(),
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    initialFocusObligationId: Long? = null,
    initialExtraMonthlyToman: Long = 0L,
    onQuickPayInstallment: (InstallmentEntity) -> Unit = {},
    onOpenObligation: (ObligationEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val primaryColor = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var accelerationMode by remember {
        mutableStateOf(
            if (initialExtraMonthlyToman > 0L) TimelineAccelerationMode.SNOWBALL
            else TimelineAccelerationMode.SCHEDULED
        )
    }
    var extraMonthlyToman by remember { mutableLongStateOf(initialExtraMonthlyToman.coerceAtLeast(0L)) }
    var filterMode by remember { mutableStateOf(DebtTimelineFilterMode.ALL_MONTHS) }
    var focusedObligationId by remember { mutableStateOf(initialFocusObligationId) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var scrubberSelectedIdx by remember { mutableIntStateOf(0) }
    var highlightedYearMonth by remember { mutableStateOf<String?>(null) }

    val report = remember(
        obligations,
        installments,
        counterparties,
        loanCategories,
        accelerationMode,
        extraMonthlyToman
    ) {
        ActiveDebtMilestonesTimelineEngine.buildTimelineReport(
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            loanCategories = loanCategories,
            accelerationMode = accelerationMode,
            extraMonthlyPaymentToman = extraMonthlyToman
        )
    }

    val filteredMilestones = remember(report, filterMode, focusedObligationId, selectedYear) {
        ActiveDebtMilestonesTimelineEngine.filterMilestones(
            report = report,
            filterMode = filterMode,
            focusedObligationId = focusedObligationId,
            selectedYear = selectedYear
        )
    }

    // Payoff milestone months & current month start expanded so payoff highlights are immediately visible
    var expandedYearMonths by remember(report.startYearMonth, accelerationMode, extraMonthlyToman) {
        mutableStateOf(
            report.monthlyMilestones
                .filter { it.isCurrentMonth || it.isPayoffMilestoneMonth || it.isDebtFreeMonth }
                .map { it.yearMonth }
                .toSet()
        )
    }

    LaunchedEffect(report.monthlyMilestones.size) {
        val nextPayoffIdx = report.nextLoanPayoff?.payoffMonthIndex ?: 0
        scrubberSelectedIdx = nextPayoffIdx.coerceIn(0, (report.monthlyMilestones.lastIndex).coerceAtLeast(0))
    }

    val obligationById = remember(obligations) { obligations.associateBy { it.id } }

    // Header items count before filteredMilestones inside LazyColumn:
    // 0: Hero Banner + Loan Ribbon, 1: Scrubber Chart, 2: Filters & Acceleration Controls
    val headerItemsCount = 3

    fun jumpToYearMonth(yearMonth: String) {
        highlightedYearMonth = yearMonth
        expandedYearMonths = expandedYearMonths + yearMonth
        val targetIdx = filteredMilestones.indexOfFirst { it.yearMonth == yearMonth }
        if (targetIdx >= 0) {
            scope.launch {
                listState.animateScrollToItem(headerItemsCount + targetIdx)
            }
        } else {
            // Reset filters if the target month was hidden by an active filter
            filterMode = DebtTimelineFilterMode.ALL_MONTHS
            selectedYear = null
            val fallbackIdx = report.monthlyMilestones.indexOfFirst { it.yearMonth == yearMonth }
            if (fallbackIdx >= 0) {
                scope.launch {
                    listState.animateScrollToItem(headerItemsCount + fallbackIdx)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .tarazinoAmbientBackdrop(
                        backgroundColor = MaterialTheme.colorScheme.background,
                        auroraPrimary = ext.auroraPrimary,
                        auroraSecondary = ext.auroraSecondary
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                ) {
                    // Top Modal Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = positiveColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, positiveColor.copy(alpha = 0.35f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Timeline,
                                        contentDescription = null,
                                        tint = positiveColor,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "خط زمانی تسویه بدهی‌ها",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (report.hasActiveDebts) {
                                        "${PersianCurrencyEngine.toPersianDigits(report.activeLoansCount.toString())} بدهی فعال • آزادی کامل در ${report.debtFreeMonthLabelFa}"
                                    } else {
                                        "تمام بدهی‌های شما تسویه شده است"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("debt_timeline_modal_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن خط زمانی"
                            )
                        }
                    }

                    if (!report.hasActiveDebts) {
                        EmptyDebtFreeTimelineState(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("debt_timeline_modal_list")
                        ) {
                            // 0: Hero Debt-Free Horizon Banner + Interactive Loan Payoff Ribbon
                            item(key = "timeline_hero_banner") {
                                TimelineHeroHorizonCard(
                                    report = report,
                                    focusedObligationId = focusedObligationId,
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    onTapLoanChip = { summary ->
                                        if (focusedObligationId == summary.obligation.id) {
                                            focusedObligationId = null
                                        } else {
                                            focusedObligationId = summary.obligation.id
                                            val idx = report.monthlyMilestones.indexOfFirst { it.yearMonth == summary.payoffYearMonth }
                                            if (idx >= 0) scrubberSelectedIdx = idx
                                            jumpToYearMonth(summary.payoffYearMonth)
                                        }
                                    }
                                )
                            }

                            // 1: Interactive Touch-Scrubbable Horizon Mini-Map
                            item(key = "timeline_scrubber_chart") {
                                DebtPayoffHorizonScrubberChart(
                                    report = report,
                                    selectedMonthIndex = scrubberSelectedIdx,
                                    onSelectMonthIndex = { idx -> scrubberSelectedIdx = idx },
                                    onJumpToSelectedMonth = { node -> jumpToYearMonth(node.yearMonth) },
                                    currencyUnit = currencyUnit,
                                    privacyMasked = privacyMasked
                                )
                            }

                            // 2: Filter Pills, Year Jumper, and Optional Extra-Payment Acceleration Controls
                            item(key = "timeline_controls_bar") {
                                TimelineFilterAndAccelerationPanel(
                                    report = report,
                                    filterMode = filterMode,
                                    selectedYear = selectedYear,
                                    focusedObligationId = focusedObligationId,
                                    accelerationMode = accelerationMode,
                                    extraMonthlyToman = extraMonthlyToman,
                                    onSelectFilterMode = { filterMode = it },
                                    onSelectYear = { selectedYear = it },
                                    onClearLoanFocus = { focusedObligationId = null },
                                    onSelectAccelerationMode = { newMode ->
                                        accelerationMode = newMode
                                        if (newMode == TimelineAccelerationMode.SCHEDULED) {
                                            extraMonthlyToman = 0L
                                        }
                                    },
                                    onSelectExtraBudget = { amount ->
                                        extraMonthlyToman = amount
                                        if (amount > 0L && accelerationMode == TimelineAccelerationMode.SCHEDULED) {
                                            accelerationMode = TimelineAccelerationMode.SNOWBALL
                                        }
                                    }
                                )
                            }

                            if (filteredMilestones.isEmpty()) {
                                item(key = "timeline_filtered_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FilterList,
                                                contentDescription = null,
                                                tint = primaryColor,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Text(
                                                text = "هیچ ماهی با فیلتر فعلی مطابقت ندارد",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = primaryColor.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        filterMode = DebtTimelineFilterMode.ALL_MONTHS
                                                        selectedYear = null
                                                        focusedObligationId = null
                                                    }
                                            ) {
                                                Text(
                                                    text = "نمایش همه ماه‌ها",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryColor,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = filteredMilestones,
                                    key = { _, item -> "${accelerationMode.name}_${extraMonthlyToman}_${item.yearMonth}" }
                                ) { idx, milestone ->
                                    DebtTimelineMonthMilestoneRow(
                                        milestone = milestone,
                                        isFirst = idx == 0,
                                        isLast = idx == filteredMilestones.lastIndex,
                                        isExpanded = milestone.yearMonth in expandedYearMonths,
                                        isHighlightedTarget = highlightedYearMonth == milestone.yearMonth,
                                        focusedObligationId = focusedObligationId,
                                        currencyUnit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        onToggleExpand = {
                                            expandedYearMonths = if (milestone.yearMonth in expandedYearMonths) {
                                                expandedYearMonths - milestone.yearMonth
                                            } else {
                                                expandedYearMonths + milestone.yearMonth
                                            }
                                            val fullIdx = report.monthlyMilestones.indexOfFirst { it.yearMonth == milestone.yearMonth }
                                            if (fullIdx >= 0) scrubberSelectedIdx = fullIdx
                                        },
                                        onQuickPayInstallment = onQuickPayInstallment,
                                        onOpenObligationById = { obId ->
                                            obligationById[obId]?.let { ob ->
                                                onDismiss()
                                                onOpenObligation(ob)
                                            }
                                        }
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

@Composable
private fun TimelineHeroHorizonCard(
    report: ActiveDebtMilestonesTimelineReport,
    focusedObligationId: Long?,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onTapLoanChip: (ActiveLoanPayoffSummary) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val positiveColor = ext.positive
    val goldColor = ext.warning
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, positiveColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debt_timeline_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            positiveColor.copy(alpha = 0.16f),
                            primaryColor.copy(alpha = 0.11f),
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = goldColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "افق آزادی کامل از بدهی",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = report.debtFreeMonthLabelFa,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = positiveColor
                    )
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits(report.totalMonthsToDebtFree.toString())} ماه تا صفر شدن کل بدهی‌ها",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (report.monthsSavedVsScheduled > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = positiveColor
                        ) {
                            Text(
                                text = "${PersianCurrencyEngine.toPersianDigits(report.monthsSavedVsScheduled.toString())} ماه صرفه‌جویی!",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "کل مانده فعال",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (privacyMasked) {
                                    "••••••"
                                } else {
                                    PersianCurrencyEngine.formatCompactAmount(report.totalRemainingDebtToman, currencyUnit, includeUnit = true)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Next Loan Payoff Spotlight
            report.nextLoanPayoff?.let { nextLoan ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(0.9.dp, Color(nextLoan.accentColorHex).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onTapLoanChip(nextLoan) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = null,
                                tint = Color(nextLoan.accentColorHex),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "نزدیک‌ترین تسویه کامل: ${nextLoan.obligation.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${nextLoan.payoffMonthLabelFa} (${ActiveDebtMilestonesTimelineEngine.formatMonthsCountdownFa(nextLoan.payoffMonthIndex)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = positiveColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text(
                            text = if (privacyMasked) {
                                "+••••/ماه"
                            } else {
                                "+${PersianCurrencyEngine.formatCompactAmount(nextLoan.typicalMonthlyPaymentToman, currencyUnit, includeUnit = true)}/ماه"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = positiveColor
                        )
                    }
                }
            }

            // Interactive Loan Payoff Ribbon (Tap to spotlight & jump to exact payoff month)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ترتیب تسویه وام‌های فعال (لمس برای پرش به ماه تسویه):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.loanPayoffSummaries.forEach { summary ->
                        val isSelected = focusedObligationId == summary.obligation.id
                        val accent = Color(summary.accentColorHex)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 0.9.dp,
                                color = if (isSelected) accent else accent.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onTapLoanChip(summary) }
                                .testTag("debt_timeline_loan_chip_${summary.obligation.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color.White else accent)
                                )
                                Column {
                                    Text(
                                        text = summary.obligation.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = summary.payoffMonthLabelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = if (isSelected) Color.White.copy(alpha = 0.9f) else accent,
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

@Composable
private fun TimelineFilterAndAccelerationPanel(
    report: ActiveDebtMilestonesTimelineReport,
    filterMode: DebtTimelineFilterMode,
    selectedYear: Int?,
    focusedObligationId: Long?,
    accelerationMode: TimelineAccelerationMode,
    extraMonthlyToman: Long,
    onSelectFilterMode: (DebtTimelineFilterMode) -> Unit,
    onSelectYear: (Int?) -> Unit,
    onClearLoanFocus: () -> Unit,
    onSelectAccelerationMode: (TimelineAccelerationMode) -> Unit,
    onSelectExtraBudget: (Long) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val positiveColor = ext.positive

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // View Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DebtTimelineFilterMode.entries.forEach { mode ->
                    val isSelected = filterMode == mode
                    val badgeSuffix = if (mode == DebtTimelineFilterMode.PAYOFF_MILESTONES_ONLY) {
                        " (${PersianCurrencyEngine.toPersianDigits(report.payoffMilestoneMonths.size.toString())})"
                    } else ""
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) primaryColor else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) primaryColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectFilterMode(mode) }
                            .testTag("debt_timeline_filter_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = "${mode.labelFa}$badgeSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }

                if (focusedObligationId != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.warning.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onClearLoanFocus)
                    ) {
                        Text(
                            text = "حذف تمرکز وام ✕",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.warning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Year Jumper Pills (when spanning multiple Jalali years)
            if (report.availableYears.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سال:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedYear == null) positiveColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.8.dp,
                            if (selectedYear == null) positiveColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectYear(null) }
                    ) {
                        Text(
                            text = "همه",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedYear == null) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    report.availableYears.forEach { yr ->
                        val isYrSel = selectedYear == yr
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isYrSel) positiveColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                0.8.dp,
                                if (isYrSel) positiveColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectYear(yr) }
                        ) {
                            Text(
                                text = PersianCurrencyEngine.toPersianDigits(yr.toString()),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isYrSel) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Optional Acceleration Preview Strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = positiveColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "شبیه‌سازی شتاب تسویه (جابه‌جایی ماه‌های تسویه):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimelineAccelerationMode.entries.forEach { mode ->
                        val isSel = accelerationMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) positiveColor else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                0.9.dp,
                                if (isSel) positiveColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectAccelerationMode(mode) }
                                .testTag("debt_timeline_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.shortBadgeFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (accelerationMode != TimelineAccelerationMode.SCHEDULED) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مازاد ماهانه:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TIMELINE_EXTRA_BUDGET_PRESETS.forEach { (amt, label) ->
                            val isSel = extraMonthlyToman == amt
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) primaryColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    0.9.dp,
                                    if (isSel) primaryColor else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectExtraBudget(amt) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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
private fun EmptyDebtFreeTimelineState(modifier: Modifier = Modifier) {
    val ext = LocalTarazinoColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = ext.positive.copy(alpha = 0.14f),
            border = BorderStroke(1.2.dp, ext.positive.copy(alpha = 0.4f)),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = ext.positive,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "شما هیچ بدهی فعالی ندارید!",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "با ثبت هر وام یا خرید اقساطی، نقاط عطف ماهانه و تاریخ دقیق تسویه هر بدهی به صورت خودکار روی این خط زمانی ترسیم می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
