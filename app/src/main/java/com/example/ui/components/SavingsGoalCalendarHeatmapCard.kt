package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.SavingsGoalHeatmapEngine
import com.example.domain.SavingsGoalHeatmapReport
import com.example.domain.SavingsHeatmapFilterMode
import com.example.domain.SavingsHeatmapIntensityLevel
import com.example.domain.SavingsHeatmapMonthCell
import com.example.domain.SavingsHeatmapSeasonRow
import com.example.domain.SavingsHeatmapViewMode
import com.example.domain.SavingsHeatmapYearRow
import com.example.ui.TarazinoUiState
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.abs

/**
 * Interactive Calendar-Based Savings Goal Consistency Heatmap View.
 *
 * Visually distinguishes months where savings goals were consistently met/exceeded (luminous emerald)
 * versus months of lower activity (amber/coral) across a 4-season (4×3) Shamsi calendar grid
 * and a multi-year (Years × 12 Months) comparison matrix, complete with filter chips,
 * 5-tier heat legend, streak telemetry, and a live month drill-down inspector.
 */
@Composable
fun SavingsGoalCalendarHeatmapCard(
    uiState: TarazinoUiState,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenBudgetTracker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }
    val todayParsed = remember(todayJalali) { JalaliCalendarEngine.parseJalali(todayJalali) }

    var selectedYear by remember { mutableIntStateOf(todayParsed.year) }
    var viewMode by remember { mutableStateOf(SavingsHeatmapViewMode.SEASONAL_CALENDAR) }
    var filterMode by remember { mutableStateOf(SavingsHeatmapFilterMode.ALL_MONTHS) }

    val report: SavingsGoalHeatmapReport = remember(
        selectedYear,
        uiState.budgetCategories,
        uiState.obligations,
        uiState.installments,
        uiState.counterparties,
        uiState.recurringBills,
        uiState.events,
        uiState.savingsGoals,
        uiState.preferences.monthlyIncomeToman,
        uiState.preferences.monthlySavingsTargetToman,
        uiState.preferences.monthlySavingsSavedToman,
        todayJalali
    ) {
        SavingsGoalHeatmapEngine.buildHeatmapReport(
            selectedYear = selectedYear,
            budgetCategories = uiState.budgetCategories,
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            recurringBills = uiState.recurringBills,
            events = uiState.events,
            savingsGoals = uiState.savingsGoals,
            monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
            monthlySavingsTargetToman = uiState.preferences.monthlySavingsTargetToman,
            currentMonthRecordedSavingsToman = uiState.preferences.monthlySavingsSavedToman,
            todayJalali = todayJalali
        )
    }

    val defaultSelectedMonth = remember(report.selectedYear, report.monthCells) {
        report.monthCells.firstOrNull { it.isCurrentMonth }?.month
            ?: report.monthCells.lastOrNull { it.hasRecordedActivity }?.month
            ?: 1
    }
    var selectedMonthNumber by remember(report.selectedYear) {
        mutableIntStateOf(defaultSelectedMonth)
    }
    val focusedCell = report.monthCells.getOrNull((selectedMonthNumber - 1).coerceIn(0, 11))

    val yearIdx = report.availableYears.indexOf(selectedYear)
    val canStepPrevYear = yearIdx > 0
    val canStepNextYear = yearIdx in 0 until (report.availableYears.size - 1)

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = ext.positive.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("savings_calendar_heatmap_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =====================================================================
            // 1. HEADER & SHAMSI YEAR STEPPER
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Default.Savings,
                        accentColor = ext.positive,
                        size = 42.dp,
                        iconSize = 21.dp,
                        cornerRadius = 14.dp
                    )
                    Column {
                        Text(
                            text = "نقشه حرارتی ثبات پس‌انداز",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ماه‌های تحقق پیوسته هدف در برابر ماه‌های کم‌فعالیت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact Year Stepper Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (canStepPrevYear) selectedYear = report.availableYears[yearIdx - 1]
                            },
                            enabled = canStepPrevYear,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("savings_heatmap_prev_year_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "سال قبل",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = PersianCurrencyEngine.toPersianDigits(selectedYear.toString()),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                if (canStepNextYear) selectedYear = report.availableYears[yearIdx + 1]
                            },
                            enabled = canStepNextYear,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("savings_heatmap_next_year_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "سال بعد",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 2. THREE-PILL CONSISTENCY TELEMETRY STRIP
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeatmapKpiTile(
                    icon = Icons.Default.CheckCircle,
                    accentColor = ext.positive,
                    label = "هدف محقق‌شده",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.goalsMetMonthsCount.toString())} ماه",
                    subValue = "${PersianCurrencyEngine.toPersianDigits(report.consistencyRatePercent.toString())}٪ ثبات",
                    modifier = Modifier.weight(1f)
                )
                HeatmapKpiTile(
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    accentColor = ext.warning,
                    label = "کم‌فعالیت",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.lowerActivityMonthsCount.toString())} ماه",
                    subValue = if (report.lowActivityMonthsCount > 0) {
                        "${PersianCurrencyEngine.toPersianDigits(report.lowActivityMonthsCount.toString())} ماه افت شدید"
                    } else {
                        "بدون افت شدید"
                    },
                    modifier = Modifier.weight(1f)
                )
                HeatmapKpiTile(
                    icon = Icons.Default.LocalFireDepartment,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    label = "بهترین زنجیره",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.longestMetStreakMonths.toString())} ماه",
                    subValue = "زنجیره فعلی: ${PersianCurrencyEngine.toPersianDigits(report.currentMetStreakMonths.toString())}",
                    modifier = Modifier.weight(1f)
                )
            }

            // =====================================================================
            // 3. VIEW MODE SWITCHER (SEASONAL CALENDAR vs MULTI-YEAR MATRIX) + FILTER CHIPS
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SavingsHeatmapViewMode.entries.forEach { mode ->
                    val selected = viewMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            ext.positive.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) ext.positive.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewMode = mode }
                            .testTag("savings_heatmap_view_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (mode == SavingsHeatmapViewMode.SEASONAL_CALENDAR) {
                                    Icons.Default.CalendarMonth
                                } else {
                                    Icons.Default.GridView
                                },
                                contentDescription = mode.labelFa,
                                tint = if (selected) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mode.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SavingsHeatmapFilterMode.entries.forEach { mode ->
                    val selected = filterMode == mode
                    val chipAccent = when (mode) {
                        SavingsHeatmapFilterMode.ALL_MONTHS -> MaterialTheme.colorScheme.primary
                        SavingsHeatmapFilterMode.GOALS_MET_ONLY -> ext.positive
                        SavingsHeatmapFilterMode.LOWER_ACTIVITY_ONLY -> ext.warning
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { filterMode = mode },
                        label = {
                            Text(
                                text = mode.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipAccent.copy(alpha = 0.16f),
                            selectedLabelColor = chipAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("savings_heatmap_filter_${mode.name.lowercase()}")
                    )
                }
            }

            // =====================================================================
            // 4. 5-TIER HEAT INTENSITY LEGEND BAR
            // =====================================================================
            SavingsHeatmapLegendBar()

            // =====================================================================
            // 5. CALENDAR HEATMAP BODY (EMPTY STATE OR SEASONAL / MULTI-YEAR MATRIX)
            // =====================================================================
            if (!report.hasAnyRecordedData) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ViewModule,
                            contentDescription = null,
                            tint = ext.positive,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "داده‌ای برای سال ${PersianCurrencyEngine.toPersianDigits(selectedYear.toString())} ثبت نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = report.headlineInsightFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (onOpenBudgetTracker != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onOpenBudgetTracker,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.positive,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("savings_heatmap_empty_cta_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PieChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تنظیم بودجه و اهداف پس‌انداز",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                when (viewMode) {
                    SavingsHeatmapViewMode.SEASONAL_CALENDAR -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.testTag("savings_heatmap_seasonal_grid")
                        ) {
                            report.seasonRows.forEach { seasonRow ->
                                SeasonalHeatmapRowCard(
                                    seasonRow = seasonRow,
                                    selectedMonthNumber = selectedMonthNumber,
                                    filterMode = filterMode,
                                    onSelectMonth = { selectedMonthNumber = it }
                                )
                            }
                        }
                    }

                    SavingsHeatmapViewMode.MULTI_YEAR_MATRIX -> {
                        MultiYearCalendarHeatmapMatrix(
                            yearRows = report.multiYearRows,
                            selectedYear = selectedYear,
                            selectedMonthNumber = selectedMonthNumber,
                            filterMode = filterMode,
                            onSelectYearAndMonth = { yr, mo ->
                                selectedYear = yr
                                selectedMonthNumber = mo
                            }
                        )
                    }
                }

                // =====================================================================
                // 6. SELECTED MONTH DRILL-DOWN INSPECTOR
                // =====================================================================
                if (focusedCell != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    SelectedHeatmapMonthInspector(
                        cell = focusedCell,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        onOpenBudgetTracker = onOpenBudgetTracker
                    )
                }

                // Headline Insight Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.headlineInsightFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapKpiTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    label: String,
    value: String,
    subValue: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = accentColor.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavingsHeatmapLegendBar() {
    val ext = LocalTarazinoColors.current
    val levels = listOf(
        SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING to "خالی",
        SavingsHeatmapIntensityLevel.LOW_ACTIVITY to "کم‌فعالیت",
        SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY to "متوسط",
        SavingsHeatmapIntensityLevel.GOAL_MET to "محقق‌شده",
        SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED to "ممتاز"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "شدت تحقق:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            levels.forEach { (level, caption) ->
                val swatch = resolveHeatmapCellFill(level, ext.isDark, ext.positive, ext.warning, ext.danger)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(swatch)
                            .border(
                                width = 0.6.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(3.dp)
                            )
                    )
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonalHeatmapRowCard(
    seasonRow: SavingsHeatmapSeasonRow,
    selectedMonthNumber: Int,
    filterMode: SavingsHeatmapFilterMode,
    onSelectMonth: (Int) -> Unit
) {
    val ext = LocalTarazinoColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = seasonRow.titleFa,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (seasonRow.evaluatedCount > 0) {
                Text(
                    text = "${PersianCurrencyEngine.toPersianDigits(seasonRow.goalsMetCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(seasonRow.evaluatedCount.toString())} ماه محقق • میانگین ${PersianCurrencyEngine.toPersianDigits(seasonRow.averageAttainmentPercent.toString())}٪",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (seasonRow.goalsMetCount == seasonRow.evaluatedCount) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "بدون داده ثبت‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            seasonRow.months.forEach { cell ->
                val isSelected = cell.month == selectedMonthNumber
                val matchesFilter = cell.matchesFilter(filterMode)
                val targetAlpha = if (matchesFilter) 1f else 0.26f
                val animatedAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    label = "heatmap_cell_alpha"
                )
                val cellBg by animateColorAsState(
                    targetValue = resolveHeatmapCellFill(
                        level = cell.intensityLevel,
                        isDark = ext.isDark,
                        positive = ext.positive,
                        warning = ext.warning,
                        danger = ext.danger
                    ),
                    label = "heatmap_cell_bg"
                )
                val contentTint = resolveHeatmapCellContentColor(
                    level = cell.intensityLevel,
                    isDark = ext.isDark,
                    onSurface = MaterialTheme.colorScheme.onSurface,
                    onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val borderColor = when {
                    isSelected -> MaterialTheme.colorScheme.onSurface
                    cell.isCurrentMonth -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cellBg,
                    border = BorderStroke(
                        width = if (isSelected || cell.isCurrentMonth) 2.dp else 1.dp,
                        color = borderColor
                    ),
                    shadowElevation = if (isSelected) 4.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(78.dp)
                        .alpha(animatedAlpha)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMonth(cell.month) }
                        .testTag("savings_heatmap_month_${cell.month}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cell.monthNameFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cell.intensityLevel == SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "فراتر از هدف",
                                    tint = contentTint,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else if (cell.intensityLevel == SavingsHeatmapIntensityLevel.GOAL_MET) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "محقق‌شده",
                                    tint = contentTint,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else if (cell.isCurrentMonth) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        Text(
                            text = if (cell.hasRecordedActivity) {
                                "${PersianCurrencyEngine.toPersianDigits(cell.goalAttainmentPercent.toString())}٪"
                            } else if (cell.isFutureMonth) {
                                "آتی"
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = contentTint
                        )

                        Text(
                            text = if (cell.isCurrentMonth) "ماه جاری" else cell.intensityLevel.shortLabelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = contentTint.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiYearCalendarHeatmapMatrix(
    yearRows: List<SavingsHeatmapYearRow>,
    selectedYear: Int,
    selectedMonthNumber: Int,
    filterMode: SavingsHeatmapFilterMode,
    onSelectYearAndMonth: (year: Int, month: Int) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val shortMonths = remember {
        listOf("فرو", "ارد", "خرد", "تیر", "مرد", "شهر", "مهر", "آبا", "آذر", "دی", "بهم", "اسف")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("savings_heatmap_multi_year_matrix"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Month Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "سال",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(46.dp),
                textAlign = TextAlign.Center
            )
            shortMonths.forEach { m ->
                Text(
                    text = m,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(34.dp),
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = "ثبات",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.Center
            )
        }

        yearRows.forEach { yrRow ->
            val isYearSelected = yrRow.year == selectedYear
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = PersianCurrencyEngine.toPersianDigits(yrRow.year.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isYearSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (isYearSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(46.dp),
                    textAlign = TextAlign.Center
                )

                yrRow.cells.forEach { cell ->
                    val isSelectedCell = cell.year == selectedYear && cell.month == selectedMonthNumber
                    val matchesFilter = cell.matchesFilter(filterMode)
                    val cellColor = resolveHeatmapCellFill(
                        level = cell.intensityLevel,
                        isDark = ext.isDark,
                        positive = ext.positive,
                        warning = ext.warning,
                        danger = ext.danger
                    )
                    val cellTint = resolveHeatmapCellContentColor(
                        level = cell.intensityLevel,
                        isDark = ext.isDark,
                        onSurface = MaterialTheme.colorScheme.onSurface,
                        onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .alpha(if (matchesFilter) 1f else 0.25f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cellColor)
                            .border(
                                width = if (isSelectedCell) 2.dp else 0.8.dp,
                                color = if (isSelectedCell) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectYearAndMonth(cell.year, cell.month) }
                            .testTag("savings_heatmap_matrix_${cell.year}_${cell.month}")
                    ) {
                        Text(
                            text = if (cell.hasRecordedActivity) {
                                PersianCurrencyEngine.toPersianDigits(
                                    cell.goalAttainmentPercent.coerceAtMost(999).toString()
                                )
                            } else {
                                "·"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = cellTint,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = if (yrRow.evaluatedCount > 0) {
                        "${PersianCurrencyEngine.toPersianDigits(yrRow.consistencyRatePercent.toString())}٪"
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (yrRow.consistencyRatePercent >= 70) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SelectedHeatmapMonthInspector(
    cell: SavingsHeatmapMonthCell,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenBudgetTracker: (() -> Unit)?
) {
    val ext = LocalTarazinoColors.current
    val accent = when (cell.intensityLevel) {
        SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED,
        SavingsHeatmapIntensityLevel.GOAL_MET -> ext.positive
        SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY -> ext.warning
        SavingsHeatmapIntensityLevel.LOW_ACTIVITY -> ext.danger
        SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_heatmap_month_inspector")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${cell.monthNameFa} ${PersianCurrencyEngine.toPersianDigits(cell.year.toString())} (${cell.seasonTitleFa})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = cell.intensityLevel.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (cell.hasRecordedActivity) {
                            "${PersianCurrencyEngine.toPersianDigits(cell.goalAttainmentPercent.toString())}٪ تحقق"
                        } else {
                            cell.intensityLevel.shortLabelFa
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (cell.hasRecordedActivity) {
                val progress = (cell.goalAttainmentPercent / 100f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = accent.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "پس‌انداز واقعی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(cell.savingsToman, currencyUnit),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "هدف ماهانه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(cell.savingsTargetToman, currencyUnit),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (cell.gapToTargetToman >= 0L) "مازاد بر هدف" else "فاصله تا هدف",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val sign = if (cell.gapToTargetToman >= 0L) "+" else "-"
                        Text(
                            text = if (privacyMasked) {
                                "•••"
                            } else {
                                "$sign${PersianCurrencyEngine.formatCompactAmount(abs(cell.gapToTargetToman), currencyUnit)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (cell.gapToTargetToman >= 0L) ext.positive else ext.danger
                        )
                    }
                }
            }

            Text(
                text = cell.statusNoteFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (cell.isLowerActivity && onOpenBudgetTracker != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenBudgetTracker)
                        .testTag("savings_heatmap_improve_activity_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "بازبینی بودجه و تقویت پس‌انداز این ماه",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
            }
        }
    }
}

private fun resolveHeatmapCellFill(
    level: SavingsHeatmapIntensityLevel,
    isDark: Boolean,
    positive: Color,
    warning: Color,
    danger: Color
): Color = when (level) {
    SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED ->
        if (isDark) positive.copy(alpha = 0.85f) else positive
    SavingsHeatmapIntensityLevel.GOAL_MET ->
        if (isDark) positive.copy(alpha = 0.45f) else positive.copy(alpha = 0.28f)
    SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY ->
        if (isDark) warning.copy(alpha = 0.36f) else warning.copy(alpha = 0.24f)
    SavingsHeatmapIntensityLevel.LOW_ACTIVITY ->
        if (isDark) danger.copy(alpha = 0.34f) else danger.copy(alpha = 0.20f)
    SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING ->
        if (isDark) Color(0xFF232933) else Color(0xFFEAEFF5)
}

private fun resolveHeatmapCellContentColor(
    level: SavingsHeatmapIntensityLevel,
    isDark: Boolean,
    onSurface: Color,
    onSurfaceVariant: Color
): Color = when (level) {
    SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED -> Color.White
    SavingsHeatmapIntensityLevel.GOAL_MET -> if (isDark) Color.White else onSurface
    SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY -> onSurface
    SavingsHeatmapIntensityLevel.LOW_ACTIVITY -> onSurface
    SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING -> onSurfaceVariant
}
