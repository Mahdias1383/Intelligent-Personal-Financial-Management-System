package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.export.MonthlyFinancialPdfReportEngine
import com.example.export.MonthlyFinancialPdfReportPayload
import com.example.export.MonthlyReportSectionOptions
import com.example.ui.TarazinoUiState
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive Card & Live Preview Modal for generating a Persian Monthly Financial PDF Report
 * summarizing all Active Debts, Savings Progress, and Upcoming Payment Milestones for local sharing.
 */
@Composable
fun MonthlyFinancialPdfReportCard(
    uiState: TarazinoUiState,
    onSharePdfReport: (MonthlyFinancialPdfReportPayload) -> Unit,
    onOpenPdfLocally: (MonthlyFinancialPdfReportPayload) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled

    val todayParsed = remember { JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali()) }
    var selectedYear by remember { mutableIntStateOf(todayParsed.year) }
    var selectedMonth by remember { mutableIntStateOf(todayParsed.month) }

    var includeDebts by remember { mutableStateOf(true) }
    var includeSavings by remember { mutableStateOf(true) }
    var includeMilestones by remember { mutableStateOf(true) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val sectionOptions = MonthlyReportSectionOptions(
        includeActiveDebts = includeDebts,
        includeSavingsProgress = includeSavings,
        includeUpcomingMilestones = includeMilestones
    )

    val payload: MonthlyFinancialPdfReportPayload = remember(
        selectedYear,
        selectedMonth,
        uiState.obligations,
        uiState.installments,
        uiState.counterparties,
        uiState.savingsGoals,
        uiState.budgetCategories,
        uiState.events,
        uiState.preferences.monthlySavingsTargetToman,
        uiState.preferences.monthlySavingsSavedToman,
        uiState.preferences.monthlyIncomeToman,
        uiState.dtiHealthReport?.currentMonthDebtDueToman,
        unit,
        sectionOptions
    ) {
        MonthlyFinancialPdfReportEngine.buildMonthlyReportPayload(
            year = selectedYear,
            month = selectedMonth,
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            savingsGoals = uiState.savingsGoals,
            budgetCategories = uiState.budgetCategories,
            events = uiState.events,
            monthlySavingsTargetToman = uiState.preferences.monthlySavingsTargetToman,
            monthlySavingsActualToman = uiState.preferences.monthlySavingsSavedToman,
            monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
            currentMonthDebtDueToman = uiState.dtiHealthReport?.currentMonthDebtDueToman ?: 0L,
            currencyUnit = unit,
            sectionOptions = sectionOptions
        )
    }

    val animatedSavingsBar = rememberSpringFloatAnimatable(
        targetValue = (payload.savingsOverallProgressPercent / 100f).coerceIn(0f, 1f),
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    val anySectionSelected = includeDebts || includeSavings || includeMilestones

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = ext.positive,
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_financial_pdf_report_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "گزارش جامع PDF ماهانه (اشتراک‌گذاری محلی)",
                subtitle = "بدهی‌های فعال، پیشرفت پس‌اندازها و سررسیدهای پیش‌رو در یک فایل A4",
                icon = Icons.Default.PictureAsPdf,
                accentColor = ext.positive
            )

            // Persian Month Switcher Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                border = BorderStroke(0.85.dp, ext.cardBorderTop.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            val (py, pm) = JalaliCalendarEngine.shiftJalaliYearMonth(selectedYear, selectedMonth, -1)
                            selectedYear = py
                            selectedMonth = pm
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monthly_pdf_prev_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "ماه قبل"
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = payload.monthTitleFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("monthly_pdf_selected_month_title")
                        )
                        Text(
                            text = "دوره گزارش ماهانه شمسی",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            val (ny, nm) = JalaliCalendarEngine.shiftJalaliYearMonth(selectedYear, selectedMonth, 1)
                            selectedYear = ny
                            selectedMonth = nm
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monthly_pdf_next_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ماه بعد"
                        )
                    }
                }
            }

            // 3-Pillar Executive Preview Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PdfPillarSummaryTile(
                    icon = Icons.Default.AccountBalance,
                    title = "بدهی فعال",
                    headline = "${PersianCurrencyEngine.toPersianDigits(payload.activeDebtsCount.toString())} مورد",
                    subValue = formatCompactPersianToman(payload.totalActiveDebtRemainingToman, masked),
                    accentColor = ext.warning,
                    modifier = Modifier.weight(1f)
                )
                PdfPillarSummaryTile(
                    icon = Icons.Default.Savings,
                    title = "پس‌انداز",
                    headline = "${PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())}٪",
                    subValue = formatCompactPersianToman(payload.totalSavingsSavedToman, masked),
                    accentColor = ext.positive,
                    modifier = Modifier.weight(1f)
                )
                PdfPillarSummaryTile(
                    icon = Icons.Default.EventNote,
                    title = "نقاط عطف",
                    headline = "${PersianCurrencyEngine.toPersianDigits(payload.upcomingMilestonesCount.toString())} مورد",
                    subValue = formatCompactPersianToman(payload.upcomingMilestonesTotalToman, masked),
                    accentColor = ext.info,
                    modifier = Modifier.weight(1f)
                )
            }

            // Savings Progress Mini Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "پیشرفت کلی پس‌اندازها در گزارش:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())}٪",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.positive
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedSavingsBar.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(ext.positive)
                    )
                }
            }

            // Section Inclusion Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = includeDebts,
                    onClick = { includeDebts = !includeDebts },
                    label = { Text("بدهی‌ها", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.warning.copy(alpha = 0.18f),
                        selectedLabelColor = ext.warning
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_pdf_toggle_debts")
                )
                FilterChip(
                    selected = includeSavings,
                    onClick = { includeSavings = !includeSavings },
                    label = { Text("پس‌انداز", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                        selectedLabelColor = ext.positive
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_pdf_toggle_savings")
                )
                FilterChip(
                    selected = includeMilestones,
                    onClick = { includeMilestones = !includeMilestones },
                    label = { Text("سررسیدها", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.info.copy(alpha = 0.18f),
                        selectedLabelColor = ext.info
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monthly_pdf_toggle_milestones")
                )
            }

            // Primary Action: Generate & Share PDF Locally
            Button(
                onClick = { onSharePdfReport(payload) },
                enabled = anySectionSelected,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.positive,
                    contentColor = ext.onPositive
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("monthly_pdf_generate_share_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "تولید و اشتراک‌گذاری PDF ماهانه",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تولید و اشتراک‌گذاری محلی PDF (${payload.monthTitleFa})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Secondary Row: Live In-App Preview & Open Locally
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showPreviewDialog = true },
                    enabled = anySectionSelected,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("monthly_pdf_preview_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Preview,
                        contentDescription = "پیش‌نمایش گزارش",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("پیش‌نمایش گزارش", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onOpenPdfLocally(payload) },
                    enabled = anySectionSelected,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("monthly_pdf_open_local_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "باز کردن PDF",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("باز کردن PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showPreviewDialog) {
        MonthlyFinancialReportPreviewDialog(
            payload = payload,
            currencyUnit = unit,
            privacyMasked = masked,
            onDismiss = { showPreviewDialog = false },
            onSharePdf = {
                showPreviewDialog = false
                onSharePdfReport(payload)
            },
            onOpenLocally = {
                showPreviewDialog = false
                onOpenPdfLocally(payload)
            }
        )
    }
}

@Composable
private fun PdfPillarSummaryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    headline: String,
    subValue: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.10f),
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthlyFinancialReportPreviewDialog(
    payload: MonthlyFinancialPdfReportPayload,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit,
    onOpenLocally: () -> Unit
) {
    val ext = LocalTarazinoColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(
                    text = "پیش‌نمایش گزارش مالی ${payload.monthTitleFa}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "کد سند: ${payload.reportId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (payload.sectionOptions.includeActiveDebts) {
                    Text(
                        text = "۱. بدهی‌های فعال (${PersianCurrencyEngine.toPersianDigits(payload.activeDebtsCount.toString())} مورد)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.warning
                    )
                    if (payload.activeDebts.isEmpty()) {
                        Text("بدهی فعالی ثبت نشده است.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        payload.activeDebts.take(6).forEach { debt ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${debt.title} (${debt.counterpartyName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(debt.remainingToman, currencyUnit),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.warning
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }

                if (payload.sectionOptions.includeSavingsProgress) {
                    Text(
                        text = "۲. پیشرفت پس‌اندازها (${PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())}٪)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.positive
                    )
                    if (payload.savingsGoals.isEmpty()) {
                        Text(
                            text = "پس‌انداز ماهانه: ${
                                if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(payload.totalSavingsSavedToman, currencyUnit)
                            }",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        payload.savingsGoals.take(6).forEach { goal ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(goal.progressPercent.toString())}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.positive
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }

                if (payload.sectionOptions.includeUpcomingMilestones) {
                    Text(
                        text = "۳. سررسیدها و نقاط عطف پیش‌رو (${PersianCurrencyEngine.toPersianDigits(payload.upcomingMilestonesCount.toString())} مورد)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.info
                    )
                    if (payload.upcomingMilestones.isEmpty()) {
                        Text("سررسید یا نقطه عطف معلقی در این دوره وجود ندارد.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        payload.upcomingMilestones.take(8).forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${m.title} • ${PersianCurrencyEngine.toPersianDigits(m.dateJalali)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (privacyMasked) "••••" else PersianCurrencyEngine.formatAmount(m.amountToman, currencyUnit),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (m.isOverdue) ext.danger else ext.info
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSharePdf,
                colors = ButtonDefaults.buttonColors(containerColor = ext.positive, contentColor = ext.onPositive),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("monthly_pdf_preview_share_confirm_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("اشتراک‌گذاری PDF", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onOpenLocally,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("باز کردن محلی")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("بستن")
                }
            }
        }
    )
}
