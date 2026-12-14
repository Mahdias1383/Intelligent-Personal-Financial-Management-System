package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.core.ReceiptAttachmentStorageHelper
import com.example.domain.PaymentHistoryLogEntry
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.launch

private val RECEIPT_NOTE_PRESETS_FA = listOf(
    "کارت‌به‌کارت بانکی",
    "انتقال پایا / ساتنا",
    "برداشت خودکار از حساب",
    "پرداخت از موبایل‌بانک",
    "پرداخت نقدی / حضوری"
)

/**
 * RTL Glass Modal for attaching a payment receipt photo or PDF document (via zero-permission
 * Android Photo Picker / SAF), previewing the attachment inline, and taking/editing structured
 * receipt notes, bank tracking codes, and payment dates for any paid installment.
 */
@Composable
fun PaymentHistoryReceiptEditorDialog(
    entry: PaymentHistoryLogEntry,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onCopyReceipt: () -> Unit,
    onSaveReceipt: (
        trackingCode: String,
        receiptNote: String,
        paidDateJalali: String,
        attachmentUri: String,
        attachmentLabel: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalTarazinoColors.current

    var trackingCode by remember(entry.installment.id) { mutableStateOf(entry.trackingCode) }
    var receiptNote by remember(entry.installment.id) { mutableStateOf(entry.receiptNote) }
    var paidDateJalali by remember(entry.installment.id) { mutableStateOf(entry.paidDateJalali) }
    var attachmentUri by remember(entry.installment.id) { mutableStateOf(entry.receiptAttachmentUri) }
    var attachmentLabel by remember(entry.installment.id) { mutableStateOf(entry.receiptAttachmentLabel) }
    var isSavingAttachment by remember { mutableStateOf(false) }
    var attachmentErrorFa by remember { mutableStateOf<String?>(null) }
    var showFullScreenPreview by remember { mutableStateOf(false) }

    // Track newly persisted temporary files so cancelling cleans up orphaned files cleanly
    var newlyCreatedFiles by remember(entry.installment.id) { mutableStateOf<List<String>>(emptyList()) }

    var previewBitmap by remember(attachmentUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(attachmentUri) {
        previewBitmap = if (attachmentUri.isNotBlank() && !ReceiptAttachmentStorageHelper.isPdfAttachment(attachmentUri)) {
            ReceiptAttachmentStorageHelper.decodeReceiptThumbnail(attachmentUri, maxDimensionPx = 960)
        } else {
            null
        }
    }

    fun handleSelectedUri(uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            isSavingAttachment = true
            attachmentErrorFa = null
            val saved = ReceiptAttachmentStorageHelper.persistReceiptAttachment(
                context = context,
                installmentId = entry.installment.id,
                sourceUri = uri
            )
            isSavingAttachment = false
            if (saved != null) {
                attachmentUri = saved.localPath
                attachmentLabel = saved.displayLabel
                newlyCreatedFiles = newlyCreatedFiles + saved.localPath
            } else {
                attachmentErrorFa = "ذخیره فایل رسید ناموفق بود. لطفاً تصویر یا PDF معتبر انتخاب کنید."
            }
        }
    }

    // Zero-permission Android Photo Picker for receipt images/screenshots
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handleSelectedUri(uri) }

    // Zero-permission Storage Access Framework picker for PDF receipts or image documents
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handleSelectedUri(uri) }

    fun dismissAndCleanupUnused() {
        newlyCreatedFiles.forEach { path ->
            ReceiptAttachmentStorageHelper.deletePrivateReceiptFileIfOwned(context, path)
        }
        onDismiss()
    }

    TarazinoRtlDialog(
        onDismissRequest = { dismissAndCleanupUnused() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .imePadding()
                .padding(vertical = 12.dp)
                .testTag("payment_receipt_editor_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "receipt_editor_body") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                TarazinoSectionHeader(
                                    title = "پیوست رسید و یادداشت پرداخت",
                                    subtitle = "${entry.obligationTitle} • ${entry.installment.title}",
                                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                    accentColor = ext.positive
                                )
                            }
                            IconButton(
                                onClick = { dismissAndCleanupUnused() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("payment_receipt_modal_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن پنجره رسید"
                                )
                            }
                        }

                        // Payment Summary Pill
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.positive.copy(alpha = if (ext.isDark) 0.16f else 0.10f),
                            border = BorderStroke(0.9.dp, ext.positive.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "مبلغ پرداخت‌شده",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = PersianCurrencyEngine.formatAmount(
                                            entry.paidAmountToman,
                                            currencyUnit,
                                            privacyMasked = privacyMasked
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ext.positive
                                    )
                                }
                                OutlinedButton(
                                    onClick = onCopyReceipt,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("payment_receipt_copy_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "کپی متن رسید",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("کپی رسید", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // =========================================================================
                        // RECEIPT ATTACHMENT ZONE (Photo Picker / PDF SAF + Inline Preview)
                        // =========================================================================
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.36f else 0.52f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (attachmentUri.isNotBlank()) {
                                    ext.positive.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_receipt_attachment_zone")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                            imageVector = Icons.Default.AttachFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = "پیوست تصویر یا فایل رسید بانکی",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    if (attachmentUri.isNotBlank()) {
                                        TarazinoStatusPill(
                                            text = if (ReceiptAttachmentStorageHelper.isPdfAttachment(attachmentUri)) "فایل PDF" else "تصویر پیوست‌شده",
                                            accentColor = ext.positive
                                        )
                                    }
                                }

                                if (isSavingAttachment) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.4.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "در حال ذخیره امن فایل رسید...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else if (attachmentUri.isNotBlank()) {
                                    val isPdf = ReceiptAttachmentStorageHelper.isPdfAttachment(attachmentUri)
                                    if (!isPdf && previewBitmap != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(164.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { showFullScreenPreview = true }
                                                .testTag("payment_receipt_preview_thumbnail")
                                        ) {
                                            Image(
                                                bitmap = previewBitmap!!.asImageBitmap(),
                                                contentDescription = "پیش‌نمایش تصویر رسید پرداخت",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color.Black.copy(alpha = 0.62f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ZoomIn,
                                                        contentDescription = "بزرگ‌نمایی رسید",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "بزرگ‌نمایی",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(0.8.dp, ext.cardBorderTop),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                TarazinoIconBadge(
                                                    icon = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.AttachFile,
                                                    accentColor = if (isPdf) ext.danger else MaterialTheme.colorScheme.primary,
                                                    size = 40.dp,
                                                    iconSize = 20.dp,
                                                    cornerRadius = 11.dp
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = attachmentLabel.ifBlank { "فایل رسید پیوست‌شده" },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (isPdf) "سند PDF ذخیره شده در حافظه امن برنامه" else "فایل رسید پیوست شده",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Attachment caption + Replace / Remove controls
                                    OutlinedTextField(
                                        value = attachmentLabel,
                                        onValueChange = { attachmentLabel = it.take(48) },
                                        label = { Text("عنوان پیوست رسید") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("payment_receipt_attachment_label_input")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = RoundedCornerShape(11.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("payment_receipt_replace_photo_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SwapHoriz,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("تغییر تصویر", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                attachmentUri = ""
                                                attachmentLabel = ""
                                            },
                                            shape = RoundedCornerShape(11.dp),
                                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.45f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("payment_receipt_remove_attachment_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                tint = ext.danger,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "حذف پیوست",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ext.danger
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "اسکرین‌شات رسید انتقال وجه، فیش بانکی یا فایل PDF این قسط را بدون نیاز به دسترسی اضافه پیوست کنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("payment_receipt_pick_photo_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AddPhotoAlternate,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("انتخاب تصویر رسید", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                documentPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("payment_receipt_pick_file_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("فایل / PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                attachmentErrorFa?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.danger,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        JalaliDateSelectorField(
                            labelFa = "تاریخ واقعی پرداخت (شمسی)",
                            dateJalali = paidDateJalali,
                            onDateSelected = { paidDateJalali = it }
                        )

                        OutlinedTextField(
                            value = trackingCode,
                            onValueChange = { trackingCode = it.take(48) },
                            label = { Text("کد پیگیری / شماره ارجاع بانکی") },
                            placeholder = { Text("مثلاً ۱۲۳۴۵۶۷۸۹۰۱۲ یا شماره چک") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_receipt_tracking_input")
                        )

                        OutlinedTextField(
                            value = receiptNote,
                            onValueChange = { receiptNote = it.take(240) },
                            label = { Text("یادداشت رسید پرداخت") },
                            placeholder = { Text("مثلاً پرداخت از کارت بانک ملت — تسویه بدون کارمزد...") },
                            supportingText = {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(receiptNote.length.toString())} / ۲۴۰ کاراکتر",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_receipt_note_input")
                        )

                        Text(
                            text = "پیشنهادهای سریع یادداشت:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            RECEIPT_NOTE_PRESETS_FA.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                    modifier = Modifier.tarazinoPressScale(
                                        scaleDown = 0.95f,
                                        onClick = {
                                            receiptNote = if (receiptNote.isBlank()) {
                                                preset
                                            } else if (!receiptNote.contains(preset)) {
                                                "$receiptNote • $preset".take(240)
                                            } else {
                                                receiptNote
                                            }
                                        }
                                    )
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { dismissAndCleanupUnused() },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Text("انصراف", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    // Clean up any replaced files except the final active attachmentUri
                                    val obsoletePaths = (newlyCreatedFiles + entry.receiptAttachmentUri)
                                        .filter { it.isNotBlank() && it != attachmentUri }
                                        .distinct()
                                    obsoletePaths.forEach { path ->
                                        ReceiptAttachmentStorageHelper.deletePrivateReceiptFileIfOwned(context, path)
                                    }
                                    onSaveReceipt(
                                        trackingCode.trim(),
                                        receiptNote.trim(),
                                        paidDateJalali,
                                        attachmentUri.trim(),
                                        attachmentLabel.trim()
                                    )
                                    onDismiss()
                                },
                                enabled = !isSavingAttachment,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("payment_receipt_save_btn")
                            ) {
                                Text("ذخیره رسید و یادداشت", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFullScreenPreview && attachmentUri.isNotBlank() && !ReceiptAttachmentStorageHelper.isPdfAttachment(attachmentUri)) {
        ReceiptAttachmentLightboxDialog(
            localImagePath = attachmentUri,
            titleFa = attachmentLabel.ifBlank { "${entry.obligationTitle} • ${entry.installment.title}" },
            onDismiss = { showFullScreenPreview = false }
        )
    }
}

/**
 * Full-screen dark lightbox modal for inspecting an attached payment receipt photo in full clarity.
 */
@Composable
fun ReceiptAttachmentLightboxDialog(
    localImagePath: String,
    titleFa: String,
    onDismiss: () -> Unit
) {
    var fullBitmap by remember(localImagePath) { mutableStateOf<Bitmap?>(null) }
    var loaded by remember(localImagePath) { mutableStateOf(false) }

    LaunchedEffect(localImagePath) {
        loaded = false
        fullBitmap = ReceiptAttachmentStorageHelper.decodeReceiptThumbnail(localImagePath, maxDimensionPx = 1600)
        loaded = true
    }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xF00B1120),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("receipt_attachment_lightbox_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = titleFa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("receipt_lightbox_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن پیش‌نمایش رسید",
                                tint = Color.White
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !loaded -> CircularProgressIndicator(color = Color.White)
                        fullBitmap != null -> Image(
                            bitmap = fullBitmap!!.asImageBitmap(),
                            contentDescription = "تصویر کامل رسید پرداخت",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                        )
                        else -> Text(
                            text = "تصویر رسید در حافظه دستگاه یافت نشد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}
