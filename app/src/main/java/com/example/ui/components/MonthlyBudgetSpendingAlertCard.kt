package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.notification.BudgetMilestoneCheckpoint
import com.example.notification.BudgetSpendingMilestoneTier
import com.example.notification.MonthlyBudgetSpendingAlertEvaluator
import com.example.notification.MonthlyBudgetSpendingAlertNotificationManager
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive control & real-time monitor card for the Automated Monthly Budget Notification System
 * that alerts users when their current month's spending reaches 50%, 80%, and 100% of their
 * set monthly spending limit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyBudgetSpendingAlertCard(
    categories: List<BudgetCategoryEntity>,
    activeYear: Int? = null,
    activeMonth: Int? = null,
    fallbackMonthlyLimitToman: Long = 0L,
    fallbackMonthlySpentToman: Long = 0L,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenBudgetTracker: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extColors = LocalTarazinoColors.current

    val todayParsed = remember {
        JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
    }
    val targetYear = activeYear ?: todayParsed.year
    val targetMonth = activeMonth ?: todayParsed.month

    var autoAlertsEnabled by remember {
        mutableStateOf(MonthlyBudgetSpendingAlertNotificationManager.isAutoBudgetAlertEnabled(context))
    }
    var alert50Enabled by remember {
        mutableStateOf(MonthlyBudgetSpendingAlertNotificationManager.isTierAlertEnabled(context, 50))
    }
    var alert80Enabled by remember {
        mutableStateOf(MonthlyBudgetSpendingAlertNotificationManager.isTierAlertEnabled(context, 80))
    }
    var alert100Enabled by remember {
        mutableStateOf(MonthlyBudgetSpendingAlertNotificationManager.isTierAlertEnabled(context, 100))
    }
    var feedbackBannerText by remember { mutableStateOf<String?>(null) }

    val evaluation = remember(
        targetYear,
        targetMonth,
        categories,
        fallbackMonthlyLimitToman,
        fallbackMonthlySpentToman,
        alert50Enabled,
        alert80Enabled,
        alert100Enabled,
        currencyUnit,
        privacyMasked
    ) {
        MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = targetYear,
            month = targetMonth,
            categories = categories,
            fallbackMonthlyLimitToman = fallbackMonthlyLimitToman,
            fallbackMonthlySpentToman = fallbackMonthlySpentToman,
            enable50PercentAlert = alert50Enabled,
            enable80PercentAlert = alert80Enabled,
            enable100PercentAlert = alert100Enabled,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val posted = MonthlyBudgetSpendingAlertNotificationManager.postBudgetMilestoneNotification(
                context = context,
                evaluation = evaluation,
                forceEvenIfBelow50 = true
            )
            feedbackBannerText = if (posted) {
                "اعلان وضعیت بودجه (${evaluation.highestReachedTier.badgeFa}) با موفقیت در نوار اعلان اندروید ارسال شد."
            } else {
                "ارسال اعلان انجام نشد؛ دسترسی اعلان دستگاه را بررسی کنید."
            }
        } else {
            feedbackBannerText = "برای دریافت هشدارهای ۵۰٪، ۸۰٪ و ۱۰۰٪ بودجه، مجوز اعلان اندروید را تایید کنید."
        }
    }

    val tierAccentColor = Color(evaluation.highestReachedTier.colorHex)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = extColors.dockSurface,
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    tierAccentColor.copy(alpha = 0.45f),
                    extColors.cardBorderBottom
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_budget_50_80_100_alert_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header Row + Master Automated Notification Switch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(tierAccentColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = if (autoAlertsEnabled) {
                                Icons.Default.NotificationsActive
                            } else {
                                Icons.Default.NotificationsOff
                            },
                            contentDescription = null,
                            tint = tierAccentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "سامانه اعلان خودکار ۵۰٪، ۸۰٪ و ۱۰۰٪ سقف بودجه",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "پایش لحظه‌ای مصرف ${evaluation.monthTitleFa} و هشدار مرحله‌ای",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = autoAlertsEnabled,
                    onCheckedChange = { enabled ->
                        autoAlertsEnabled = enabled
                        MonthlyBudgetSpendingAlertNotificationManager.setAutoBudgetAlertEnabled(
                            context,
                            enabled
                        )
                        if (enabled) {
                            MonthlyBudgetSpendingAlertNotificationManager.enqueueImmediateBudgetAlertCheck(
                                context = context,
                                forceNotify = false
                            )
                        }
                    },
                    modifier = Modifier.testTag("budget_milestone_auto_alert_switch")
                )
            }

            // 2. Active Status Banner (Current Tier + Notification Message Preview)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tierAccentColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, tierAccentColor.copy(alpha = 0.34f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_milestone_active_status_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (evaluation.highestReachedTier.isAlert) {
                                    Icons.Default.WarningAmber
                                } else {
                                    Icons.Default.CheckCircle
                                },
                                contentDescription = null,
                                tint = tierAccentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = evaluation.notificationTitleFa,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = tierAccentColor
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tierAccentColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = evaluation.highestReachedTier.badgeFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = tierAccentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = evaluation.notificationShortTextFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 3. Visual 3-Milestone Segmented Track (50% | 80% | 100%)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val progressFraction = (evaluation.utilizationPercent / 100f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("budget_milestone_50_80_100_track")
                ) {
                    // Filled Spending Progress
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF35B8AB),
                                        tierAccentColor
                                    )
                                )
                            )
                    )
                    // 50% Marker Tick
                    Row(modifier = Modifier.matchParentSize()) {
                        Spacer(modifier = Modifier.weight(0.50f))
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                        Spacer(modifier = Modifier.weight(0.30f))
                        // 80% Marker Tick
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                        Spacer(modifier = Modifier.weight(0.20f))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "۰٪ شروع ماه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "۵۰٪ میانه",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF35B8AB)
                    )
                    Text(
                        text = "۸۰٪ هشدار",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDAB978)
                    )
                    Text(
                        text = "۱۰۰٪ سقف کامل",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD96B6B)
                    )
                }
            }

            // 4. Three Interactive Milestone Checkpoint Cards (50%, 80%, 100%)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                evaluation.checkpoints.forEach { checkpoint ->
                    MilestoneCheckpointCard(
                        checkpoint = checkpoint,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        onToggleEnabled = { newEnabled ->
                            when (checkpoint.thresholdPercent) {
                                50 -> alert50Enabled = newEnabled
                                80 -> alert80Enabled = newEnabled
                                100 -> alert100Enabled = newEnabled
                            }
                            MonthlyBudgetSpendingAlertNotificationManager.setTierAlertEnabled(
                                context = context,
                                tierThresholdPercent = checkpoint.thresholdPercent,
                                enabled = newEnabled
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 5. Per-Category 50% / 80% / 100% Triggered Alerts Breakdown
            if (evaluation.categoryAlerts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "دسته‌هایی که از مرز ۵۰٪، ۸۰٪ یا ۱۰۰٪ عبور کرده‌اند:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        evaluation.categoryAlerts.forEach { catAlert ->
                            val chipColor = Color(catAlert.tier.colorHex)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = chipColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, chipColor.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "${catAlert.categoryNameFa}: ${
                                        PersianCurrencyEngine.toPersianDigits(catAlert.utilizationPercent.toString())
                                    }٪ (${
                                        PersianCurrencyEngine.toPersianDigits(catAlert.tier.thresholdPercent.toString())
                                    }٪+)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = chipColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Action Buttons: Send Immediate Test Notification + Optional Open Budget Tracker
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !MonthlyBudgetSpendingAlertNotificationManager.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val posted = MonthlyBudgetSpendingAlertNotificationManager.postBudgetMilestoneNotification(
                                context = context,
                                evaluation = evaluation,
                                forceEvenIfBelow50 = true
                            )
                            feedbackBannerText = if (posted) {
                                "اعلان بودجه (${evaluation.notificationTitleFa}) در نوار اعلان اندروید نمایش داده شد."
                            } else {
                                "ارسال اعلان با محدودیت مجوز مواجه شد."
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tierAccentColor,
                        contentColor = Color(0xFF041C19)
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("budget_milestone_send_test_notification_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ارسال اعلان وضعیت بودجه",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (onOpenBudgetTracker != null) {
                    OutlinedButton(
                        onClick = onOpenBudgetTracker,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("budget_milestone_open_tracker_btn")
                    ) {
                        Text(
                            text = "مدیریت سقف بودجه",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            AnimatedVisibility(visible = feedbackBannerText != null) {
                feedbackBannerText?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { feedbackBannerText = null }
                            .testTag("budget_milestone_feedback_banner")
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneCheckpointCard(
    checkpoint: BudgetMilestoneCheckpoint,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tierColor = Color(checkpoint.tier.colorHex)
    val pctFa = PersianCurrencyEngine.toPersianDigits(checkpoint.thresholdPercent.toString())

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (checkpoint.isReached) {
            tierColor.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            1.dp,
            if (checkpoint.isReached) {
                tierColor.copy(alpha = 0.55f)
            } else {
                tierColor.copy(alpha = 0.25f)
            }
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onToggleEnabled(!checkpoint.isNotificationEnabled) }
            .testTag("budget_checkpoint_card_${checkpoint.thresholdPercent}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(tierColor)
                )
                Text(
                    text = "مرز $pctFa٪",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = tierColor
                )
            }

            Text(
                text = PersianCurrencyEngine.formatCompactAmount(
                    amountToman = checkpoint.thresholdAmountToman,
                    unit = currencyUnit,
                    privacyMasked = privacyMasked
                ),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (checkpoint.isReached) {
                    tierColor.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = if (checkpoint.isReached) {
                        "✓ عبور کرده"
                    } else {
                        "مانده: ${
                            PersianCurrencyEngine.formatCompactAmount(
                                amountToman = checkpoint.remainingToReachToman,
                                unit = currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        }"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (checkpoint.isReached) {
                        tierColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            Text(
                text = if (checkpoint.isNotificationEnabled) "اعلان: فعال" else "اعلان: خاموش",
                style = MaterialTheme.typography.labelSmall,
                color = if (checkpoint.isNotificationEnabled) {
                    tierColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
