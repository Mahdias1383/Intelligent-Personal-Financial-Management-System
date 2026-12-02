package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.export.HistoricalAuditRecordType
import com.example.export.HistoricalAuditScopeFilter
import com.example.export.HistoricalTransactionCsvExportEngine
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors

private enum class AuditDateRangePreset(val labelFa: String, val monthsBack: Int?) {
    ALL_TIME("کل تاریخچه", null),
    CURRENT_MONTH("ماه جاری", 0),
    LAST_3_MONTHS("۳ ماه اخیر", 3),
    LAST_6_MONTHS("۶ ماه اخیر", 6),
    LAST_12_MONTHS("۱ سال اخیر", 12)
}

/**
 * Interactive Jetpack Compose studio card enabling users to configure, preview, save locally,
 * and share historical transaction data in UTF-8 BOM CSV format for personal financial audits.
 */
@Composable
fun HistoricalTransactionCsvAuditCard(
    uiState: TarazinoUiState,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled
    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }

    var selectedScope by remember {
        mutableStateOf(HistoricalAuditScopeFilter.ALL_TRANSACTIONS)
    }
    var selectedDatePreset by remember {
        mutableStateOf(AuditDateRangePreset.ALL_TIME)
    }
    var onlySettledOrActive by remember { mutableStateOf(false) }
    var useEnglishDigitsForExcel by remember { mutableStateOf(true) }
    var showRawCsvPreview by remember { mutableStateOf(false) }
    var lastSavedFilePath by remember { mutableStateOf<String?>(null) }

    val (startFilterDate, endFilterDate) = remember(selectedDatePreset, todayJalali) {
        val parsedToday = JalaliCalendarEngine.parseJalali(todayJalali)
        when (val months = selectedDatePreset.monthsBack) {
            null -> null to null
            0 -> JalaliCalendarEngine.getJalaliMonthBounds(parsedToday.year, parsedToday.month)
            else -> {
                val start = JalaliCalendarEngine.addJalaliMonths(todayJalali, -months)
                val end = JalaliCalendarEngine.addJalaliMonths(todayJalali, 12)
                start to end
            }
        }
    }

    val auditPayload = remember(
        uiState.obligations,
        uiState.installments,
        uiState.subRecords,
        uiState.counterparties,
        uiState.budgetCategories,
        uiState.recurringBills,
        uiState.savingsGoals,
        uiState.events,
        selectedScope,
        startFilterDate,
        endFilterDate,
        onlySettledOrActive,
        unit,
        todayJalali,
        uiState.transactionTagState
    ) {
        HistoricalTransactionCsvExportEngine.buildHistoricalAuditPayload(
            obligations = uiState.obligations,
            installments = uiState.installments,
            subRecords = uiState.subRecords,
            counterparties = uiState.counterparties,
            budgetCategories = uiState.budgetCategories,
            recurringBills = uiState.recurringBills,
            savingsGoals = uiState.savingsGoals,
            events = uiState.events,
            scopeFilter = selectedScope,
            startDateFilterJalali = startFilterDate,
            endDateFilterJalali = endFilterDate,
            onlySettledOrActive = onlySettledOrActive,
            currencyUnit = unit,
            todayJalali = todayJalali,
            transactionTagState = uiState.transactionTagState
        )
    }

    val csvString = remember(auditPayload, useEnglishDigitsForExcel) {
        HistoricalTransactionCsvExportEngine.generateAuditCsvString(
            payload = auditPayload,
            useEnglishDigitsForNumbers = useEnglishDigitsForExcel,
            includeSummaryFooter = true
        )
    }

    // Android Storage Access Framework (SAF) CreateDocument launcher for direct local device save
    val createCsvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csvString.toByteArray(Charsets.UTF_8))
                }
                lastSavedFilePath = uri.lastPathSegment ?: "Tarazino_Financial_Audit.csv"
                onShowToast("فایل CSV حسابرسی با موفقیت در حافظه دستگاه ذخیره شد.")
            }.onFailure {
                onShowToast("خطا در ذخیره فایل CSV در مسیر انتخابی.")
            }
        }
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("historical_transaction_csv_audit_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header & Record Count Pill
            TarazinoSectionHeader(
                title = "خروجی CSV حسابرسی تاریخچه تراکنش‌ها",
                subtitle = "استخراج استاندارد UTF-8 BOM برای حسابرسی مالی در اکسل و Google Sheets",
                icon = Icons.Default.FactCheck,
                accentColor = ext.positive,
                trailing = {
                    TarazinoStatusPill(
                        text = "${PersianCurrencyEngine.toPersianDigits(auditPayload.rows.size.toString())} رکورد",
                        accentColor = ext.positive
                    )
                }
            )

            // 2. Scope Filter Chips (All, Installments/Ledger, Budget/Bills, Savings/Events)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "دامنه تراکنش‌های حسابرسی:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistoricalAuditScopeFilter.entries.forEach { scope ->
                        val isSelected = selectedScope == scope
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedScope = scope },
                            label = {
                                Text(
                                    text = scope.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                                selectedLabelColor = ext.positive
                            ),
                            modifier = Modifier.testTag("csv_audit_scope_${scope.name.lowercase()}")
                        )
                    }
                }
            }

            // 3. Date Range Horizon Filter Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "بازه زمانی استخراج:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (startFilterDate != null && endFilterDate != null) {
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(startFilterDate)} تا ${
                                PersianCurrencyEngine.toPersianDigits(endFilterDate)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AuditDateRangePreset.entries.forEach { preset ->
                        val isSelected = selectedDatePreset == preset
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedDatePreset = preset },
                            label = {
                                Text(
                                    text = preset.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("csv_audit_date_preset_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            // 4. Audit KPI Summary Strip (Total Gross, Settled/Saved, Remaining) + Source Breakdown
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("csv_audit_summary_strip")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuditMetricBox(
                            label = "حجم کل تراکنش‌ها",
                            value = formatCompactPersianToman(auditPayload.totalGrossAmountToman, masked),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AuditMetricBox(
                            label = "تسویه / ذخیره‌شده",
                            value = formatCompactPersianToman(auditPayload.totalSettledAmountToman, masked),
                            accentColor = ext.positive,
                            modifier = Modifier.weight(1f)
                        )
                        AuditMetricBox(
                            label = "مانده باز حسابرسی",
                            value = formatCompactPersianToman(auditPayload.totalRemainingAmountToman, masked),
                            accentColor = ext.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Breakdown chips by source type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HistoricalAuditRecordType.entries.forEach { type ->
                            val count = auditPayload.countByType[type] ?: 0
                            if (count > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = "${type.labelFa}: ${PersianCurrencyEngine.toPersianDigits(count.toString())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Audit Formatting Toggles (Excel ASCII Digits & Settled-Only Filter)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { useEnglishDigitsForExcel = !useEnglishDigitsForExcel }
                        .testTag("csv_audit_toggle_english_digits")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "اعداد استاندارد اکسل",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "فرمول‌پذیر (SUM)",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = useEnglishDigitsForExcel,
                            onCheckedChange = { useEnglishDigitsForExcel = it }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onlySettledOrActive = !onlySettledOrActive }
                        .testTag("csv_audit_toggle_settled_only")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "فقط دارای گردش",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "حذف ردیف‌های صفر",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = onlySettledOrActive,
                            onCheckedChange = { onlySettledOrActive = it }
                        )
                    }
                }
            }

            // 6. Primary Local CSV Export & Share Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val exportedFile = HistoricalTransactionCsvExportEngine.exportAndShareAuditCsv(
                            context = context,
                            payload = auditPayload,
                            useEnglishDigitsForNumbers = useEnglishDigitsForExcel
                        )
                        lastSavedFilePath = exportedFile.name
                        onShowToast("فایل CSV حسابرسی (${PersianCurrencyEngine.toPersianDigits(auditPayload.rows.size.toString())} تراکنش) آماده اشتراک‌گذاری شد.")
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.positive,
                        contentColor = ext.onPositive
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .testTag("csv_audit_export_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "خروجی و اشتراک فایل CSV",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "خروجی و اشتراک CSV",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        val safeDate = PersianCurrencyEngine.toEnglishDigits(todayJalali).replace("/", "-")
                        val suggestedName = "Tarazino_Audit_${safeDate}.csv"
                        runCatching {
                            // Also save a local copy in cache/reports immediately
                            val localCopy = HistoricalTransactionCsvExportEngine.writeAuditCsvToLocalFile(
                                context = context,
                                payload = auditPayload,
                                useEnglishDigitsForNumbers = useEnglishDigitsForExcel
                            )
                            lastSavedFilePath = localCopy.name
                            createCsvDocumentLauncher.launch(suggestedName)
                        }.onFailure {
                            onShowToast("فایل در پوشه داخلی گزارش‌های برنامه ذخیره شد.")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("csv_audit_save_local_device_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "ذخیره در حافظه دستگاه",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ذخیره در دستگاه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // Secondary row: Copy CSV to Clipboard & Toggle Live Audit Table Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("Tarazino Financial Audit CSV", csvString)
                        )
                        onShowToast("متن کامل CSV حسابرسی در کلیپ‌بورد کپی شد.")
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("csv_audit_copy_clipboard_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "کپی متن CSV",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "کپی متن CSV",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { showRawCsvPreview = !showRawCsvPreview },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("csv_audit_toggle_preview_btn")
                ) {
                    Icon(
                        imageVector = if (showRawCsvPreview) Icons.Default.Description else Icons.Default.TableChart,
                        contentDescription = "پیش‌نمایش جدول حسابرسی",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (showRawCsvPreview) "بستن پیش‌نمایش" else "پیش‌نمایش سطرهای CSV",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Confirmation banner when a local CSV file has been generated
            lastSavedFilePath?.let { savedName ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.positive.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, ext.positive.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("csv_audit_saved_file_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ext.positive,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "فایل آماده حسابرسی: $savedName",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.positive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Expandable Live Audit Rows & Raw CSV Preview
            TarazinoSpringVisibility(visible = showRawCsvPreview) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("csv_audit_preview_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "نمونه سطرهای استخراج‌شده (${
                                PersianCurrencyEngine.toPersianDigits(minOf(6, auditPayload.rows.size).toString())
                            } از ${
                                PersianCurrencyEngine.toPersianDigits(auditPayload.rows.size.toString())
                            } رکورد):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        auditPayload.rows.take(6).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${PersianCurrencyEngine.toPersianDigits(row.rowNumber.toString())}. ${row.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.recordType.labelFa} • ${row.counterpartyOrSource} • ${
                                            PersianCurrencyEngine.toPersianDigits(row.dateJalali)
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCompactPersianToman(row.grossAmountToman, masked),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = row.statusLabelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = ext.positive
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                thickness = 0.6.dp
                            )
                        }

                        // Raw CSV snippet
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = csvString.lineSequence().take(5).joinToString("\n"),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditMetricBox(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
