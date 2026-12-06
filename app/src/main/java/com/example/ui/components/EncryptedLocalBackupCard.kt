package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.EncryptedLocalBackupCrypto
import com.example.core.LocalBackupFileEntry
import com.example.core.LocalEncryptedBackupUiState
import com.example.core.PassphraseStrengthLevel
import com.example.core.PersianCurrencyEngine
import com.example.ui.TarazinoUiState
import com.example.ui.theme.LocalTarazinoColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface RestoreTargetSelection {
    data class FromFolderEntry(val entry: LocalBackupFileEntry) : RestoreTargetSelection
    data class FromPickedDocument(val uriString: String, val displayName: String) : RestoreTargetSelection
}

/**
 * Encrypted Offline Room Database Local Folder Backup & Restore Studio.
 * Uses Android Storage Access Framework (OpenDocumentTree / OpenDocument) with zero
 * broad storage permissions and AES-256-GCM + PBKDF2WithHmacSHA256 authenticated encryption.
 */
@Composable
fun EncryptedLocalBackupVaultCard(
    uiState: TarazinoUiState,
    backupState: LocalEncryptedBackupUiState,
    onRefreshBackups: () -> Unit,
    onSelectBackupFolderUri: (treeUriString: String?, displayName: String?) -> Unit,
    onExportEncryptedBackup: (passphrase: String) -> Unit,
    onImportFromLocalEntry: (entry: LocalBackupFileEntry, passphrase: String) -> Unit,
    onImportFromDocumentUri: (documentUriString: String, displayName: String, passphrase: String) -> Unit,
    onDeleteBackupEntry: (entry: LocalBackupFileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current

    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var activeRestoreTarget by remember { mutableStateOf<RestoreTargetSelection?>(null) }

    LaunchedEffect(Unit) {
        onRefreshBackups()
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            onSelectBackupFolderUri(treeUri.toString(), null)
        }
    }

    val importFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { docUri: Uri? ->
        if (docUri != null) {
            val resolvedName = runCatching {
                context.contentResolver.query(docUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "tarazino_backup.tzbak"
            activeRestoreTarget = RestoreTargetSelection.FromPickedDocument(
                uriString = docUri.toString(),
                displayName = resolvedName
            )
        }
    }

    val totalDbRecords = remember(
        uiState.counterparties.size,
        uiState.obligations.size,
        uiState.installments.size,
        uiState.subRecords.size,
        uiState.events.size,
        uiState.budgetCategories.size,
        uiState.savingsGoals.size,
        uiState.recurringBills.size
    ) {
        uiState.counterparties.size +
            uiState.obligations.size +
            uiState.installments.size +
            uiState.subRecords.size +
            uiState.events.size +
            uiState.budgetCategories.size +
            uiState.savingsGoals.size +
            uiState.recurringBills.size
    }

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = ext.positive.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("encrypted_local_backup_vault_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            ext.positive.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header & AES-256-GCM Security Pill
            TarazinoSectionHeader(
                title = "خزانه پشتیبان محلی رمزنگاری‌شده",
                subtitle = "خروجی کامل پایگاه داده Room با رمزنگاری AES-256-GCM در پوشه امن آفلاین",
                icon = Icons.Default.EnhancedEncryption,
                accentColor = ext.positive,
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.positive.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, ext.positive.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "رمزنگاری آفلاین AES-256",
                                tint = ext.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "AES-256",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.positive
                            )
                        }
                    }
                }
            )

            // 2. Database Coverage Summary Strip (All 8 Room Tables)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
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
                            text = "پوشش کامل ۸ جدول پایگاه داده آفلاین",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${PersianCurrencyEngine.toPersianDigits(totalDbRecords.toString())} رکورد",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "طرف‌حساب‌ها (${PersianCurrencyEngine.toPersianDigits(uiState.counterparties.size.toString())}) • " +
                            "تعهدات (${PersianCurrencyEngine.toPersianDigits(uiState.obligations.size.toString())}) • " +
                            "اقساط (${PersianCurrencyEngine.toPersianDigits(uiState.installments.size.toString())}) • " +
                            "بودجه (${PersianCurrencyEngine.toPersianDigits(uiState.budgetCategories.size.toString())}) • " +
                            "پس‌انداز (${PersianCurrencyEngine.toPersianDigits(uiState.savingsGoals.size.toString())}) • " +
                            "قبوض (${PersianCurrencyEngine.toPersianDigits(uiState.recurringBills.size.toString())}) • " +
                            "رویدادها (${PersianCurrencyEngine.toPersianDigits(uiState.events.size.toString())})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Active Local Backup Folder Banner + SAF Folder Picker
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "پوشه محلی پشتیبان",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مسیر ذخیره محلی فعال",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = backupState.selectedFolderDisplayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("encrypted_backup_folder_name_label")
                            )
                            if (backupState.lastBackupJalali.isNotBlank()) {
                                Text(
                                    text = "آخرین پشتیبان‌گیری: ${PersianCurrencyEngine.toPersianDigits(backupState.lastBackupJalali)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.positive
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefreshBackups,
                            enabled = !backupState.isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("encrypted_backup_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "بروزرسانی لیست فایل‌های پشتیبان",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            enabled = !backupState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("encrypted_backup_pick_folder_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            TarazinoAutoSizeText(
                                text = "انتخاب پوشه محلی",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                minFontSize = 9.5.sp
                            )
                        }

                        if (backupState.isUsingCustomFolder) {
                            TextButton(
                                onClick = { onSelectBackupFolderUri(null, null) },
                                enabled = !backupState.isBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("encrypted_backup_reset_folder_btn")
                            ) {
                                Text(
                                    text = "خزانه داخلی",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // 4. Primary Export & Import Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showExportPassphraseDialog = true },
                    enabled = !backupState.isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.positive,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("encrypted_backup_export_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TarazinoAutoSizeText(
                        text = "خروجی رمزنگاری‌شده",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        minFontSize = 9.5.sp
                    )
                }

                OutlinedButton(
                    onClick = { importFilePickerLauncher.launch(arrayOf("*/*")) },
                    enabled = !backupState.isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("encrypted_backup_import_picker_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TarazinoAutoSizeText(
                        text = "ورود از فایل (.tzbak)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        minFontSize = 9.5.sp
                    )
                }
            }

            // 5. Busy / Success / Error Status Banners
            if (backupState.isBusy) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.4.dp
                        )
                        Text(
                            text = backupState.busyActionLabelFa.ifBlank { "در حال پردازش..." },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            backupState.lastSuccessMessageFa?.let { successMsg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.positive.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, ext.positive.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_backup_success_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "موفق",
                            tint = ext.positive,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = successMsg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            backupState.lastErrorMessageFa?.let { errorMsg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.danger.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, ext.danger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_backup_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "خطا",
                            tint = ext.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.danger
                        )
                    }
                }
            }

            // 6. Saved Encrypted Archives in Active Local Folder
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "آرشیو فایل‌های رمزنگاری‌شده این پوشه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${PersianCurrencyEngine.toPersianDigits(backupState.savedBackupFiles.size.toString())} فایل",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (backupState.savedBackupFiles.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.48f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "هنوز فایل پشتیبان رمزنگاری‌شده‌ای (.tzbak) در این پوشه وجود ندارد. با دکمه «خروجی رمزنگاری‌شده» اولین نسخه امن آفلاین خود را بسازید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    backupState.savedBackupFiles.take(8).forEach { entry ->
                        EncryptedBackupFileRow(
                            entry = entry,
                            enabled = !backupState.isBusy,
                            onRestoreClick = {
                                activeRestoreTarget = RestoreTargetSelection.FromFolderEntry(entry)
                            },
                            onDeleteClick = { onDeleteBackupEntry(entry) }
                        )
                    }
                }
            }
        }
    }

    // Export Passphrase Modal
    if (showExportPassphraseDialog) {
        EncryptedBackupExportPassphraseDialog(
            folderName = backupState.selectedFolderDisplayName,
            onDismiss = { showExportPassphraseDialog = false },
            onConfirmExport = { passphrase ->
                showExportPassphraseDialog = false
                onExportEncryptedBackup(passphrase)
            }
        )
    }

    // Restore Passphrase & Atomic Replace Confirmation Modal
    activeRestoreTarget?.let { target ->
        val fileLabel = when (target) {
            is RestoreTargetSelection.FromFolderEntry -> target.entry.fileName
            is RestoreTargetSelection.FromPickedDocument -> target.displayName
        }
        EncryptedBackupRestorePassphraseDialog(
            fileName = fileLabel,
            onDismiss = { activeRestoreTarget = null },
            onConfirmRestore = { passphrase ->
                val captured = target
                activeRestoreTarget = null
                when (captured) {
                    is RestoreTargetSelection.FromFolderEntry ->
                        onImportFromLocalEntry(captured.entry, passphrase)
                    is RestoreTargetSelection.FromPickedDocument ->
                        onImportFromDocumentUri(captured.uriString, captured.displayName, passphrase)
                }
            }
        )
    }
}

@Composable
private fun EncryptedBackupFileRow(
    entry: LocalBackupFileEntry,
    enabled: Boolean,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val formattedSize = remember(entry.sizeBytes) {
        val kb = (entry.sizeBytes / 1024.0).coerceAtLeast(0.1)
        "${PersianCurrencyEngine.toPersianDigits(String.format(Locale.US, "%.1f", kb))} کیلوبایت"
    }
    val formattedTime = remember(entry.lastModifiedEpochMs) {
        if (entry.lastModifiedEpochMs > 0L) {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(entry.lastModifiedEpochMs))
        } else {
            ""
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ext.positive.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "فایل رمزنگاری‌شده",
                    tint = ext.positive,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.fileName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (formattedTime.isNotBlank()) "$formattedSize • $formattedTime" else formattedSize,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled, onClick = onRestoreClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("encrypted_backup_restore_item_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = "بازیابی این فایل پشتیبان",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "بازیابی",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onDeleteClick,
                enabled = enabled,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("encrypted_backup_delete_item_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "حذف فایل پشتیبان",
                    tint = ext.danger,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EncryptedBackupExportPassphraseDialog(
    folderName: String,
    onDismiss: () -> Unit,
    onConfirmExport: (String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val strength = remember(passphrase) {
        EncryptedLocalBackupCrypto.evaluatePassphraseStrength(passphrase)
    }
    val strengthColor = when (strength) {
        PassphraseStrengthLevel.TOO_SHORT -> ext.danger
        PassphraseStrengthLevel.FAIR -> ext.warning
        PassphraseStrengthLevel.STRONG -> MaterialTheme.colorScheme.primary
        PassphraseStrengthLevel.VERY_STRONG -> ext.positive
    }
    val mismatch = confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase
    val canSubmit = passphrase.length >= EncryptedLocalBackupCrypto.MIN_PASSPHRASE_LENGTH &&
        passphrase == confirmPassphrase

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = ext.positive,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TarazinoSectionHeader(
                    title = "رمزنگاری و ذخیره پشتیبان محلی",
                    subtitle = "مقصد: $folderName",
                    icon = Icons.Default.EnhancedEncryption,
                    accentColor = ext.positive
                )

                Text(
                    text = "یک رمز عبور اختصاصی برای قفل کردن فایل پشتیبان (AES-256-GCM) انتخاب کنید. این رمز هرگز در دستگاه ذخیره نمی‌شود و هنگام بازیابی ضروری است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("رمز عبور پشتیبان (حداقل ۶ کاراکتر)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "نمایش یا مخفی‌سازی رمز"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_backup_export_passphrase_input")
                )

                if (passphrase.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { strength.scoreRatio },
                            color = strengthColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = strength.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = strengthColor
                        )
                    }
                }

                OutlinedTextField(
                    value = confirmPassphrase,
                    onValueChange = { confirmPassphrase = it },
                    label = { Text("تکرار رمز عبور پشتیبان") },
                    singleLine = true,
                    isError = mismatch,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = if (mismatch) {
                        { Text("رمز عبور و تکرار آن یکسان نیستند.", color = ext.danger) }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_backup_export_confirm_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("انصراف", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onConfirmExport(passphrase) },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.positive,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("encrypted_backup_export_confirm_btn")
                    ) {
                        Text("رمزنگاری و ذخیره", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EncryptedBackupRestorePassphraseDialog(
    fileName: String,
    onDismiss: () -> Unit,
    onConfirmRestore: (String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    var passphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .imePadding()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TarazinoSectionHeader(
                    title = "بازیابی پایگاه داده رمزنگاری‌شده",
                    subtitle = fileName,
                    icon = Icons.Default.Restore,
                    accentColor = MaterialTheme.colorScheme.secondary
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.warning.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, ext.warning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "توجه: پس از تایید صحت رمز و اصالت فایل، تمامی ۸ جدول فعلی پایگاه داده به‌صورت اتمی با اطلاعات این نسخه جایگزین می‌شوند. در صورت اشتباه بودن رمز، هیچ تغییری در داده‌های فعلی ایجاد نخواهد شد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("رمز عبور فایل پشتیبان") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "نمایش یا مخفی‌سازی رمز"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_backup_restore_passphrase_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("انصراف", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onConfirmRestore(passphrase) },
                        enabled = passphrase.length >= EncryptedLocalBackupCrypto.MIN_PASSPHRASE_LENGTH,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("encrypted_backup_restore_confirm_btn")
                    ) {
                        Text("رمزگشایی و بازیابی", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
