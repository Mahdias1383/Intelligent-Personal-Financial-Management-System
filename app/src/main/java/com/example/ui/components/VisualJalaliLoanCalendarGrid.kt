package com.example.ui.components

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.ActiveLoanCalendarOption
import com.example.domain.JalaliActiveLoansMonthCalendar
import com.example.domain.JalaliLoanCalendarDayCell
import com.example.domain.LoanCustomCategoryEngine
import com.example.domain.LoanDueMilestoneType
import com.example.ui.theme.LocalTarazinoColors

/**
 * Month switcher bar (`ماه قبل` / `امروز` / `ماه بعد`) for the Visual Jalali Loan Calendar.
 */
@Composable
internal fun JalaliLoanCalendarMonthHeader(
    monthTitleFa: String,
    activeLoansCount: Int,
    monthScheduledPaymentsCount: Int,
    onPreviousMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onNextMonth: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.42f else 0.62f),
        border = BorderStroke(0.85.dp, ext.cardBorderTop),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("jalali_loan_cal_prev_month_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "ماه قبل",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = monthTitleFa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${PersianCurrencyEngine.toPersianDigits(activeLoansCount.toString())} وام فعال • ${
                        PersianCurrencyEngine.toPersianDigits(monthScheduledPaymentsCount.toString())
                    } قسط در این ماه",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier
                        .tarazinoPressScale(scaleDown = 0.94f, onClick = onJumpToday)
                        .testTag("jalali_loan_cal_today_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Today,
                            contentDescription = "پرش به امروز",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "امروز",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("jalali_loan_cal_next_month_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "ماه بعد",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Filter chips allowing users to view all active loans together or isolate a single active loan.
 */
@Composable
internal fun ActiveLoansCalendarFilterRow(
    options: List<ActiveLoanCalendarOption>,
    selectedObligationId: Long?,
    onSelectObligationId: (Long?) -> Unit
) {
    val ext = LocalTarazinoColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("jalali_loan_cal_loan_filter_row")
    ) {
        val allSelected = selectedObligationId == null
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
            border = BorderStroke(0.9.dp, if (allSelected) MaterialTheme.colorScheme.primary else ext.cardBorderTop),
            modifier = Modifier
                .tarazinoPressScale(scaleDown = 0.95f, onClick = { onSelectObligationId(null) })
                .testTag("jalali_loan_cal_filter_all")
        ) {
            Text(
                text = "همه وام‌های فعال (${PersianCurrencyEngine.toPersianDigits(options.size.toString())})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (allSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }

        options.forEach { opt ->
            val isSelected = selectedObligationId == opt.obligationId
            val accent = Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(opt.category.colorHex))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) accent.copy(alpha = if (ext.isDark) 0.28f else 0.16f)
                else MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.8f else 0.96f),
                border = BorderStroke(if (isSelected) 1.4.dp else 0.85.dp, if (isSelected) accent else accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .tarazinoPressScale(
                        scaleDown = 0.95f,
                        onClick = { onSelectObligationId(if (isSelected) null else opt.obligationId) }
                    )
                    .testTag("jalali_loan_cal_filter_loan_${opt.obligationId}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = opt.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) (if (ext.isDark) Color.White else accent) else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Compact visual legend explaining payment dots, milestone markers, overdue rings, and paid checkmarks.
 */
@Composable
internal fun JalaliLoanCalendarLegendRow() {
    val ext = LocalTarazinoColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        LegendChip(
            dotColor = MaterialTheme.colorScheme.primary,
            label = "سررسید قسط (رنگ دسته)"
        )
        LegendIconChip(
            icon = Icons.Default.EmojiEvents,
            tint = ext.warning,
            label = "مایلستون تسویه / نیمه‌راه"
        )
        LegendChip(
            dotColor = ext.danger,
            label = "قسط معوقه"
        )
        LegendIconChip(
            icon = Icons.Default.CheckCircle,
            tint = ext.positive,
            label = "تسویه‌شده"
        )
    }
}

@Composable
private fun LegendChip(dotColor: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * 7-column Saturday-first Persian Jalali Month Grid highlighting scheduled loan payment dates
 * and due milestones with custom category color markers.
 */
@Composable
internal fun JalaliLoanCalendarMonthGrid(
    calendar: JalaliActiveLoansMonthCalendar,
    selectedDateJalali: String?,
    onSelectDay: (JalaliLoanCalendarDayCell) -> Unit
) {
    val ext = LocalTarazinoColors.current

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("jalali_loan_cal_month_grid")
    ) {
        // Weekday header row (شنبه تا جمعه)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            JalaliCalendarEngine.WEEKDAY_SHORT.forEachIndexed { idx, shortName ->
                Text(
                    text = shortName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (idx == 6) ext.danger.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Build 7-column week rows including leading/trailing blanks
        val totalSlots = calendar.firstDayWeekdayOffset + calendar.days.size
        val numRows = (totalSlots + 6) / 7
        for (rowIdx in 0 until numRows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (colIdx in 0 until 7) {
                    val slotIdx = (rowIdx * 7) + colIdx
                    val dayIdx = slotIdx - calendar.firstDayWeekdayOffset
                    val cell = calendar.days.getOrNull(dayIdx)
                    if (cell == null) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        )
                    } else {
                        JalaliLoanCalendarDayTile(
                            cell = cell,
                            isSelected = cell.dateJalali == selectedDateJalali,
                            onClick = { onSelectDay(cell) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JalaliLoanCalendarDayTile(
    cell: JalaliLoanCalendarDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryCellColor = cell.accentColorHexes.firstOrNull()?.let {
        Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(it))
    } ?: primaryColor

    val bgColor = when {
        isSelected -> primaryColor.copy(alpha = if (ext.isDark) 0.28f else 0.16f)
        cell.hasOverdue -> ext.danger.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
        cell.hasMajorMilestone -> ext.warning.copy(alpha = if (ext.isDark) 0.22f else 0.14f)
        cell.hasUnpaidUpcoming -> primaryCellColor.copy(alpha = if (ext.isDark) 0.16f else 0.09f)
        cell.allPaidOnDay -> ext.positive.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.22f else 0.30f)
    }

    val borderColor = when {
        isSelected -> primaryColor
        cell.hasOverdue -> ext.danger.copy(alpha = 0.8f)
        cell.hasMajorMilestone -> ext.warning.copy(alpha = 0.85f)
        cell.isToday -> primaryColor.copy(alpha = 0.72f)
        cell.hasAnyActivity -> primaryCellColor.copy(alpha = 0.42f)
        else -> Color.Transparent
    }

    val borderWidth = when {
        isSelected -> 1.8.dp
        cell.hasOverdue || cell.hasMajorMilestone || cell.isToday -> 1.25.dp
        cell.hasAnyActivity -> 0.8.dp
        else -> 0.dp
    }

    val topMilestoneType = cell.milestones.firstOrNull { it.milestoneType.isMajor }?.milestoneType

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .testTag("jalali_loan_cal_day_${cell.dayOfMonth}")
    ) {
        // Milestone corner icon (Trophy for Final Payoff, Flag for Goal, Star for 50% Halfway)
        if (topMilestoneType != null) {
            Icon(
                imageVector = when (topMilestoneType) {
                    LoanDueMilestoneType.FINAL_PAYOFF -> Icons.Default.EmojiEvents
                    LoanDueMilestoneType.CUSTOM_GOAL_TARGET -> Icons.Default.Flag
                    else -> Icons.Default.Star
                },
                contentDescription = topMilestoneType.labelFa,
                tint = ext.warning,
                modifier = Modifier
                    .size(11.dp)
                    .align(Alignment.TopStart)
            )
        }

        // Day number centered-top
        Text(
            text = PersianCurrencyEngine.toPersianDigits(cell.dayOfMonth.toString()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected || cell.isToday || cell.hasAnyActivity) FontWeight.ExtraBold else FontWeight.Medium,
            color = when {
                cell.hasOverdue -> ext.danger
                isSelected || cell.isToday -> primaryColor
                cell.isFriday -> ext.danger.copy(alpha = 0.78f)
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.align(Alignment.Center)
        )

        // Bottom indicators: multi-loan custom category color dots OR green check when all paid
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 1.dp)
        ) {
            when {
                cell.allPaidOnDay && !cell.hasMajorMilestone -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "تسویه‌شده",
                        tint = ext.positive,
                        modifier = Modifier.size(10.dp)
                    )
                }
                cell.accentColorHexes.isNotEmpty() -> {
                    cell.accentColorHexes.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(if (cell.payments.size > 1) 5.5.dp else 6.5.dp)
                                .clip(CircleShape)
                                .background(Color(LoanCustomCategoryEngine.sanitizeOpaqueArgb(hex)))
                        )
                    }
                    if (cell.payments.size > 3) {
                        Text(
                            text = "+",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
