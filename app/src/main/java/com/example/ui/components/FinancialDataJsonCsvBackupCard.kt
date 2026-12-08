package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PersianCurrencyEngine
import com.example.export.BackupExportFormat
import com.example.export.FinancialBackupSnapshot
import com.example.export.FullFinancialDataBackupExportEngine
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Interactive Material 3 card allowing users to export **all financial data and complete
 * payment schedules** to either a structured JSON backup file or an Excel-ready UTF-8 CSV file.
 *
 * Uses Android's zero-permission Storage Access Framework (`CreateDocument`) for direct device
 * storage saves and `FileProvider` for native sharing.
 */
@Composable
fun FinancialDataJsonCsvBackupCard(
    uiState: TarazinoUiState,
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalTarazinoColors.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(BackupExportFormat.JSON) }
    var showPreview by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var lastExportedFileName by remember { mutableStateOf<String?>(null) }

    val snapshot = remember(
        uiState.counterparties,
        uiState.obligations,
        uiState.installments,
        uiState.subRecords,
        uiState.budgetCategories,
        uiState.savingsGoals,
        uiState.debtPayoffGoals,
        uiState.recurringBills,
        uiState.events,
        uiState.preferences.currencyUnit
    ) {
        FinancialBackupSnapshot(
            counterparties = uiState.counterparties,
            obligations = uiState.obligations,
            installments = uiState.installments,
            subRecords = uiState.subRecords,
            budgetCategories = uiState.budgetCategories,
            savingsGoals = uiState.savingsGoals,
            debtPayoffGoals = uiState.debtPayoffGoals,
            recurringBills = uiState.recurringBills,
            events = uiState.events,
            currencyUnit = uiState.preferences.currencyUnit
        )
    }

    val stats = remember(snapshot) {
        FullFinancialDataBackupExportEngine.computeStats(snapshot)
    }

    val artifact = remember(snapshot, selectedFormat) {
        FullFinancialDataBackupExportEngine.buildArtifact(snapshot, selectedFormat)
    }

    // Zero-permission SAF CreateDocument launchers for JSON and CSV
    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                val jsonArtifact = FullFinancialDataBackupExportEngine.buildArtifact(snapshot, BackupExportFormat.JSON)
                FullFinancialDataBackupExportEngine.writeArtifactToUri(context, uri, jsonArtifact)
                    .map { jsonArtifact.fileName }
            }
            isExporting = false
            result.onSuccess { savedName ->
                lastExportedFileName = savedName
                onShowToast("فایل پشتیبان JSON با موفقیت در حافظه ذخیره شد.")
            }.onFailure { err ->
                onShowToast(err.message ?: "خطا در ذخیره‌سازی فایل JSON")
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val targetFormat = if (selectedFormat == BackupExportFormat.CSV_PAYMENT_SCHEDULES) {
                BackupExportFormat.CSV_PAYMENT_SCHEDULES
            } else {
                BackupExportFormat.CSV_ALL_DATA
            }
            val result = withContext(Dispatchers.IO) {
                val csvArtifact = FullFinancialDataBackupExportEngine.buildArtifact(snapshot, targetFormat)
                FullFinancialDataBackupExportEngine.writeArtifactToUri(context, uri, csvArtifact)
                    .map { csvArtifact.fileName }
            }
            isExporting = false
            result.onSuccess { savedName ->
                lastExportedFileName = savedName
                onShowToast("فایل پشتیبان CSV با موفقیت در حافظه ذخیره شد.")
            }.onFailure { err ->
                onShowToast(err.message ?: "خطا در ذخیره‌سازی فایل CSV")
            }
        }
    }

    val sizeKbText = remember(artifact.byteSize) {
        val kb = artifact.byteSize / 1024.0
        val formatted = if (kb < 1.0) {
            "${artifact.byteSize} بایت"
        } else {
            "${String.format(Locale.US, "%.1f", kb)} کیلوبایت"
        }
        PersianCurrencyEngine.toPersianDigits(formatted)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("financial_data_json_csv_backup_card"),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = "خروجی پشتیبان JSON و CSV",
                            tint = cs.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "خروجی پشتیبان کامل (JSON / CSV)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "بکاپ کامل داده‌های مالی، وام‌ها، اهداف و جدول زمان‌بندی اقساط",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.positive.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits(stats.totalRecordsCount.toString())} رکورد",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.positive,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Format Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackupExportFormat.entries.forEach { fmt ->
                    val selected = selectedFormat == fmt
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFormat = fmt },
                        leadingIcon = {
                            Icon(
                                imageVector = if (fmt == BackupExportFormat.JSON) Icons.Filled.Code else Icons.Filled.TableChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(fmt.labelFa, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.primary.copy(alpha = 0.18f),
                            selectedLabelColor = cs.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("backup_format_${fmt.name.lowercase()}_chip")
                    )
                }
            }

            // Included Datasets & File Estimate Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "نام فایل: ${artifact.fileName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = sizeKbText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BackupCountPill("وام/بدهی", stats.obligationsCount)
                        BackupCountPill("جدول اقساط", stats.paymentScheduleRowsCount)
                        BackupCountPill("بودجه", stats.budgetCategoriesCount)
                        BackupCountPill("اهداف", stats.savingsGoalsCount + stats.debtPayoffGoalsCount)
                        BackupCountPill("قبوض ثابت", stats.recurringBillsCount)
                        BackupCountPill("رویدادها", stats.eventsCount)
                    }
                }
            }

            // Primary Export Actions: Save to Device (SAF) & Share via FileProvider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isExporting,
                    onClick = {
                        if (selectedFormat == BackupExportFormat.JSON) {
                            createJsonLauncher.launch(artifact.fileName)
                        } else {
                            createCsvLauncher.launch(artifact.fileName)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("backup_export_save_saf_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("ذخیره در دستگاه", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    enabled = !isExporting,
                    onClick = {
                        scope.launch {
                            isExporting = true
                            val result = withContext(Dispatchers.IO) {
                                FullFinancialDataBackupExportEngine.shareArtifactViaFileProvider(
                                    context = context,
                                    artifact = artifact
                                )
                            }
                            isExporting = false
                            result.onSuccess {
                                lastExportedFileName = artifact.fileName
                                onShowToast("فایل ${artifact.format.shortBadgeFa} آماده اشتراک‌گذاری شد.")
                            }.onFailure { err ->
                                onShowToast(err.message ?: "خطا در آماده‌سازی فایل برای اشتراک‌گذاری")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("backup_export_share_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("اشتراک‌گذاری", style = MaterialTheme.typography.labelMedium)
                }
            }

            lastExportedFileName?.let { saved ->
                Text(
                    text = "آخرین خروجی ایجادشده: $saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.positive
                )
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))

            // Collapsible Live Output Preview
            TextButton(
                onClick = { showPreview = !showPreview },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("backup_export_preview_toggle_btn")
            ) {
                Icon(
                    imageVector = if (showPreview) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (showPreview) "بستن پیش‌نمایش فایل" else "پیش‌نمایش ساختار ${selectedFormat.shortBadgeFa}",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            AnimatedVisibility(
                visible = showPreview,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val previewLines = remember(artifact.content) {
                    artifact.content
                        .removePrefix("\uFEFF")
                        .lineSequence()
                        .take(14)
                        .joinToString("\n")
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewLines,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupCountPill(label: String, count: Int) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = cs.surfaceContainerHigh
    ) {
        Text(
            text = "$label: ${PersianCurrencyEngine.toPersianDigits(count.toString())}",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
