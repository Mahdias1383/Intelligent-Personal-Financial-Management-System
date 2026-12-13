package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.PaymentHistoryLogEntry
import com.example.ui.theme.LocalTarazinoColors

private val RECEIPT_NOTE_PRESETS_FA = listOf(
    "کارت‌به‌کارت بانکی",
    "انتقال پایا / ساتنا",
    "برداشت خودکار از حساب",
    "پرداخت از موبایل‌بانک",
    "پرداخت نقدی / حضوری"
)

/**
 * RTL Glass Dialog for viewing, copying, and editing receipt notes, tracking/reference codes,
 * and payment date for any paid or partially paid installment.
 */
@Composable
fun PaymentHistoryReceiptEditorDialog(
    entry: PaymentHistoryLogEntry,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onCopyReceipt: () -> Unit,
    onSaveReceipt: (trackingCode: String, receiptNote: String, paidDateJalali: String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    var trackingCode by remember(entry.installment.id) { mutableStateOf(entry.trackingCode) }
    var receiptNote by remember(entry.installment.id) { mutableStateOf(entry.receiptNote) }
    var paidDateJalali by remember(entry.installment.id) { mutableStateOf(entry.paidDateJalali) }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
                .testTag("payment_receipt_editor_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item(key = "receipt_editor_body") {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        TarazinoSectionHeader(
                            title = "جزئیات و یادداشت رسید پرداخت",
                            subtitle = "${entry.obligationTitle} • ${entry.installment.title}",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            accentColor = ext.positive
                        )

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
                                        contentDescription = "کپی رسید",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("کپی رسید", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                                "$receiptNote • $preset"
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
                                onClick = onDismiss,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(0.85f)
                            ) {
                                Text("انصراف", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    onSaveReceipt(trackingCode.trim(), receiptNote.trim(), paidDateJalali)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("payment_receipt_save_btn")
                            ) {
                                Text("ذخیره یادداشت رسید", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
