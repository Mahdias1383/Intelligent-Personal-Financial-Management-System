package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PersianCurrencyEngine
import com.example.domain.AdvanceReminderSettings
import com.example.ui.theme.LocalTarazinoColors

/**
 * Modular, interactive advance reminder customization controls for both
 * loan payments and general installment due dates.
 */
@Composable
fun AdvanceReminderCustomizationSection(
    settings: AdvanceReminderSettings,
    enabled: Boolean,
    accentColor: Color,
    onSettingsChanged: (AdvanceReminderSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    var showDeliveryAdvanced by remember { mutableStateOf(false) }
    var customLoanDayDraft by remember { mutableIntStateOf(10) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("advance_reminder_customization_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Bank Loan Payments Advance Lead Days (Multi-select)
        CategoryAdvanceReminderBlock(
            title = "یادآور پیش‌ازموعد اقساط وام بانکی",
            subtitle = if (settings.includeLoanPayments) {
                AdvanceReminderSettings.formatLeadDaysSummaryFa(
                    leadDays = settings.loanPaymentLeadDays,
                    includeDueDate = settings.notifyOnDueDate
                )
            } else {
                "غیرفعال برای وام‌های بانکی"
            },
            icon = Icons.Filled.AccountBalance,
            checked = settings.includeLoanPayments,
            enabled = enabled,
            accentColor = accentColor,
            selectedDays = settings.loanPaymentLeadDays,
            switchTestTag = "reminder_include_loans_switch",
            chipTagPrefix = "reminder_loan_day",
            onCheckedChange = { onSettingsChanged(settings.copy(includeLoanPayments = it)) },
            onToggleDay = { day ->
                val next = settings.loanPaymentLeadDays.toMutableSet().apply {
                    if (contains(day)) remove(day) else add(day)
                }
                onSettingsChanged(settings.copy(loanPaymentLeadDays = next))
            }
        )

        // Optional Custom Advance Day Adder (1..30) for Loans
        if (enabled && settings.includeLoanPayments) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "افزودن بازه دلخواه وام (۱ تا ۳۰ روز):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { customLoanDayDraft = (customLoanDayDraft - 1).coerceIn(1, 30) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("reminder_custom_day_minus_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "کاهش روز دلخواه",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits(customLoanDayDraft.toString())} روز",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    IconButton(
                        onClick = { customLoanDayDraft = (customLoanDayDraft + 1).coerceIn(1, 30) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("reminder_custom_day_plus_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "افزایش روز دلخواه",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    val alreadyAdded = customLoanDayDraft in settings.loanPaymentLeadDays
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            val next = settings.loanPaymentLeadDays.toMutableSet().apply {
                                if (contains(customLoanDayDraft)) remove(customLoanDayDraft) else add(customLoanDayDraft)
                            }
                            onSettingsChanged(settings.copy(loanPaymentLeadDays = next))
                        },
                        label = {
                            Text(
                                text = if (alreadyAdded) "حذف" else "افزودن",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("reminder_custom_day_apply_btn")
                    )
                }
            }
        }

        // 2. General Installments / BNPL / Check Due Dates Advance Lead Days (Multi-select)
        CategoryAdvanceReminderBlock(
            title = "یادآور پیش‌ازموعد سایر اقساط و سررسیدها",
            subtitle = if (settings.includeInstallmentDues) {
                AdvanceReminderSettings.formatLeadDaysSummaryFa(
                    leadDays = settings.installmentDueLeadDays,
                    includeDueDate = settings.notifyOnDueDate
                )
            } else {
                "غیرفعال برای خرید اقساطی، قرض و چک"
            },
            icon = Icons.Filled.ReceiptLong,
            checked = settings.includeInstallmentDues,
            enabled = enabled,
            accentColor = MaterialTheme.colorScheme.primary,
            selectedDays = settings.installmentDueLeadDays,
            switchTestTag = "reminder_include_installments_switch",
            chipTagPrefix = "reminder_inst_day",
            onCheckedChange = { onSettingsChanged(settings.copy(includeInstallmentDues = it)) },
            onToggleDay = { day ->
                val next = settings.installmentDueLeadDays.toMutableSet().apply {
                    if (contains(day)) remove(day) else add(day)
                }
                onSettingsChanged(settings.copy(installmentDueLeadDays = next))
            }
        )

        // 3. Due-Date Morning Alert & Daily Overdue Escalation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border = BorderStroke(0.75.dp, ext.cardBorderTop.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompactToggleRow(
                    title = "یادآور در خود روز سررسید",
                    subtitle = "ارسال هشدار نهایی در صبح روز سررسید قسط",
                    icon = Icons.Filled.CalendarToday,
                    checked = settings.notifyOnDueDate,
                    enabled = enabled,
                    testTag = "reminder_notify_due_date_switch",
                    onCheckedChange = { onSettingsChanged(settings.copy(notifyOnDueDate = it)) }
                )
                HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.3f))
                CompactToggleRow(
                    title = "پیگیری روزانه اقساط معوق",
                    subtitle = "تکرار یادآور برای اقساطی که از سررسیدشان گذشته است",
                    icon = Icons.Filled.NotificationsOff,
                    checked = settings.notifyOverdueDaily,
                    enabled = enabled,
                    testTag = "reminder_notify_overdue_switch",
                    onCheckedChange = { onSettingsChanged(settings.copy(notifyOverdueDaily = it)) }
                )
            }
        }

        // 4. Exact Reminder Time Selector (Presets + Hour/Minute Fine Control)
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
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ساعت و دقیقه ارسال یادآور:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = AdvanceReminderSettings.formatTime24Fa(settings.reminderHour24, settings.reminderMinute),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("reminder_selected_time_label")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(8 to 0, 9 to 0, 9 to 30, 12 to 0, 18 to 0, 20 to 0).forEach { (h, m) ->
                    val selected = settings.reminderHour24 == h && settings.reminderMinute == m
                    FilterChip(
                        selected = selected,
                        enabled = enabled,
                        onClick = { onSettingsChanged(settings.copy(reminderHour24 = h, reminderMinute = m)) },
                        label = {
                            Text(
                                text = AdvanceReminderSettings.formatTime24Fa(h, m),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("loan_workmanager_hour_${h}_$m")
                    )
                }
            }

            // Fine Hour & 15-Minute Adjustment Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        val nextH = (settings.reminderHour24 + 23) % 24
                        onSettingsChanged(settings.copy(reminderHour24 = nextH))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_hour_minus_btn")
                ) {
                    Text("-۱ ساعت", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        val nextM = when (settings.reminderMinute) {
                            in 0..14 -> 15
                            in 15..29 -> 30
                            in 30..44 -> 45
                            else -> 0
                        }
                        onSettingsChanged(settings.copy(reminderMinute = nextM))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_minute_step_btn")
                ) {
                    Text("+۱۵ دقیقه", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        val nextH = (settings.reminderHour24 + 1) % 24
                        onSettingsChanged(settings.copy(reminderHour24 = nextH))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("reminder_hour_plus_btn")
                ) {
                    Text("+۱ ساعت", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            if (settings.isShiftedByQuietHours()) {
                val (effH, effM) = settings.resolveEffectiveDeliveryTime()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.warning.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, ext.warning.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_quiet_hours_shift_notice")
                ) {
                    Text(
                        text = "ساعت انتخابی در بازه سکوت است؛ اعلان خودکار به ساعت ${AdvanceReminderSettings.formatTime24Fa(effH, effM)} منتقل می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 5. Expandable Advanced Delivery Settings: Quiet Hours, Sound, Vibration & Default Snooze
        OutlinedButton(
            onClick = { showDeliveryAdvanced = !showDeliveryAdvanced },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("reminder_toggle_advanced_delivery_btn")
        ) {
            Icon(
                imageVector = if (showDeliveryAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (showDeliveryAdvanced) {
                    "بستن تنظیمات ساعات سکوت، صدا و تعویق"
                } else {
                    "ساعات سکوت، صدا، لرزش و مدت تعویق پیش‌فرض"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (showDeliveryAdvanced) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                border = BorderStroke(0.75.dp, ext.cardBorderTop.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_advanced_delivery_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quiet Hours Switch + Window Presets
                    CompactToggleRow(
                        title = "ساعات سکوت شبانه",
                        subtitle = "عدم ارسال اعلان از ${AdvanceReminderSettings.formatTime24Fa(settings.quietStartHour24, 0)} تا ${AdvanceReminderSettings.formatTime24Fa(settings.quietEndHour24, 0)}",
                        icon = Icons.Filled.Bedtime,
                        checked = settings.quietHoursEnabled,
                        enabled = enabled,
                        testTag = "reminder_quiet_hours_switch",
                        onCheckedChange = { onSettingsChanged(settings.copy(quietHoursEnabled = it)) }
                    )

                    if (settings.quietHoursEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("۲۲ تا ۰۷", 22, 7),
                                Triple("۲۳ تا ۰۸", 23, 8),
                                Triple("۲۱ تا ۰۸", 21, 8),
                                Triple("۰۰ تا ۰۷", 0, 7)
                            ).forEach { (label, startH, endH) ->
                                val selected = settings.quietStartHour24 == startH && settings.quietEndHour24 == endH
                                FilterChip(
                                    selected = selected,
                                    enabled = enabled,
                                    onClick = {
                                        onSettingsChanged(
                                            settings.copy(quietStartHour24 = startH, quietEndHour24 = endH)
                                        )
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("reminder_quiet_preset_${startH}_$endH")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))

                    // Sound & Vibration Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.soundEnabled,
                            enabled = enabled,
                            onClick = { onSettingsChanged(settings.copy(soundEnabled = !settings.soundEnabled)) },
                            leadingIcon = {
                                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("صدای اعلان", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("reminder_sound_chip")
                        )
                        FilterChip(
                            selected = settings.vibrationEnabled,
                            enabled = enabled,
                            onClick = { onSettingsChanged(settings.copy(vibrationEnabled = !settings.vibrationEnabled)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("لرزش دستگاه", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("reminder_vibration_chip")
                        )
                    }

                    // Default Snooze Duration Picker
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Snooze,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "مدت پیش‌فرض دکمه تعویق در اعلان:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdvanceReminderSettings.PRESET_SNOOZE_DAY_OPTIONS.forEach { snoozeDays ->
                                val selected = settings.snoozeDefaultDays == snoozeDays
                                FilterChip(
                                    selected = selected,
                                    enabled = enabled,
                                    onClick = { onSettingsChanged(settings.copy(snoozeDefaultDays = snoozeDays)) },
                                    label = {
                                        Text(
                                            text = "${PersianCurrencyEngine.toPersianDigits(snoozeDays.toString())} روز",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("reminder_snooze_${snoozeDays}d")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryAdvanceReminderBlock(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    accentColor: Color,
    selectedDays: Set<Int>,
    switchTestTag: String,
    chipTagPrefix: String,
    onCheckedChange: (Boolean) -> Unit,
    onToggleDay: (Int) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val allDayOptions = remember(selectedDays) {
        (AdvanceReminderSettings.PRESET_ADVANCE_DAY_OPTIONS + selectedDays)
            .distinct()
            .sorted()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (checked && enabled) accentColor.copy(alpha = 0.38f) else ext.cardBorderTop.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked && enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(switchTestTag)
                )
            }

            if (checked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allDayOptions.forEach { day ->
                        val isSelected = day in selectedDays
                        FilterChip(
                            selected = isSelected,
                            enabled = enabled,
                            onClick = { onToggleDay(day) },
                            label = {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(day.toString())} روز قبل",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${chipTagPrefix}_${day}d")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        )
    }
}
