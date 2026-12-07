package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.domain.LoanInstallmentScheduleReminderEngine
import com.example.domain.LoanReminderUrgency
import com.example.domain.ScheduledLoanPaymentNotification
import com.example.notification.UpcomingLoanPaymentWorkScheduler
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Interactive Control & Queue Preview Card for the WorkManager Loan & Installment
 * Scheduled Push Notification Worker ([UpcomingLoanPaymentWorkScheduler]).
 */
@Composable
fun LoanInstallmentWorkManagerCard(
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val scope = rememberCoroutineScope()

    var isEnabled by remember { mutableStateOf(UpcomingLoanPaymentWorkScheduler.isEnabled(context)) }
    var hasPermission by remember { mutableStateOf(UpcomingLoanPaymentWorkScheduler.hasNotificationPermission(context)) }
    var leadDays by remember { mutableIntStateOf(UpcomingLoanPaymentWorkScheduler.getLeadDays(context)) }
    var reminderHour by remember { mutableIntStateOf(UpcomingLoanPaymentWorkScheduler.getReminderHour24(context)) }
    var syncedCount by remember { mutableIntStateOf(UpcomingLoanPaymentWorkScheduler.getLastScheduledCount(context)) }

    val plan = remember(
        installments,
        obligations,
        counterparties,
        leadDays,
        reminderHour,
        currencyUnit,
        privacyMasked
    ) {
        LoanInstallmentScheduleReminderEngine.buildSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            todayJalali = JalaliCalendarEngine.todayJalali(),
            leadDays = leadDays,
            reminderHour24 = reminderHour,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            isEnabled = true
            UpcomingLoanPaymentWorkScheduler.setEnabled(context, true)
            scope.launch {
                val synced = withContext(Dispatchers.IO) {
                    UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(context)
                }
                syncedCount = synced.futureScheduledItems.size + synced.immediateItems.size
                onShowToast("زمان‌بندی اعلان اقساط در WorkManager فعال و همگام شد")
            }
        } else {
            onShowToast("برای دریافت اعلان محلی اقساط، مجوز اعلان لازم است")
        }
    }

    val activeAccent = if (isEnabled && hasPermission) ext.positive else ext.warning

    TarazinoGlassCard(
        accentBorderColor = activeAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("loan_installment_workmanager_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header
            TarazinoSectionHeader(
                title = "زمان‌بند خودکار اعلان اقساط و وام (WorkManager)",
                subtitle = "ارسال اعلان محلی دقیق برای هر قسط با دکمه ثبت پرداخت سریع و تعویق",
                icon = Icons.Filled.AlarmOn,
                accentColor = activeAccent,
                trailing = {
                    val countToShow = maxOf(syncedCount, plan.allPlannedItems.size)
                    TarazinoStatusPill(
                        text = when {
                            !isEnabled -> "غیرفعال"
                            !hasPermission -> "نیازمند مجوز"
                            else -> "${PersianCurrencyEngine.toPersianDigits(countToShow.toString())} قسط زمان‌بندی‌شده"
                        },
                        accentColor = activeAccent
                    )
                }
            )

            // 2. Master Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "یادآور پس‌زمینه بر اساس برنامه اقساط",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اعلان ${PersianCurrencyEngine.toPersianDigits(leadDays.toString())} روز قبل از سررسید، ساعت ${LoanInstallmentScheduleReminderEngine.formatHour24Fa(reminderHour)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { checked ->
                            isEnabled = checked
                            UpcomingLoanPaymentWorkScheduler.setEnabled(context, checked)
                            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (checked) {
                                scope.launch {
                                    val synced = withContext(Dispatchers.IO) {
                                        UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(context)
                                    }
                                    syncedCount = synced.futureScheduledItems.size + synced.immediateItems.size
                                }
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("loan_workmanager_enable_switch")
                    )
                }
            }

            // 3. Lead Days Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "بازه هشدار پیش از سررسید قسط:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 3, 5, 7, 14).forEach { daysOption ->
                        val selected = leadDays == daysOption
                        FilterChip(
                            selected = selected,
                            onClick = {
                                leadDays = daysOption
                                UpcomingLoanPaymentWorkScheduler.setLeadDays(context, daysOption)
                            },
                            label = {
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(daysOption.toString())} روز قبل",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeAccent.copy(alpha = 0.18f),
                                selectedLabelColor = activeAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("loan_workmanager_lead_${daysOption}d")
                        )
                    }
                }
            }

            // 4. Preferred Reminder Hour Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "ساعت ارسال یادآور محلی:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(8, 9, 12, 18, 20).forEach { hourOption ->
                        val selected = reminderHour == hourOption
                        FilterChip(
                            selected = selected,
                            onClick = {
                                reminderHour = hourOption
                                UpcomingLoanPaymentWorkScheduler.setReminderHour24(context, hourOption)
                            },
                            label = {
                                Text(
                                    text = LoanInstallmentScheduleReminderEngine.formatHour24Fa(hourOption),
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
                                .testTag("loan_workmanager_hour_$hourOption")
                        )
                    }
                }
            }

            // 5. Upcoming Scheduled Queue Preview
            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))
            if (plan.allPlannedItems.isEmpty()) {
                Text(
                    text = "قسط پرداخت‌نشده‌ای در ۴۵ روز آینده یافت نشد. با ثبت وام یا قسط جدید، WorkManager به صورت خودکار یادآور آن را زمان‌بندی می‌کند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "صف اعلان‌های زمان‌بندی‌شده (${PersianCurrencyEngine.toPersianDigits(plan.allPlannedItems.size.toString())} قسط پیش‌رو):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    plan.allPlannedItems.take(4).forEach { item ->
                        ScheduledInstallmentPreviewRow(
                            item = item,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }
                }
            }

            // 6. Action Buttons: Sync WorkManager Schedule & Send Test Notification
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val synced = withContext(Dispatchers.IO) {
                                UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(context)
                            }
                            syncedCount = synced.futureScheduledItems.size + synced.immediateItems.size
                            onShowToast(
                                "برنامه ${PersianCurrencyEngine.toPersianDigits(syncedCount.toString())} یادآور قسط در WorkManager همگام‌سازی شد"
                            )
                        }
                    },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("loan_workmanager_sync_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "همگام‌سازی صف",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !UpcomingLoanPaymentWorkScheduler.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val nextItem = plan.allPlannedItems.firstOrNull()
                            if (nextItem != null) {
                                val posted = UpcomingLoanPaymentWorkScheduler.postInstallmentNotification(
                                    context = context,
                                    item = nextItem,
                                    ignoreDeduplication = true
                                )
                                UpcomingLoanPaymentWorkScheduler.triggerImmediateScheduleSync(context, forceNotifyNext = false)
                                onShowToast(
                                    if (posted) "اعلان آزمایشی قسط بعدی با دکمه‌های پرداخت/تعویق ارسال شد"
                                    else "ارسال اعلان مسدود است؛ مجوز اعلان دستگاه را بررسی کنید"
                                )
                            } else {
                                UpcomingLoanPaymentWorkScheduler.triggerImmediateScheduleSync(context, forceNotifyNext = false)
                                onShowToast("قسط پیش‌رویی در جدول ثبت نشده است")
                            }
                        }
                    },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("loan_workmanager_test_push_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "تست اعلان قسط",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduledInstallmentPreviewRow(
    item: ScheduledLoanPaymentNotification,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val badgeColor = when (item.urgency) {
        LoanReminderUrgency.OVERDUE -> MaterialTheme.colorScheme.error
        LoanReminderUrgency.DUE_TODAY -> ext.warning
        LoanReminderUrgency.DUE_SOON -> MaterialTheme.colorScheme.primary
        LoanReminderUrgency.SCHEDULED_FUTURE -> ext.positive
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.obligationTitle} (قسط ${PersianCurrencyEngine.toPersianDigits(item.installmentNumber.toString())})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "اعلان: ${item.reminderTriggerVerboseFa} ساعت ${LoanInstallmentScheduleReminderEngine.formatHour24Fa(item.reminderHour24)} • سررسید: ${item.dueDateVerboseFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = PersianCurrencyEngine.formatCompactAmount(
                        item.remainingAmountToman,
                        currencyUnit,
                        privacyMasked
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.urgency.badgeFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
