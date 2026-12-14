package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.core.ReceiptAttachmentStorageHelper
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import com.example.domain.PaymentHistoryLogEngine
import com.example.domain.PaymentHistoryLogEntry
import com.example.domain.PaymentHistorySortOrder
import com.example.domain.PaymentHistoryStatusFilter
import com.example.domain.PaymentReceiptStatus
import com.example.ui.theme.LocalTarazinoColors

/**
 * Detailed Payment History Log Card displaying paid & partially paid installments grouped by
 * Jalali month, with filterable status chips, text search, sort order, receipt notes/tracking codes,
 * copyable receipts, and inline receipt editing.
 */
@Composable
fun PaymentHistoryLogCard(
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onUpdateReceiptDetails: (
        installment: InstallmentEntity,
        trackingCode: String,
        receiptNote: String,
        paidDateJalali: String,
        attachmentUri: String,
        attachmentLabel: String
    ) -> Unit,
    onShowToast: (String) -> Unit,
    onOpenObligation: ((ObligationEntity) -> Unit)? = null,
    onExpandFullScreen: (() -> Unit)? = null,
    maxVisibleEntries: Int = 8,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val clipboard = LocalClipboardManager.current

    var statusFilter by remember { mutableStateOf(PaymentHistoryStatusFilter.ALL) }
    var sortOrder by remember { mutableStateOf(PaymentHistorySortOrder.NEWEST_FIRST) }
    var searchQuery by remember { mutableStateOf("") }
    var showAllExpanded by remember { mutableStateOf(maxVisibleEntries <= 0) }
    var editingEntry by remember { mutableStateOf<PaymentHistoryLogEntry?>(null) }
    var lightboxPreviewEntry by remember { mutableStateOf<PaymentHistoryLogEntry?>(null) }

    val report = remember(
        installments,
        obligations,
        counterparties,
        loanCategories,
        statusFilter,
        searchQuery,
        sortOrder
    ) {
        PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            loanCategories = loanCategories,
            statusFilter = statusFilter,
            searchQuery = searchQuery,
            sortOrder = sortOrder
        )
    }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = ext.positive.copy(alpha = 0.36f),
        modifier = modifier.testTag("payment_history_log_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TarazinoIconBadge(
                        icon = Icons.Default.History,
                        accentColor = ext.positive,
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تاریخچه تفصیلی پرداخت‌ها و رسیدها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "گزارش اقساط پرداخت‌شده، کد پیگیری، یادداشت رسید و فیلتر وضعیت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onExpandFullScreen != null) {
                    IconButton(
                        onClick = onExpandFullScreen,
                        modifier = Modifier.testTag("payment_history_expand_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "نمای تمام‌صفحه تاریخچه پرداخت‌ها",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Summary KPI Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryKpiPill(
                    label = "مجموع پرداختی",
                    value = PersianCurrencyEngine.formatAmount(
                        report.totalPaidToman,
                        currencyUnit,
                        privacyMasked = privacyMasked
                    ),
                    accent = ext.positive,
                    modifier = Modifier.weight(1.25f)
                )
                HistoryKpiPill(
                    label = "خوش‌حسابی",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.onTimeRatePercent.toString())}٪",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.85f)
                )
                HistoryKpiPill(
                    label = "دارای رسید",
                    value = "${PersianCurrencyEngine.toPersianDigits(report.withReceiptNotesCount.toString())} مورد",
                    accent = ext.info,
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Search Bar (searches loan title, counterparty, tracking code, receipt notes, dates)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "جستجو در نام وام، کد پیگیری، یادداشت رسید...",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "پاک کردن جستجو",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_history_search_input")
            )

            // Filterable Status Chips with live counts
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("payment_history_status_filters_row")
            ) {
                PaymentHistoryStatusFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        PaymentHistoryStatusFilter.ALL -> report.allPaidRecordsCount
                        PaymentHistoryStatusFilter.PAID_FULL -> report.fullPaidCount
                        PaymentHistoryStatusFilter.ON_TIME_OR_EARLY -> report.onTimeOrEarlyCount
                        PaymentHistoryStatusFilter.LATE_OR_FEE -> report.lateOrFeeCount
                        PaymentHistoryStatusFilter.PARTIAL -> report.partialCount
                        PaymentHistoryStatusFilter.WITH_RECEIPT_NOTES -> report.withReceiptNotesCount
                        PaymentHistoryStatusFilter.WITH_DISCOUNT -> report.withDiscountCount
                    }
                    val isSelected = statusFilter == filter
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                        border = BorderStroke(
                            0.9.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else ext.cardBorderTop
                        ),
                        modifier = Modifier
                            .tarazinoPressScale(scaleDown = 0.95f, onClick = { statusFilter = filter })
                            .testTag("payment_history_filter_${filter.name}")
                    ) {
                        Text(
                            text = "${filter.labelFa} (${PersianCurrencyEngine.toPersianDigits(count.toString())})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Sort selector
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = "مرتب‌سازی:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PaymentHistorySortOrder.entries.forEach { order ->
                    val isSelected = sortOrder == order
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) ext.positive.copy(alpha = 0.16f) else Color.Transparent,
                        border = BorderStroke(
                            0.8.dp,
                            if (isSelected) ext.positive else ext.cardBorderTop.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.tarazinoPressScale(
                            scaleDown = 0.95f,
                            onClick = { sortOrder = order }
                        )
                    ) {
                        Text(
                            text = order.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) ext.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Payment History Entries Grouped by Jalali Month
            if (report.filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = if (report.allPaidRecordsCount == 0) {
                                "هنوز هیچ قسط پرداخت‌شده‌ای در تاریخچه ثبت نشده است."
                            } else {
                                "موردی مطابق با فیلتر وضعیت یا عبارت جستجو یافت نشد."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (statusFilter != PaymentHistoryStatusFilter.ALL || searchQuery.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    statusFilter = PaymentHistoryStatusFilter.ALL
                                    searchQuery = ""
                                }
                            ) {
                                Text("پاک کردن فیلترها", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                var remainingBudget = if (showAllExpanded || maxVisibleEntries <= 0) Int.MAX_VALUE else maxVisibleEntries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.groupedByMonth.forEach { monthGroup ->
                        if (remainingBudget <= 0) return@forEach
                        val visibleInGroup = monthGroup.entries.take(remainingBudget)
                        remainingBudget -= visibleInGroup.size

                        // Month Subtotal Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${monthGroup.monthTitleFa} (${PersianCurrencyEngine.toPersianDigits(monthGroup.monthEntryCount.toString())} پرداخت)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = PersianCurrencyEngine.formatAmount(
                                    monthGroup.monthPaidTotalToman,
                                    currencyUnit,
                                    privacyMasked = privacyMasked
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }

                        visibleInGroup.forEach { entry ->
                            PaymentHistoryLogEntryCard(
                                entry = entry,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onEditReceipt = { editingEntry = entry },
                                onPreviewAttachment = {
                                    if (entry.hasReceiptAttachment && !ReceiptAttachmentStorageHelper.isPdfAttachment(entry.receiptAttachmentUri)) {
                                        lightboxPreviewEntry = entry
                                    } else {
                                        editingEntry = entry
                                    }
                                },
                                onCopyReceipt = {
                                    val receiptText = PaymentHistoryLogEngine.formatShareableReceiptText(entry, currencyUnit)
                                    clipboard.setText(AnnotatedString(receiptText))
                                    onShowToast("متن کامل رسید پرداخت در کلیپ‌بورد کپی شد.")
                                },
                                onOpenLoan = entry.obligation?.let { ob ->
                                    onOpenObligation?.let { cb -> { cb(ob) } }
                                }
                            )
                        }
                    }

                    if (!showAllExpanded && maxVisibleEntries > 0 && report.filteredEntries.size > maxVisibleEntries) {
                        OutlinedButton(
                            onClick = { showAllExpanded = true },
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_history_show_all_btn")
                        ) {
                            Text(
                                text = "نمایش همه ${PersianCurrencyEngine.toPersianDigits(report.filteredEntries.size.toString())} پرداخت ثبت‌شده",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    editingEntry?.let { entry ->
        PaymentHistoryReceiptEditorDialog(
            entry = entry,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { editingEntry = null },
            onCopyReceipt = {
                val receiptText = PaymentHistoryLogEngine.formatShareableReceiptText(entry, currencyUnit)
                clipboard.setText(AnnotatedString(receiptText))
                onShowToast("متن کامل رسید پرداخت در کلیپ‌بورد کپی شد.")
            },
            onSaveReceipt = { tracking, note, paidDate, attachmentUri, attachmentLabel ->
                onUpdateReceiptDetails(
                    entry.installment,
                    tracking,
                    note,
                    paidDate,
                    attachmentUri,
                    attachmentLabel
                )
            }
        )
    }

    lightboxPreviewEntry?.let { entry ->
        ReceiptAttachmentLightboxDialog(
            localImagePath = entry.receiptAttachmentUri,
            titleFa = entry.receiptAttachmentLabel.ifBlank { "${entry.obligationTitle} • ${entry.installment.title}" },
            onDismiss = { lightboxPreviewEntry = null }
        )
    }
}

@Composable
private fun HistoryKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.09f),
        border = BorderStroke(0.85.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaymentHistoryLogEntryCard(
    entry: PaymentHistoryLogEntry,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onEditReceipt: () -> Unit,
    onPreviewAttachment: () -> Unit,
    onCopyReceipt: () -> Unit,
    onOpenLoan: (() -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    var inlineThumb by remember(entry.receiptAttachmentUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.receiptAttachmentUri) {
        inlineThumb = if (
            entry.hasReceiptAttachment &&
            !ReceiptAttachmentStorageHelper.isPdfAttachment(entry.receiptAttachmentUri)
        ) {
            ReceiptAttachmentStorageHelper.decodeReceiptThumbnail(entry.receiptAttachmentUri, maxDimensionPx = 220)
        } else {
            null
        }
    }
    val statusColor = when (entry.receiptStatus) {
        PaymentReceiptStatus.EARLY_PAID -> ext.positive
        PaymentReceiptStatus.ON_TIME_PAID -> MaterialTheme.colorScheme.primary
        PaymentReceiptStatus.LATE_PAID -> ext.danger
        PaymentReceiptStatus.PARTIAL_PAID -> ext.warning
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.36f else 0.50f),
        border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_row_${entry.installment.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = entry.obligationTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.counterpartyName} • ${entry.installment.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PersianCurrencyEngine.formatAmount(
                            entry.paidAmountToman,
                            currencyUnit,
                            privacyMasked = privacyMasked
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = entry.receiptStatus.shortBadgeFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Category badge + Date & Timeliness metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                entry.category?.let { cat ->
                    LoanCategoryColorBadge(category = cat, compact = true)
                }
                Text(
                    text = "پرداخت: ${JalaliCalendarEngine.formatJalaliShortText(entry.paidDateJalali)} • ${entry.timelinessSummaryFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp)
                )
            }

            // Late fee / Discount / Remaining chips if applicable
            if (entry.lateFeeToman > 0L || entry.discountToman > 0L || entry.remainingToman > 0L) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    if (entry.lateFeeToman > 0L) {
                        Text(
                            text = "جریمه: ${PersianCurrencyEngine.formatAmount(entry.lateFeeToman, currencyUnit, privacyMasked = privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.danger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (entry.discountToman > 0L) {
                        Text(
                            text = "تخفیف: ${PersianCurrencyEngine.formatAmount(entry.discountToman, currencyUnit, privacyMasked = privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.positive,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (entry.remainingToman > 0L) {
                        Text(
                            text = "مانده قسط: ${PersianCurrencyEngine.formatAmount(entry.remainingToman, currencyUnit, privacyMasked = privacyMasked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.warning,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Inline Receipt Attachment, Note & Tracking Code Box (tapping opens receipt/note modal)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.65f else 0.90f),
                border = BorderStroke(
                    0.85.dp,
                    if (entry.hasReceiptAttachment) ext.positive.copy(alpha = 0.42f) else ext.cardBorderTop
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditReceipt)
                    .testTag("payment_history_receipt_box_${entry.installment.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (entry.hasReceiptAttachment) {
                        val isPdf = ReceiptAttachmentStorageHelper.isPdfAttachment(entry.receiptAttachmentUri)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onPreviewAttachment)
                                .testTag("payment_history_attachment_preview_${entry.installment.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            if (!isPdf && inlineThumb != null) {
                                Image(
                                    bitmap = inlineThumb!!.asImageBitmap(),
                                    contentDescription = "تصویر پیوست رسید پرداخت",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                )
                            } else {
                                TarazinoIconBadge(
                                    icon = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.AttachFile,
                                    accentColor = if (isPdf) ext.danger else ext.positive,
                                    size = 38.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 9.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.receiptAttachmentLabel.ifBlank {
                                        if (isPdf) "سند PDF رسید پرداخت" else "تصویر رسید پرداخت"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPdf) "فایل پیوست‌شده • لمس برای مدیریت" else "تصویر رسید • لمس برای بزرگ‌نمایی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.positive,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (entry.trackingCode.isNotBlank() || entry.receiptNote.isNotBlank()) {
                        if (entry.trackingCode.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "کد پیگیری: ${entry.trackingCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (entry.receiptNote.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = ext.positive,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = entry.receiptNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (!entry.hasReceiptAttachment) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "برای پیوست تصویر رسید یا ثبت یادداشت پرداخت لمس کنید.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenLoan != null) {
                    TextButton(
                        onClick = onOpenLoan,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("پرونده", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(
                    onClick = onCopyReceipt,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("کپی رسید", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onEditReceipt,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("payment_history_edit_receipt_btn_${entry.installment.id}")
                ) {
                    Icon(
                        imageVector = if (entry.hasReceiptAttachment) Icons.Default.EditNote else Icons.Default.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (entry.hasReceiptDetails) "رسید و یادداشت" else "پیوست رسید / یادداشت",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Full-screen RTL modal wrapper around [PaymentHistoryLogCard] for viewing the complete payment
 * history & receipts from the Portfolio screen or expanded from Reports.
 */
@Composable
fun PaymentHistoryLogFullScreenDialog(
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<LoanCategoryEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onUpdateReceiptDetails: (
        installment: InstallmentEntity,
        trackingCode: String,
        receiptNote: String,
        paidDateJalali: String,
        attachmentUri: String,
        attachmentLabel: String
    ) -> Unit,
    onShowToast: (String) -> Unit,
    onOpenObligation: ((ObligationEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp)
                .testTag("payment_history_fullscreen_dialog")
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
                        text = "دفتر جامع تاریخچه پرداخت‌ها و رسیدها",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن تاریخچه پرداخت‌ها"
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "fullscreen_payment_history_card") {
                        PaymentHistoryLogCard(
                            installments = installments,
                            obligations = obligations,
                            counterparties = counterparties,
                            loanCategories = loanCategories,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked,
                            onUpdateReceiptDetails = onUpdateReceiptDetails,
                            onShowToast = onShowToast,
                            onOpenObligation = onOpenObligation?.let { cb ->
                                { ob ->
                                    onDismiss()
                                    cb(ob)
                                }
                            },
                            maxVisibleEntries = 0
                        )
                    }
                }
            }
        }
    }
}
