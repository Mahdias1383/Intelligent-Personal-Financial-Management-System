package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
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
import com.example.domain.AdvanceReminderSettings
import com.example.domain.LoanInstallmentScheduleReminderEngine
import com.example.domain.LoanReminderUrgency
import com.example.domain.ScheduledLoanPaymentNotification
import com.example.notification.UpcomingLoanPaymentWorkScheduler
import com.example.ui.theme.LocalTarazinoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Interactive Control, Advance Reminder Customization & Live Queue Preview Card
 * for the WorkManager Loan & Installment Scheduled Push Notification Worker
 * ([UpcomingLoanPaymentWorkScheduler]).
 */
@Composable
fun LoanInstallmentWorkManagerCard(
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onAdvanceDaysSynced: ((Int) -> Unit)? = null,
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(UpcomingLoanPaymentWorkScheduler.getSettings(context)) }
    var hasPermission by remember { mutableStateOf(UpcomingLoanPaymentWorkScheduler.hasNotificationPermission(context)) }
    var syncedCount by remember { mutableIntStateOf(UpcomingLoanPaymentWorkScheduler.getLastScheduledCount(context)) }

    fun applySettingsUpdate(updated: AdvanceReminderSettings) {
        val clean = updated.sanitized()
        settings = clean
        UpcomingLoanPaymentWorkScheduler.saveSettings(context, clean, rescheduleNow = true)
        onAdvanceDaysSynced?.invoke(clean.maxActiveLeadDays())
        if (clean.enabled) {
            scope.launch {
                val synced = withContext(Dispatchers.IO) {
                    UpcomingLoanPaymentWorkScheduler.syncScheduleWithWorkManager(context)
                }
                syncedCount = synced.futureScheduledItems.size + synced.immediateItems.size
            }
        } else {
            syncedCount = 0
        }
    }

    val plan = remember(
        installments,
        obligations,
        counterparties,
        settings,
        currencyUnit,
        privacyMasked
    ) {
        LoanInstallmentScheduleReminderEngine.buildCustomSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            settings = settings,
            todayJalali = JalaliCalendarEngine.todayJalali(),
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            applySettingsUpdate(settings.copy(enabled = true))
            onShowToast("زمان‌بندی اعلان پیش‌ازموعد اقساط در WorkManager فعال و همگام شد")
        } else {
            onShowToast("برای دریافت اعلان محلی اقساط، مجوز اعلان لازم است")
        }
    }

    val activeAccent = if (settings.enabled && hasPermission) ext.positive else ext.warning
    val (effectiveHour, effectiveMinute) = settings.resolveEffectiveDeliveryTime()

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
                title = "تنظیمات یادآور پیش‌ازموعد وام‌ها و سررسید اقساط",
                subtitle = "شخصی‌سازی بازه هشدار، ساعت ارسال، ساعات سکوت و زمان‌بندی خودکار WorkManager",
                icon = Icons.Filled.AlarmOn,
                accentColor = activeAccent,
                trailing = {
                    val countToShow = if (!settings.enabled) 0 else maxOf(syncedCount, plan.allPlannedItems.size)
                    TarazinoStatusPill(
                        text = when {
                            !settings.enabled -> "غیرفعال"
                            !hasPermission -> "نیازمند مجوز"
                            else -> "${PersianCurrencyEngine.toPersianDigits(countToShow.toString())} یادآور فعال"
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
                            text = "یادآور پس‌زمینه وام‌ها و سررسید اقساط",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.enabled) {
                                "حداکثر ${PersianCurrencyEngine.toPersianDigits(settings.maxActiveLeadDays().toString())} روز قبل • ساعت ${AdvanceReminderSettings.formatTime24Fa(effectiveHour, effectiveMinute)}"
                            } else {
                                "همه یادآورهای زمان‌بندی‌شده متوقف هستند"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { checked ->
                            applySettingsUpdate(settings.copy(enabled = checked))
                            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("loan_workmanager_enable_switch")
                    )
                }
            }

            // 3. Full Advance Reminder Customization Controls
            AdvanceReminderCustomizationSection(
                settings = settings,
                enabled = settings.enabled,
                accentColor = activeAccent,
                onSettingsChanged = { updated -> applySettingsUpdate(updated) }
            )

            // 4. Live Upcoming Multi-Stage Scheduled Queue Preview
            HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))
            if (!settings.enabled) {
                Text(
                    text = "یادآور خودکار غیرفعال است. برای دریافت اعلان پیش‌ازموعد وام‌ها و اقساط، کلید بالا را فعال کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (plan.allPlannedItems.isEmpty()) {
                Text(
                    text = "با تنظیمات فعلی، یادآور فعالی برای ۴۵ روز آینده در صف نیست. با ثبت وام یا قسط جدید، یادآورها خودکار زمان‌بندی می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "پیش‌نمایش صف یادآورها (${PersianCurrencyEngine.toPersianDigits(plan.allPlannedItems.size.toString())} اعلان زمان‌بندی‌شده):",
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

            // 5. Action Buttons: Sync WorkManager Schedule & Send Test Notification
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
                                "برنامه ${PersianCurrencyEngine.toPersianDigits(syncedCount.toString())} یادآور با تنظیمات شما همگام‌سازی شد"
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
                                    if (posted) "اعلان آزمایشی قسط بعدی با تنظیمات سفارشی شما ارسال شد"
                                    else "ارسال اعلان مسدود است؛ مجوز اعلان دستگاه را بررسی کنید"
                                )
                            } else {
                                UpcomingLoanPaymentWorkScheduler.triggerImmediateScheduleSync(context, forceNotifyNext = false)
                                onShowToast("قسط پیش‌رویی متناسب با فیلترهای فعلی یافت نشد")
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
                    val timeFa = AdvanceReminderSettings.formatTime24Fa(item.reminderHour24, item.reminderMinute)
                    Text(
                        text = "اعلان: ${item.reminderTriggerVerboseFa} ساعت $timeFa • سررسید: ${item.dueDateVerboseFa}",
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
                        text = item.stageLabelFa.ifBlank { item.urgency.badgeFa },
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
