package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.EventType
import com.example.data.ObligationEntity
import com.example.ui.theme.LocalTarazinoColors

/**
 * Dialog for creating a new Room [com.example.data.EventEntity] (loan due date, payment milestone,
 * Sayadi check maturity, or reminder) with native Persian (Jalali) calendar date selection.
 */
@Composable
fun AddPersianEventDialog(
    initialDateJalali: String,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        eventType: EventType,
        dateJalali: String,
        amountToman: Long,
        obligationId: Long?,
        counterpartyName: String,
        notes: String
    ) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val counterpartyMap = remember(counterparties) { counterparties.associateBy { it.id } }

    var title by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(EventType.PAYMENT_MILESTONE) }
    var dateJalali by remember { mutableStateOf(JalaliCalendarEngine.normalizeJalaliDate(initialDateJalali)) }
    var amountInput by remember { mutableStateOf("") }
    var selectedObligationId by remember { mutableStateOf<Long?>(null) }
    var notes by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedAmountToman = remember(amountInput) {
        val asciiDigits = PersianCurrencyEngine.toEnglishDigits(amountInput).filter { it.isDigit() }
        asciiDigits.toLongOrNull() ?: 0L
    }
    val canSave = title.trim().isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("add_persian_event_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ثبت رویداد یا نقطه عطف جدید",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_event_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن"
                        )
                    }
                }

                // Event Type Selector
                Text(
                    text = "نوع رویداد",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EventType.entries.forEach { type ->
                        val accent = Color(type.colorHex)
                        val selected = selectedType == type
                        FilterChip(
                            selected = selected,
                            onClick = { selectedType = type },
                            label = {
                                Text(
                                    text = type.badgeFa,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            modifier = Modifier.testTag("add_event_type_${type.name.lowercase()}")
                        )
                    }
                }

                // Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان سررسید یا نقطه عطف") },
                    placeholder = { Text("مثلاً: تسویه ۵۰٪ وام مهر ایران") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )

                // Jalali Date Picker Trigger
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .testTag("event_jalali_date_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "انتخاب تاریخ شمسی",
                                tint = ext.positive
                            )
                            Text(
                                text = "تاریخ شمسی",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = JalaliCalendarEngine.formatJalaliVerbose(dateJalali),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.positive
                        )
                    }
                }

                // Optional Amount Input
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("مبلغ (تومان - اختیاری)") },
                    placeholder = { Text("مثلاً: 5000000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_amount_input")
                )

                // Optional Linked Obligation Selector
                if (obligations.isNotEmpty()) {
                    Text(
                        text = "اتصال به وام / تعهد (اختیاری)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedObligationId == null,
                            onClick = { selectedObligationId = null },
                            label = { Text("بدون اتصال") }
                        )
                        obligations.forEach { ob ->
                            FilterChip(
                                selected = selectedObligationId == ob.id,
                                onClick = { selectedObligationId = ob.id },
                                label = { Text(ob.title) }
                            )
                        }
                    }
                }

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("یادداشت (اختیاری)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_notes_input")
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("add_event_cancel_button")
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            val linkedOb = selectedObligationId?.let { id ->
                                obligations.firstOrNull { it.id == id }
                            }
                            val cpName = linkedOb?.let { counterpartyMap[it.counterpartyId]?.name }.orEmpty()
                            onSave(
                                title.trim(),
                                selectedType,
                                dateJalali,
                                parsedAmountToman,
                                selectedObligationId,
                                cpName,
                                notes.trim()
                            )
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.positive,
                            contentColor = ext.onPositive
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("add_event_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "ذخیره رویداد",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ذخیره در تقویم", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerModal(
            initialDateJalali = dateJalali,
            onDismiss = { showDatePicker = false },
            onConfirmDate = { selected ->
                dateJalali = JalaliCalendarEngine.normalizeJalaliDate(selected)
                showDatePicker = false
            }
        )
    }
}
